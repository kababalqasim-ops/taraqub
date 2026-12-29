package com.example.data.live

import com.example.data.model.LiveComment
import com.example.data.model.RoundMode
import com.example.domain.IngressSource
import com.example.domain.IngressTicket
import com.example.domain.IngressFrame
import okio.ByteString
import com.example.domain.ArabicNormalizer
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.example.data.security.ExternalNetworkPolicy
import com.example.data.security.SecurePrefs
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/**
 * Abstraction over TikTok Live comment ingestion.
 * Supports:
 * 1) Automatic Managed TikTok Live WebSocket (EulerStream wss://ws.eulerstream.com)
 *    with optional custom encrypted wss:// relay override and optional API key.
 * 2) Local High-Speed & Stress-Burst Simulation Mode (explicitly badged in UI).
 */
interface CompetitionIngressSink {
    fun begin(source: IngressSource, receivedNano: Long): IngressTicket?
    fun complete(ticket: IngressTicket, frame: IngressFrame)
    fun sourceLost(source: IngressSource)
}

interface TikTokLiveGateway {
    fun setCompetitionSink(sink: CompetitionIngressSink?)
    fun currentIngressSource(): IngressSource?
    val statusEvents: SharedFlow<GatewayEvent>
    fun connectLive(username: String, wssBridgeUrl: String = "", apiKey: String = "")
    fun startSimulation(
        username: String,
        activeAnswersProvider: () -> List<String>,
        scope: CoroutineScope,
        burstMode: Boolean = false
    )
    fun disconnect()
    fun release() { disconnect() }
}

sealed interface GatewayEvent {
    data object Connecting : GatewayEvent
    data class Reconnecting(
        val attempt: Int,
        val nextRetrySeconds: Int,
        val message: String
    ) : GatewayEvent
    data class ConnectedLive(
        val username: String,
        val usingCustomRelay: Boolean = false,
        val latencyMs: Long = 0L,
        val relayLabel: String = "خادم تلقائي"
    ) : GatewayEvent
    data class ConnectedSimulation(val username: String) : GatewayEvent
    data object Disconnected : GatewayEvent
    data class Error(val message: String) : GatewayEvent
}

/**
 * Pure Kotlin exponential backoff schedule for automatic TikTok Live reconnection.
 */
object ReconnectBackoff {
    private val DELAYS_MS = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L)
    const val STABLE_CONNECTION_RESET_MS = 15_000L
    const val OFFLINE_RETRY_DELAY_MS = 12_000L

    fun nextDelayMs(attempt: Int): Long {
        if (attempt <= 1) return DELAYS_MS.first()
        val index = (attempt - 1).coerceAtMost(DELAYS_MS.lastIndex)
        return DELAYS_MS[index]
    }
}

/**
 * Pure request specification for a single WebSocket relay candidate.
 * Guarantees API keys are never embedded in URL query strings and never sent to built-in relays.
 */
data class RelayRequestSpec(
    val url: String,
    val headers: Map<String, String>,
    val isBuiltIn: Boolean,
    val keyAttached: Boolean,
    val relayLabel: String
) {
    override fun toString(): String = "RelayRequestSpec(relayLabel=$relayLabel, isBuiltIn=$isBuiltIn, keyAttached=$keyAttached)"
}

/**
 * Pure Kotlin helper for building a deduplicated, TLS-only (wss://) relay candidate list
 * and safely scoping optional custom API keys to the configured primary custom relay endpoint via headers only.
 */
object TikTokRelayPool {
    const val EULER_PRIMARY_WSS = "wss://ws.eulerstream.com"
    const val TIKTOOL_SECONDARY_WSS = "wss://api.tik.tools"

    private val BUILT_IN_HOSTS: Set<String> = setOf(
        "eulerstream.com",
        "tik.tools"
    )

    val DEFAULT_BUILT_IN_RELAYS: List<String> = listOf(
        EULER_PRIMARY_WSS,
        TIKTOOL_SECONDARY_WSS
    )

    fun extractHost(url: String): String? = runCatching {
        URI(url.trim()).host?.lowercase()?.trimEnd('.')
    }.getOrNull()?.takeIf { it.isNotBlank() }

    fun isBuiltInRelay(url: String): Boolean {
        val host = extractHost(url)
        if (host != null) {
            return BUILT_IN_HOSTS.any { builtIn -> host == builtIn || host.endsWith(".$builtIn") }
        }
        val lower = url.trim().lowercase()
        return DEFAULT_BUILT_IN_RELAYS.any { it.lowercase() == lower } ||
            lower.contains("eulerstream") ||
            lower.contains("tik.tools")
    }

    fun buildCandidates(rawCustomRelays: String): List<String> {
        // Explicitly configured endpoints consent to receiving the public handle.
        // No automatic disclosure to unrelated providers; only configured relays race.
        if (rawCustomRelays.isBlank()) return listOf(EULER_PRIMARY_WSS)
        if (rawCustomRelays.length > 240) return emptyList()
        return rawCustomRelays.split(Regex("[,;\\s]+"))
            .filter { it.isNotBlank() && ExternalNetworkPolicy.endpoint(it) != null }
            .distinctBy { ExternalNetworkPolicy.endpoint(it) }.take(4)
    }

    fun keyEndpoint(rawCustomRelays: String): String? = buildCandidates(rawCustomRelays)
        .firstOrNull { !isBuiltInRelay(it) }?.let(ExternalNetworkPolicy::endpoint)

    /**
     * Builds hardened WebSocket request specifications:
     * - Never puts the API key inside URL query parameters (prevents proxy/access-log leakage).
     * - Never attaches the API key to built-in default relays.
     * - Attaches header-based auth strictly to the primary (first) custom relay endpoint specified by the user.
     */
    fun buildRequestSpecs(
        candidates: List<String>,
        cleanUsername: String,
        apiKey: String
    ): List<RelayRequestSpec> {
        val encodedUser = URLEncoder.encode(cleanUsername, "UTF-8")
        val cleanKey = apiKey.takeIf { SecurePrefs.isValidBridgeKey(it) }.orEmpty()
        val primaryCustomEndpoint = candidates.firstOrNull { !isBuiltInRelay(it) }
            ?.let(ExternalNetworkPolicy::endpoint)

        return candidates.filter { ExternalNetworkPolicy.endpoint(it) != null }.map { baseUrl ->
            val builtIn = isBuiltInRelay(baseUrl)
            val finalUrl = "$baseUrl?uniqueId=$encodedUser"
            val attachKey = !builtIn && cleanKey.isNotEmpty() && primaryCustomEndpoint != null &&
                ExternalNetworkPolicy.endpoint(baseUrl) == primaryCustomEndpoint

            val headers = if (attachKey) {
                mapOf(
                    "Authorization" to "Bearer $cleanKey",
                    "x-api-key" to cleanKey
                )
            } else {
                emptyMap()
            }

            RelayRequestSpec(
                url = finalUrl,
                headers = headers,
                isBuiltIn = builtIn,
                keyAttached = attachKey,
                relayLabel = friendlyLabelFor(baseUrl)
            )
        }
    }

    fun managedSpecs(handle: String, result: JSONObject): List<RelayRequestSpec> {
        val tickets = result.optJSONArray("tickets") ?: return emptyList()
        val encoded = URLEncoder.encode(handle, "UTF-8")
        return (0 until minOf(tickets.length(), 2)).mapNotNull { i ->
            val row = tickets.optJSONObject(i) ?: return@mapNotNull null
            val token = row.optString("token")
            if (token.length !in 16..8192) return@mapNotNull null
            val base = when (row.optString("provider")) {
                "euler" -> EULER_PRIMARY_WSS
                "tiktools" -> TIKTOOL_SECONDARY_WSS
                else -> return@mapNotNull null
            }
            RelayRequestSpec("$base?uniqueId=$encoded&jwtKey=${URLEncoder.encode(token, "UTF-8")}",
                emptyMap(), true, false, friendlyLabelFor(base))
        }.distinctBy { it.relayLabel }
    }

    fun friendlyLabelFor(url: String): String = when {
        extractHost(url)?.let { it == "eulerstream.com" || it.endsWith(".eulerstream.com") } == true -> "خادم سريع 1"
        extractHost(url)?.let { it == "tik.tools" || it.endsWith(".tik.tools") } == true -> "خادم سريع 2"
        url.contains("eulerstream", ignoreCase = true) -> "خادم سريع 1"
        url.contains("tik.tools", ignoreCase = true) -> "خادم سريع 2"
        else -> "خادم مخصّص"
    }
}

/**
 * Pure Kotlin parser for TikTok Live WebSocket payloads (testable on JVM/Robolectric).
 * Supports both EulerStream batch JSON (`messages: [...]`) and single-event relay JSON.
 */
object TikTokLiveCommentParser {
    private const val MAX_FRAME_CHARS = 32_768
    private const val MAX_COMMENT_CHARS = ArabicNormalizer.MAX_ANSWER_CODE_POINTS
    private val ALLOWED_EVENT_TYPES = setOf(
        "chat",
        "comment",
        "webcastchatmessage",
        "message",
        "chatmessage"
    )

    fun parseFrame(rawJson: String, nextSequence: () -> Long,
                   arrivedNano: Long = System.nanoTime(), arrivedEpochMs: Long = System.currentTimeMillis()): List<LiveComment> =
        parseFrameDetailed(rawJson, nextSequence, arrivedNano, arrivedEpochMs).comments

    fun parseFrameDetailed(rawJson: String, nextSequence: () -> Long,
                           arrivedNano: Long, arrivedEpochMs: Long): IngressFrame {
        if (rawJson.isBlank() || rawJson.length > MAX_FRAME_CHARS || !hasBoundedNesting(rawJson))
            return IngressFrame(emptyList(), observed = 0, unknownLoss = true)
        return runCatching {
            val root = JSONObject(rawJson)
            val batch = root.optJSONArray("messages")
            if (batch != null && batch.length() > 128)
                return IngressFrame(emptyList(), observed = batch.length(), dropped = batch.length())
            val count = batch?.length() ?: 1
            val results = ArrayList<LiveComment>(count)
            var invalid = 0
            repeat(count) { i ->
                val obj = if (batch == null) root else batch.optJSONObject(i)
                val parsed = obj?.let { parseSingleObject(it, nextSequence, arrivedNano, arrivedEpochMs) }
                if (parsed == null) invalid++ else results.add(parsed)
            }
            IngressFrame(results, observed = count, invalid = invalid)
        }.getOrElse { IngressFrame(emptyList(), observed = 0, unknownLoss = true) }
    }

    private fun hasBoundedNesting(raw: String): Boolean {
        var depth = 0
        var quoted = false
        var escaped = false
        for (c in raw) {
            if (quoted) {
                if (escaped) escaped = false
                else if (c == '\\') escaped = true
                else if (c == '"') quoted = false
            } else when (c) {
                '"' -> quoted = true
                '{', '[' -> if (++depth > 24) return false
                '}', ']' -> if (--depth < 0) return false
            }
        }
        return depth == 0 && !quoted
    }

    private fun parseSingleObject(
        obj: JSONObject,
        nextSequence: () -> Long,
        arrivedNano: Long,
        arrivedEpochMs: Long
    ): LiveComment? {
        val rawType = obj.optString("event", obj.optString("type", "")).trim().lowercase()
        if (rawType.isNotEmpty() && rawType !in ALLOWED_EVENT_TYPES) return null

        val payload = obj.optJSONObject("data") ?: obj
        val userObj = payload.optJSONObject("user") ?: payload

        val rawComment = payload.optString(
            "comment",
            payload.optString("content", payload.optString("text", ""))
        )
        if (ArabicNormalizer.codePointCount(rawComment) > MAX_COMMENT_CHARS) return null
        val commentText = ArabicNormalizer.sanitizeDisplayText(rawComment, MAX_COMMENT_CHARS)
        if (commentText.isEmpty()) return null

        val rawHandle = userObj.optString("uniqueId", userObj.optString("username", ""))
        val providerUserId = userObj.optString("userId", if (userObj !== payload) userObj.optString("id", "") else "")
        val stableId = ArabicNormalizer.sanitizeDisplayText(providerUserId, 64)
        val handle = ArabicNormalizer.sanitizeDisplayText(rawHandle, 40).ifBlank { stableId.take(40) }
        if (handle.isBlank()) return null
        val rawNickname = userObj.optString("nickname", handle)
        val nickname = ArabicNormalizer.sanitizeDisplayText(rawNickname, 48).ifBlank { handle }
        val userId = stableId.ifBlank { "handle:${handle.lowercase()}" }
        val providerEventId = ArabicNormalizer.sanitizeDisplayText(
            payload.optString("msgId", payload.optString("messageId", obj.optString("eventId", ""))), 128
        ).takeIf { it.isNotBlank() }

        val avatar = extractSafeAvatarUrl(userObj)

        return LiveComment(
            userId = userId,
            uniqueUsername = handle,
            displayName = nickname,
            avatarUrl = avatar,
            text = commentText,
            arrivedNano = arrivedNano,
            arrivedEpochMs = arrivedEpochMs,
            sequenceNumber = nextSequence(),
            providerEventId = providerEventId
        )
    }

    private fun extractSafeAvatarUrl(userObj: JSONObject): String {
        val direct = userObj.optString(
            "profilePictureUrl",
            userObj.optString("avatarUrl", "")
        )
        if (direct.startsWith("https://") && ArabicNormalizer.isValidHttpsUrl(direct)) {
            return direct
        }
        val nested = userObj.optJSONObject("profilePicture") ?: userObj.optJSONObject("avatarThumb")
        val nestedUrls = nested?.optJSONArray("urls") ?: nested?.optJSONArray("urlList")
        val firstUrl = nestedUrls?.optString(0).orEmpty()
        return if (firstUrl.startsWith("https://") && ArabicNormalizer.isValidHttpsUrl(firstUrl)) {
            firstUrl
        } else {
            ""
        }
    }
}

class DefaultTikTokLiveGateway(
    private val managedTickets: (suspend (String) -> List<RelayRequestSpec>)? = null
) : TikTokLiveGateway {

    private val sequence = AtomicLong(0L)
    private val raceGeneration = AtomicLong(0L)

    @Volatile private var competitionSink: CompetitionIngressSink? = null
    @Volatile private var ingressSource: IngressSource? = null
    override fun setCompetitionSink(sink: CompetitionIngressSink?) { competitionSink = sink }
    override fun currentIngressSource(): IngressSource? = ingressSource

    private fun loseSource(expected: Long? = null) {
        val lost = synchronized(raceLock) {
            val current = ingressSource
            if (current != null && (expected == null || current.connectionId == expected)) {
                ingressSource = null
                current
            } else null
        }
        lost?.let { competitionSink?.sourceLost(it) }
    }

    private val _statusEvents = MutableSharedFlow<GatewayEvent>(
        replay = 1,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val statusEvents: SharedFlow<GatewayEvent> = _statusEvents.asSharedFlow()

    // Hardened TLS-only client — no plaintext downgrade, no redirects (SSRF mitigation)
    // 30s ping interval keeps carrier/NAT mappings alive without killing slightly slow public relays
    private val okHttpClient: OkHttpClient = ExternalNetworkPolicy.clientBuilder()
        .retryOnConnectionFailure(true)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    private val reconnectScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val userRequestedDisconnect = AtomicBoolean(true)
    private val released = AtomicBoolean(false)
    private val reconnectAttempt = AtomicInteger(0)

    @Volatile
    private var desiredUsername: String = ""
    @Volatile
    private var desiredWssBridgeUrl: String = ""
    @Volatile
    private var desiredApiKey: String = ""

    private val raceLock = Any()

    @Volatile
    private var activeWebSocket: WebSocket? = null
    private val racingSockets = mutableListOf<WebSocket>()
    private var simulationJob: Job? = null
    private var reconnectJob: Job? = null
    private var ticketJob: Job? = null
    private var stableResetJob: Job? = null

    override fun connectLive(username: String, wssBridgeUrl: String, apiKey: String) {
        if (released.get()) return
        stopActiveResources()
        val cleanUser = ArabicNormalizer.sanitizeTikTokUsername(username)
        if (!ArabicNormalizer.isValidTikTokUsername(cleanUser)) {
            userRequestedDisconnect.set(true)
            desiredUsername = ""
            _statusEvents.tryEmit(GatewayEvent.Error("اكتب اسم حساب تيك توك صحيحاً أولاً."))
            return
        }

        desiredUsername = cleanUser
        desiredWssBridgeUrl = wssBridgeUrl
        desiredApiKey = apiKey.takeIf { SecurePrefs.isValidBridgeKey(it) }.orEmpty()
        userRequestedDisconnect.set(false)
        reconnectAttempt.set(0)

        openRelayRace(
            cleanUser = cleanUser,
            wssBridgeUrl = desiredWssBridgeUrl,
            apiKey = desiredApiKey,
            isReconnect = false
        )
    }

    private fun openRelayRace(
        cleanUser: String,
        wssBridgeUrl: String,
        apiKey: String,
        isReconnect: Boolean,
        suppliedSpecs: List<RelayRequestSpec>? = null
    ) {
        if (released.get() || userRequestedDisconnect.get()) return
        if (wssBridgeUrl.isBlank() && suppliedSpecs == null && managedTickets != null) {
            val generation = raceGeneration.incrementAndGet()
            if (!isReconnect) _statusEvents.tryEmit(GatewayEvent.Connecting)
            ticketJob?.cancel()
            ticketJob = reconnectScope.launch {
                val tickets = try { managedTickets.invoke(cleanUser) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { emptyList() }
                if (generation != raceGeneration.get() || userRequestedDisconnect.get()) return@launch
                if (tickets.isEmpty()) {
                    if (isReconnect) scheduleReconnect(generation, null, if (reconnectAttempt.get() > 3) 30000L else 15000L)
                    else _statusEvents.tryEmit(GatewayEvent.Error("تعذر إصدار اعتماد للوسطاء. تحقق من تهيئة خدمة الربط."))
                } else openRelayRace(cleanUser, wssBridgeUrl, apiKey, true, tickets)
            }
            return
        }
        val candidates = TikTokRelayPool.buildCandidates(wssBridgeUrl)
        val specs = suppliedSpecs ?: TikTokRelayPool.buildRequestSpecs(candidates, cleanUser, apiKey)
        if (specs.isEmpty()) {
            _statusEvents.tryEmit(GatewayEvent.Error("Invalid relay address"))
            return
        }
        val genId = raceGeneration.incrementAndGet()
        val winnerChosen = AtomicBoolean(false)
        val failedCount = AtomicInteger(0)
        val highestPriorityCode = java.util.concurrent.atomic.AtomicReference<Int?>(null)
        val keyRejectedByCustom = AtomicBoolean(false)
        val startNano = System.nanoTime()

        if (!isReconnect) {
            _statusEvents.tryEmit(GatewayEvent.Connecting)
        }

        for (spec in specs) {
            val requestBuilder = try {
                Request.Builder().url(spec.url)
            } catch (_: IllegalArgumentException) {
                if (failedCount.incrementAndGet() >= specs.size && !winnerChosen.get()) {
                    handleAllCandidatesFailed(genId, highestPriorityCode.get(), keyRejectedByCustom.get())
                }
                continue
            }

            for ((headerName, headerValue) in spec.headers) {
                requestBuilder.addHeader(headerName, headerValue)
            }

            val socket = okHttpClient.newWebSocket(
                requestBuilder.build(),
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        if (raceGeneration.get() != genId || userRequestedDisconnect.get()) webSocket.cancel()
                    }
                    private fun claimReady(webSocket: WebSocket) {
                        if (raceGeneration.get() != genId || userRequestedDisconnect.get()) {
                            webSocket.cancel()
                            return
                        }
                        if (winnerChosen.compareAndSet(false, true)) {
                            val toCancel = synchronized(raceLock) {
                                if (raceGeneration.get() != genId || userRequestedDisconnect.get()) {
                                    listOf(webSocket)
                                } else {
                                    activeWebSocket = webSocket
                                    ingressSource = IngressSource(genId, RoundMode.LIVE)
                                    val losers = racingSockets.filter { it !== webSocket }
                                    racingSockets.clear()
                                    losers
                                }
                            }
                            if (toCancel.contains(webSocket)) {
                                webSocket.cancel()
                                return
                            }
                            val latencyMs = ((System.nanoTime() - startNano) / 1_000_000L).coerceAtLeast(1L)
                            for (other in toCancel) {
                                other.cancel()
                            }
                            stableResetJob?.cancel()
                            stableResetJob = reconnectScope.launch {
                                delay(ReconnectBackoff.STABLE_CONNECTION_RESET_MS)
                                if (raceGeneration.get() == genId && activeWebSocket === webSocket) {
                                    reconnectAttempt.set(0)
                                }
                            }
                            _statusEvents.tryEmit(
                                GatewayEvent.ConnectedLive(
                                    username = cleanUser,
                                    usingCustomRelay = !spec.isBuiltIn,
                                    latencyMs = latencyMs,
                                    relayLabel = spec.relayLabel
                                )
                            )
                        } else {
                            webSocket.cancel()
                        }
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val nano = System.nanoTime()
                        val epoch = System.currentTimeMillis()
                        if (!winnerChosen.get()) {
                            // Only a real, valid chat proves the room is delivering comments.
                            // No competition exists until the source has been selected.
                            val readiness = TikTokLiveCommentParser.parseFrameDetailed(text, { 0L }, nano, epoch)
                            if (readiness.comments.isNotEmpty()) claimReady(webSocket)
                            return
                        }
                        val source = ingressSource ?: return
                        if (source.connectionId != genId || source.mode != RoundMode.LIVE || activeWebSocket !== webSocket) return
                        val sink = competitionSink ?: return
                        val ticket = sink.begin(source, nano) ?: return
                        val frame = TikTokLiveCommentParser.parseFrameDetailed(text, { sequence.incrementAndGet() }, nano, epoch)
                        sink.complete(ticket, frame)
                    }

                    override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                        val source = ingressSource ?: return
                        if (source.connectionId != genId || activeWebSocket !== webSocket) return
                        val sink = competitionSink ?: return
                        val ticket = sink.begin(source, System.nanoTime()) ?: return
                        sink.complete(ticket, IngressFrame(emptyList(), 0, unknownLoss = true))
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        if (raceGeneration.get() != genId || userRequestedDisconnect.get()) return
                        val wasActive = synchronized(raceLock) {
                            racingSockets.remove(webSocket)
                            if (activeWebSocket === webSocket) {
                                activeWebSocket = null
                                true
                            } else {
                                false
                            }
                        }
                        val code = response?.code

                        if (wasActive) {
                            loseSource(genId)
                            stableResetJob?.cancel()
                            if ((code == 401 || code == 403) && spec.keyAttached) {
                                userRequestedDisconnect.set(true)
                                _statusEvents.tryEmit(GatewayEvent.Error(friendlyErrorForCode(code)))
                                return
                            }
                            scheduleReconnect(genId = genId, reasonCode = code, customDelayMs = if (code == 429 || code == 404 || reconnectAttempt.get() > 2) null else 250L)
                            return
                        }

                        if ((code == 401 || code == 403) && spec.keyAttached) {
                            keyRejectedByCustom.set(true)
                        }
                        if (!winnerChosen.get()) {
                            updatePriorityCode(highestPriorityCode, code)
                            if (failedCount.incrementAndGet() >= specs.size) {
                                handleAllCandidatesFailed(genId, highestPriorityCode.get(), keyRejectedByCustom.get())
                            }
                        }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        val wasActive = synchronized(raceLock) {
                            racingSockets.remove(webSocket)
                            if (raceGeneration.get() == genId && activeWebSocket === webSocket) {
                                activeWebSocket = null
                                true
                            } else {
                                false
                            }
                        }
                        if (!wasActive) {
                            if (raceGeneration.get() == genId && !userRequestedDisconnect.get() && !winnerChosen.get()) {
                                updatePriorityCode(highestPriorityCode, when(code) { 4404, 4005 -> 404; 4429 -> 429; 4401 -> 401; else -> null })
                                if (failedCount.incrementAndGet() >= specs.size) handleAllCandidatesFailed(genId, highestPriorityCode.get(), keyRejectedByCustom.get())
                            }
                            return
                        }
                        loseSource(genId)
                        stableResetJob?.cancel()
                        if (userRequestedDisconnect.get()) {
                            _statusEvents.tryEmit(GatewayEvent.Disconnected)
                            return
                        }
                        // Server closed connection (idle recycle, 1000, 1001, etc.) — seamlessly keep alive
                        scheduleReconnect(genId = genId, reasonCode = code, customDelayMs = when(code) { 4429 -> 15000L; 4404, 4005 -> ReconnectBackoff.OFFLINE_RETRY_DELAY_MS; else -> 250L })
                    }
                }
            )

            // Register atomically: if another relay already won or race was cancelled, cancel immediately
            val shouldCancelNow = synchronized(raceLock) {
                if (raceGeneration.get() != genId || userRequestedDisconnect.get() || (winnerChosen.get() && activeWebSocket !== socket)) {
                    true
                } else {
                    racingSockets.add(socket)
                    false
                }
            }
            if (shouldCancelNow) {
                socket.cancel()
            }
        }
    }

    private fun updatePriorityCode(
        holder: java.util.concurrent.atomic.AtomicReference<Int?>,
        incoming: Int?
    ) {
        if (incoming == null) return
        val existing = holder.get()
        val incomingPriority = when (incoming) {
            404 -> 4
            429 -> 3
            401, 403 -> 2
            else -> 1
        }
        val existingPriority = when (existing) {
            404 -> 4
            429 -> 3
            401, 403 -> 2
            null -> 0
            else -> 1
        }
        if (incomingPriority > existingPriority) {
            holder.set(incoming)
        }
    }

    private fun handleAllCandidatesFailed(genId: Long, code: Int?, keyRejectedByCustom: Boolean) {
        if (raceGeneration.get() != genId || userRequestedDisconnect.get()) return
        if ((code == 401 || code == 403) && keyRejectedByCustom) {
            userRequestedDisconnect.set(true)
            _statusEvents.tryEmit(GatewayEvent.Error(friendlyErrorForCode(code)))
            return
        }
        val customDelay = if (code == 404) ReconnectBackoff.OFFLINE_RETRY_DELAY_MS else null
        scheduleReconnect(genId = genId, reasonCode = code, customDelayMs = customDelay)
    }

    private fun scheduleReconnect(
        genId: Long,
        reasonCode: Int?,
        customDelayMs: Long? = null
    ) {
        if (raceGeneration.get() != genId || userRequestedDisconnect.get()) return
        val user = desiredUsername
        if (user.isBlank()) return

        val attempt = reconnectAttempt.incrementAndGet()
        val delayMs = customDelayMs ?: ReconnectBackoff.nextDelayMs(attempt)
        val seconds = ((delayMs + 999L) / 1000L).toInt().coerceAtLeast(1)
        val message = when (reasonCode) {
            404 -> "الحساب غير مباشر حالياً — يُعاد الفحص تلقائياً كل ${seconds}ث"
            429 -> "الخوادم مزدحمة الآن — يُعاد الربط تلقائياً بعد ${seconds}ث"
            else -> "انقطع الاتصال مؤقتاً — إعادة الربط تلقائياً بعد ${seconds}ث"
        }

        _statusEvents.tryEmit(
            GatewayEvent.Reconnecting(
                attempt = attempt,
                nextRetrySeconds = seconds,
                message = message
            )
        )

        reconnectJob?.cancel()
        reconnectJob = reconnectScope.launch {
            delay(delayMs)
            if (raceGeneration.get() == genId && !userRequestedDisconnect.get()) {
                openRelayRace(
                    cleanUser = desiredUsername,
                    wssBridgeUrl = desiredWssBridgeUrl,
                    apiKey = desiredApiKey,
                    isReconnect = true
                )
            }
        }
    }

    private fun friendlyErrorForCode(code: Int?): String = when (code) {
        401, 403 -> "تعذّر قبول المفتاح — جرّب حذفه للاتصال التلقائي أو التحقق منه في الخيارات المخفية."
        404 -> "البث غير مفتوح حالياً لهذا الحساب — تأكّد من أن الحساب مباشر الآن."
        429 -> "الخوادم مزدحمة الآن — أعد المحاولة بعد قليل."
        else -> "تعذّر الاتصال بالبث الآن. تأكّد من الإنترنت وأن الحساب مباشر."
    }

    override fun startSimulation(
        username: String,
        activeAnswersProvider: () -> List<String>,
        scope: CoroutineScope,
        burstMode: Boolean
    ) {
        if (released.get()) return
        userRequestedDisconnect.set(true)
        desiredUsername = ""
        desiredWssBridgeUrl = ""
        desiredApiKey = ""
        stopActiveResources()
        val source = IngressSource(raceGeneration.get(), RoundMode.SIMULATION)
        ingressSource = source
        val cleanUser = ArabicNormalizer.sanitizeTikTokUsername(username).ifBlank { "taraqqub_demo" }
        _statusEvents.tryEmit(GatewayEvent.ConnectedSimulation(cleanUser))

        val errorHandler = CoroutineExceptionHandler { _, _ ->
            loseSource(source.connectionId)
            _statusEvents.tryEmit(GatewayEvent.Error("توقفت التجربة بشكل غير متوقع."))
        }

        simulationJob = scope.launch(Dispatchers.Default + errorHandler) {
            var tick = 0
            val distractors = listOf("هلا", "منورين", "شلونكم", "سؤال صعب", "كفو", "استمر", "سرعة", "ممكن تلميح", "بغداد", "البصرة")
            while (isActive) {
                if (burstMode) {
                    // Heavy traffic stress test: ~45 comments/sec without stalling UI
                    repeat(5) {
                        tick++
                        emitSimulatedComment(source, tick, activeAnswersProvider(), distractors, stressId = tick)
                    }
                    delay(110L)
                } else {
                    delay(Random.nextLong(260L, 680L))
                    tick++
                    emitSimulatedComment(source, tick, activeAnswersProvider(), distractors, stressId = null)
                }
            }
        }
    }

    private fun emitSimulatedComment(
        source: IngressSource,
        tick: Int,
        targets: List<String>,
        distractors: List<String>,
        stressId: Int?
    ) {
        val baseViewer = SIM_VIEWERS[Random.nextInt(SIM_VIEWERS.size)]
        val handle = if (stressId != null && tick % 3 == 0) {
            "${baseViewer.handle}_$stressId"
        } else {
            baseViewer.handle
        }
        val displayName = if (stressId != null && tick % 3 == 0) {
            "${baseViewer.name} $stressId"
        } else {
            baseViewer.name
        }

        val commentText = if (targets.isNotEmpty() && tick % (if (stressId != null) 7 else 2) == 0) {
            val chosen = targets[Random.nextInt(targets.size)]
            when (Random.nextInt(4)) {
                0 -> chosen
                1 -> chosen.replace('ة', 'ه').replace('أ', 'ا')
                2 -> "  $chosen!  "
                else -> "الجواب $chosen"
            }
        } else {
            distractors[Random.nextInt(distractors.size)]
        }

        if (ingressSource != source) return
        val sink = competitionSink ?: return
        val nano = System.nanoTime()
        val ticket = sink.begin(source, nano) ?: return
        sink.complete(ticket, IngressFrame(listOf(LiveComment(
                userId = "sim_$handle",
                uniqueUsername = handle,
                displayName = displayName,
                avatarUrl = "",
                text = commentText,
                arrivedNano = nano,
                arrivedEpochMs = System.currentTimeMillis(),
                sequenceNumber = sequence.incrementAndGet()
            )), observed = 1))
    }

    private fun stopActiveResources() {
        raceGeneration.incrementAndGet()
        loseSource()
        reconnectJob?.cancel()
        reconnectJob = null
        ticketJob?.cancel()
        ticketJob = null
        stableResetJob?.cancel()
        stableResetJob = null
        simulationJob?.cancel()
        simulationJob = null
        val (socketsToCancel, wsToClose) = synchronized(raceLock) {
            val copy = racingSockets.toList()
            racingSockets.clear()
            val active = activeWebSocket
            activeWebSocket = null
            copy to active
        }
        for (socket in socketsToCancel) {
            socket.cancel()
        }
        wsToClose?.cancel()
    }

    override fun disconnect() {
        userRequestedDisconnect.set(true)
        desiredUsername = ""
        desiredWssBridgeUrl = ""
        desiredApiKey = ""
        reconnectAttempt.set(0)
        stopActiveResources()
        _statusEvents.tryEmit(GatewayEvent.Disconnected)
    }

    override fun release() {
        released.set(true)
        disconnect()
        competitionSink = null
        reconnectScope.cancel()
    }

    private data class SimViewer(val handle: String, val name: String)

    companion object {
        const val DEFAULT_EULER_WSS_URL = TikTokRelayPool.EULER_PRIMARY_WSS

        private val SIM_VIEWERS = listOf(
            SimViewer("ali_baghdad", "علي البغدادي"),
            SimViewer("noor_basra", "نور البصراوية"),
            SimViewer("zaid_erbil", "زيد الأربيلي"),
            SimViewer("fatima_iq", "فاطمة العراقية"),
            SimViewer("hussein_k", "حسين الكرخي"),
            SimViewer("sara_najaf", "سارة النجفي"),
            SimViewer("mustafa_m", "مصطفى الموصلي"),
            SimViewer("omar_samarra", "عمر السامرائي"),
            SimViewer("zainab_h", "زينب حيدر"),
            SimViewer("youssef_f", "يوسف الفراتي"),
            SimViewer("layla_ar", "ليلى قاسم"),
            SimViewer("hassan_r", "حسن الربيعي")
        )
    }
}

