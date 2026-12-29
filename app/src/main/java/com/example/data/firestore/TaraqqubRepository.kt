package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.data.security.AccountSession
import com.example.auth.isEligibleAccount
import com.example.data.model.MatchedWinner
import com.example.data.model.QueueItem
import com.example.data.model.QueueItemStatus
import com.example.data.model.RoundHistory
import com.example.data.model.RoundMode
import com.example.data.model.UserProfile
import com.example.domain.ArabicNormalizer
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

internal data class MigrationPlan(
    val migratedCount: Int,
    val overflowLegacyCount: Int
)

/**
 * Pure slot/order allocation helpers for the 40-slot broadcast queue (slot_0 .. slot_39).
 * Document slot ID bounds total new storage to exactly 40 documents while staying
 * decoupled from display orderIndex so reordering preserves active question identity.
 */
internal object QueueSlotAllocator {
    const val MAX_SLOTS = 40
    private val SLOT_ID_REGEX = Regex("^slot_([0-9]|[1-3][0-9])$")

    fun isValidSlotId(id: String): Boolean = SLOT_ID_REGEX.matches(id)

    fun slotDocId(slot: Int): String {
        require(slot in 0 until MAX_SLOTS) { "رقم الخانة خارج النطاق (0..39)" }
        return "slot_$slot"
    }

    fun generateInstanceId(avoid: String? = null): String {
        var candidate: String
        do {
            candidate = "inst_" + UUID.randomUUID().toString().replace("-", "").take(24)
        } while (avoid != null && candidate == avoid)
        return candidate
    }

    fun nextFreeSlot(occupiedSlotIds: Set<String>): Int? =
        (0 until MAX_SLOTS).firstOrNull { slotDocId(it) !in occupiedSlotIds }

    fun nextFreeOrderIndex(usedOrderIndices: Set<Int>): Int? =
        (0 until MAX_SLOTS).firstOrNull { it !in usedOrderIndices }

    fun freeOrderIndices(usedOrderIndices: Set<Int>): List<Int> =
        (0 until MAX_SLOTS).filter { it !in usedOrderIndices }

    /**
     * Pure testable lazy-migration orchestrator.
     * Moves one legacy random-ID item at a time using the caller's atomic (set slot + delete legacy) move.
     * Stops immediately without deleting anything if all 40 slots are occupied (overflow preservation).
     */
    suspend fun migrateLegacyItems(
        legacyIds: List<String>,
        moveOneAtomically: suspend (legacyId: String) -> LegacyMoveResult
    ): MigrationPlan {
        var migrated = 0
        var overflow = 0
        for (legacyId in legacyIds) {
            when (moveOneAtomically(legacyId)) {
                LegacyMoveResult.MOVED -> migrated++
                LegacyMoveResult.ALREADY_GONE -> Unit
                LegacyMoveResult.NO_FREE_SLOT -> overflow++
            }
        }
        return MigrationPlan(migratedCount = migrated, overflowLegacyCount = overflow)
    }

    enum class LegacyMoveResult {
        MOVED,
        ALREADY_GONE,
        NO_FREE_SLOT
    }
}

/**
 * Per-user authenticated Firestore repository targeting the provisioned named database ID.
 * All writes return Result<T>, omit @DocumentId keys, use server timestamps, and never swallow CancellationException.
 */
class TaraqqubRepository(
    private val db: FirebaseFirestore,
    private val userIdProvider: () -> String
) {

    constructor(context: Context, uid: String) : this(
        db = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id)),
        userIdProvider = {
            Firebase.auth.currentUser?.takeIf { it.uid == uid && isEligibleAccount(it) }?.uid
                ?: throw IllegalStateException("Account session is no longer active")
        }
    )

    private val auth get() = Firebase.auth
    private val session = AccountSession { runCatching { userIdProvider() }.getOrNull() }
    fun isSessionActive(): Boolean = session.isActive()
    fun closeSession() = session.close()
    private fun requireUserId(): String = session.requireUid()

    /** Only an authenticated backend can write this document; check server, never cache. */
    suspend fun hasVerifiedBroadcastHandle(handle: String): Boolean {
        val uid = requireUserId()
        val proof = db.collection("broadcast_ownership").document(uid)
            .get(com.google.firebase.firestore.Source.SERVER).await()
        requireUserId()
        return proof.getString("handle")?.equals(handle, ignoreCase = true) == true &&
            proof.getString("uid") == uid &&
            (proof.getTimestamp("expiresAt")?.toDate()?.time ?: 0L) > System.currentTimeMillis() &&
            proof.getString("method") in setOf("oauth", "bio")
    }

    private fun sanitizeAnswersForStorage(rawAnswers: List<String>): List<String> =
        rawAnswers
            .map { ArabicNormalizer.sanitizeDisplayText(it, ArabicNormalizer.MAX_ANSWER_CODE_POINTS) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)

    private fun normalizeAnswerForStorage(raw: String, smartArabic: Boolean): String {
        val normalized = ArabicNormalizer.answerKey(raw, smartArabic)
            .ifEmpty { raw }
        val sanitized = ArabicNormalizer.sanitizeDisplayText(
            normalized,
            ArabicNormalizer.MAX_NORMALIZED_ANSWER_CODE_POINTS
        )
        return sanitized.ifEmpty { "—" }
    }

    private fun userDoc(uid: String): DocumentReference {
        check(uid == requireUserId())
        return db.collection("users").document(uid)
    }
    private fun queueCollection(uid: String) = userDoc(uid).collection("answer_queue")
    private fun roundsCollection(uid: String) = userDoc(uid).collection("rounds")

    private fun allSlotRefs(uid: String): List<DocumentReference> =
        (0 until QueueSlotAllocator.MAX_SLOTS).map { queueCollection(uid).document(QueueSlotAllocator.slotDocId(it)) }

    private fun readAllSlots(tx: Transaction, uid: String): List<DocumentSnapshot> =
        allSlotRefs(uid).map { tx.get(it) }

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    requireUserId()
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, uid); throw error }
        )
    }

    fun observeQueue(): Flow<List<QueueItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/answer_queue"
        emitAll(
            queueCollection(uid)
                .orderBy("orderIndex", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    requireUserId()
                    snapshot.toObjects(QueueItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    fun observeRounds(): Flow<List<RoundHistory>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/rounds"
        emitAll(
            roundsCollection(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    requireUserId()
                    val cutoffMs = System.currentTimeMillis() - ROUND_TTL_MS
                    snapshot.toObjects(RoundHistory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { round ->
                            val tsMs = round.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                            tsMs >= cutoffMs
                        }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, uid); throw error }
        )
    }

    suspend fun ensureProfileExists(
        displayName: String,
        email: String,
        initialTiktokUsername: String
    ): Result<Unit> {
        var path = "users/session"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            // Prefer authoritative Auth email verbatim in lowercase (preserving dots and +alias)
            val rawEmail = auth.currentUser?.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
                ?: email.trim().lowercase()
            val tikTokAccount = com.example.auth.isTikTokAccount(auth.currentUser)
            val gmailValidation = ArabicNormalizer.validateAndNormalizeGmail(rawEmail)
            if (!tikTokAccount && gmailValidation.isFailure) {
                return Result.failure(gmailValidation.exceptionOrNull() ?: IllegalArgumentException("بريد غير صالح"))
            }
            val exactLowerEmail = rawEmail.take(120)

            val existing = ref.get().await()
            if (!existing.exists()) {
                val cleanName = ArabicNormalizer.sanitizeDisplayText(displayName, 80).ifBlank { "مضيف ترقب" }
                val cleanTiktok = ArabicNormalizer.sanitizeTikTokUsername(initialTiktokUsername).take(40)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "tiktokUsername" to cleanTiktok,
                    "developerTiktokUrl" to UserProfile.DEFAULT_DEV_TIKTOK_URL,
                    "wssBridgeUrl" to "",
                    "showAvatars" to true,
                    "autoAdvanceQueue" to false,
                    "smartArabicMatch" to true,
                    "privacyMaskInQueue" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!tikTokAccount) payload["email"] = exactLowerEmail
                requireUserId()
                ref.set(payload).await()
            } else {
                // One-time self-healing upgrade for legacy normalized emails (separate from normal settings updates)
                val existingEmail = existing.getString("email").orEmpty().trim().lowercase()
                if (!tikTokAccount && existingEmail != exactLowerEmail) {
                    try {
                        requireUserId()
                        ref.update(
                            mapOf(
                                "email" to exactLowerEmail,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Non-fatal: normal settings updates remain valid via rules even with legacy email
                    }
                }

                val updates = mutableMapOf<String, Any>()
                if (initialTiktokUsername.isNotBlank()) {
                    updates["tiktokUsername"] = ArabicNormalizer.sanitizeTikTokUsername(initialTiktokUsername).take(40)
                }
                val existingDevUrl = existing.getString("developerTiktokUrl").orEmpty().trim().trimEnd('/')
                if (existingDevUrl.isEmpty() || existingDevUrl == "https://www.tiktok.com") {
                    updates["developerTiktokUrl"] = UserProfile.DEFAULT_DEV_TIKTOK_URL
                }
                if (updates.isNotEmpty()) {
                    updates["updatedAt"] = FieldValue.serverTimestamp()
                    requireUserId()
                    ref.update(updates).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileSettings(updates: Map<String, Any>): Result<Unit> {
        var path = "users/session"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            // email is strictly immutable via normal settings updates
            val allowedKeys = setOf(
                "displayName", "tiktokUsername", "developerTiktokUrl",
                "wssBridgeUrl", "showAvatars", "autoAdvanceQueue",
                "smartArabicMatch", "equivalentDigits", "equivalentCommas", "privacyMaskInQueue"
            )
            val safeUpdates = updates.filterKeys { it in allowedKeys }.toMutableMap()
            safeUpdates["updatedAt"] = FieldValue.serverTimestamp()
            requireUserId()
            ref.update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Lazy, idempotent migration of legacy random-ID queue items into deterministic slot_0..slot_39.
     * Note: Android Firestore Transaction API only supports Transaction.get(DocumentReference)
     * (no Transaction.get(Query)), so legacy IDs are discovered outside the transaction and each
     * item's (set slot_k + delete legacyRef) is executed atomically inside its own runTransaction.
     * Overflow items beyond 40 slots are NEVER deleted automatically.
     */
    internal suspend fun migrateLegacyQueueIfNeeded(uid: String = requireUserId()): Result<MigrationPlan> {
        val path = "users/$uid/answer_queue"
        return try {
            val snapshot = queueCollection(uid).get().await()
            val legacyIds = snapshot.documents
                .map { it.id }
                .filter { !QueueSlotAllocator.isValidSlotId(it) }
            if (legacyIds.isEmpty()) {
                return Result.success(MigrationPlan(migratedCount = 0, overflowLegacyCount = 0))
            }

            val plan = QueueSlotAllocator.migrateLegacyItems(legacyIds) { legacyId ->
                val legacyRef = queueCollection(uid).document(legacyId)
                db.runTransaction { tx ->
                    requireUserId()
                    // All reads MUST happen before any writes inside a Firestore transaction
                    val slotSnaps = readAllSlots(tx, uid)
                    val legacySnap = tx.get(legacyRef)
                    if (!legacySnap.exists()) {
                        return@runTransaction QueueSlotAllocator.LegacyMoveResult.ALREADY_GONE
                    }

                    val occupiedSlotIds = HashSet<String>()
                    val usedOrders = HashSet<Int>()
                    for (snap in slotSnaps) {
                        if (snap.exists()) {
                            occupiedSlotIds.add(snap.id)
                            snap.getLong("orderIndex")?.toInt()?.takeIf { it in 0 until QueueSlotAllocator.MAX_SLOTS }
                                ?.let { usedOrders.add(it) }
                        }
                    }

                    val freeSlot = QueueSlotAllocator.nextFreeSlot(occupiedSlotIds)
                        ?: return@runTransaction QueueSlotAllocator.LegacyMoveResult.NO_FREE_SLOT

                    val rawAnswers = sanitizeAnswersForStorage(
                        (legacySnap.get("answers") as? List<*>).orEmpty().mapNotNull { it as? String }
                    )
                    val safeAnswers = if (rawAnswers.isNotEmpty()) rawAnswers else listOf("—")
                    val rawNormalized = (legacySnap.get("normalizedAnswers") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.map {
                            ArabicNormalizer.sanitizeDisplayText(
                                it,
                                ArabicNormalizer.MAX_NORMALIZED_ANSWER_CODE_POINTS
                            )
                        }
                        ?.filter { it.isNotEmpty() }
                        ?.take(10)
                        .orEmpty()
                    val safeNormalized = if (rawNormalized.size == safeAnswers.size) {
                        rawNormalized
                    } else {
                        safeAnswers.map { normalizeAnswerForStorage(it, true) }
                    }
                    val desiredOrder = legacySnap.getLong("orderIndex")?.toInt()
                    val finalOrder = if (desiredOrder != null && desiredOrder in 0 until QueueSlotAllocator.MAX_SLOTS && desiredOrder !in usedOrders) {
                        desiredOrder
                    } else {
                        QueueSlotAllocator.nextFreeOrderIndex(usedOrders) ?: freeSlot
                    }
                    val rawStatus = legacySnap.getString("status")
                    val safeStatus = QueueItemStatus.fromRaw(rawStatus).name
                    val safePrompt = ArabicNormalizer.sanitizePromptLabel(
                        legacySnap.getString("promptLabel").orEmpty(),
                        ArabicNormalizer.MAX_PROMPT_LABEL_CODE_POINTS
                    ).ifBlank { "السؤال ${finalOrder + 1}" }

                    val targetRef = queueCollection(uid).document(QueueSlotAllocator.slotDocId(freeSlot))
                    val payload = mapOf(
                        "userId" to uid,
                        "orderIndex" to finalOrder.toLong(),
                        "promptLabel" to safePrompt,
                        "answers" to safeAnswers,
                        "normalizedAnswers" to safeNormalized,
                        "status" to safeStatus,
                        "itemInstanceId" to QueueSlotAllocator.generateInstanceId(
                            avoid = legacySnap.getString("itemInstanceId")
                        ),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(targetRef, payload)
                    tx.delete(legacyRef)
                    QueueSlotAllocator.LegacyMoveResult.MOVED
                }.await()
            }
            Result.success(plan)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addQueueItem(
        orderIndex: Int,
        promptLabel: String,
        answers: List<String>,
        smartArabic: Boolean
    ): Result<String> {
        var path = "users/session/answer_queue"
        return try {
            val uid = requireUserId()
            require(orderIndex in 0 until QueueSlotAllocator.MAX_SLOTS) { "الحد الأقصى للطابور هو 40 إجابة" }
            val cleanAnswers = sanitizeAnswersForStorage(answers)
            require(cleanAnswers.isNotEmpty()) { "أدخل كلمة أو إجابة واحدة على الأقل" }
            val normalized = cleanAnswers.map { normalizeAnswerForStorage(it, smartArabic) }

            // Migrate legacy items first if any exist; surface overflow cleanly without deleting data
            val migration = migrateLegacyQueueIfNeeded(uid).getOrThrow()
            if (migration.overflowLegacyCount > 0) {
                throw IllegalStateException(
                    "يحتوي الطابور على ${migration.overflowLegacyCount} سؤال قديم فوق الحد (40) — احذف الفائض أو اختر استبدال الطابور"
                )
            }

            // Re-check for any legacy docs created outside rules (defensive guard before transaction)
            val preSnap = queueCollection(uid).get().await()
            val survivingLegacyIds = preSnap.documents
                .map { it.id }
                .filter { !QueueSlotAllocator.isValidSlotId(it) }
            if (survivingLegacyIds.size > QueueSlotAllocator.MAX_SLOTS) {
                throw IllegalStateException(
                    "تجاوز الطابور 40 سؤالاً بسبب عناصر قديمة — احذف الفائض أو اختر استبدال الطابور"
                )
            }
            val legacyRefs = survivingLegacyIds.map { queueCollection(uid).document(it) }

            val allocatedDocId = db.runTransaction { tx ->
                    requireUserId()
                val slotSnaps = readAllSlots(tx, uid)
                val legacySnaps = legacyRefs.map { tx.get(it) }

                val occupiedSlotIds = HashSet<String>()
                val usedOrders = HashSet<Int>()
                for (snap in slotSnaps) {
                    if (snap.exists()) {
                        occupiedSlotIds.add(snap.id)
                        snap.getLong("orderIndex")?.toInt()?.takeIf { it in 0 until QueueSlotAllocator.MAX_SLOTS }
                            ?.let { usedOrders.add(it) }
                    }
                }
                var survivingLegacyCount = 0
                for (snap in legacySnaps) {
                    if (snap.exists()) {
                        survivingLegacyCount++
                        snap.getLong("orderIndex")?.toInt()?.takeIf { it in 0 until QueueSlotAllocator.MAX_SLOTS }
                            ?.let { usedOrders.add(it) }
                    }
                }

                if (occupiedSlotIds.size + survivingLegacyCount >= QueueSlotAllocator.MAX_SLOTS) {
                    throw IllegalStateException(
                        if (survivingLegacyCount > 0) {
                            "الطابور يحتوي عناصر قديمة وصلت للحد الأقصى (40) — احذف الفائض أو اختر استبدال الطابور"
                        } else {
                            "وصل الطابور للحد الأقصى (40 سؤالاً)"
                        }
                    )
                }

                val targetSlot = QueueSlotAllocator.nextFreeSlot(occupiedSlotIds)
                    ?: throw IllegalStateException("وصل الطابور للحد الأقصى (40 سؤالاً)")
                val targetOrder = if (orderIndex !in usedOrders) {
                    orderIndex
                } else {
                    QueueSlotAllocator.nextFreeOrderIndex(usedOrders)
                        ?: throw IllegalStateException("وصل الطابور للحد الأقصى (40 سؤالاً)")
                }

                val docId = QueueSlotAllocator.slotDocId(targetSlot)
                val docRef = queueCollection(uid).document(docId)
                val payload = mapOf(
                    "userId" to uid,
                    "orderIndex" to targetOrder.toLong(),
                    "promptLabel" to ArabicNormalizer.sanitizePromptLabel(
                        promptLabel,
                        ArabicNormalizer.MAX_PROMPT_LABEL_CODE_POINTS
                    ).ifBlank { "السؤال ${targetOrder + 1}" },
                    "answers" to cleanAnswers,
                    "normalizedAnswers" to normalized,
                    "status" to QueueItemStatus.WAITING.name,
                    "itemInstanceId" to QueueSlotAllocator.generateInstanceId(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.set(docRef, payload)
                docId
            }.await()

            path = queueCollection(uid).document(allocatedDocId).path
            Result.success(allocatedDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically distributes up to 40 answer entries across deterministic slots (slot_0..slot_39)
     * inside runTransaction, rotating itemInstanceId on every replaced/new question so
     * LiveMatchEngine and reconcileActiveQueueState always detect slot reuse safely.
     */
    suspend fun addBulkQueueItems(
        entries: List<List<String>>,
        replaceExisting: Boolean,
        smartArabic: Boolean
    ): Result<Int> {
        var path = "users/session/answer_queue"
        return try {
            val uid = requireUserId()
            require(entries.isNotEmpty()) { "أدخل كلمة واحدة على الأقل" }

            val cleanedEntries = entries.mapNotNull { entry ->
                sanitizeAnswersForStorage(entry).ifEmpty { null }
            }
            require(cleanedEntries.isNotEmpty()) { "أدخل كلمة واحدة على الأقل" }

            if (replaceExisting) {
                val existingSnap = queueCollection(uid).get().await()
                val legacyIds = existingSnap.documents
                    .map { it.id }
                    .filter { !QueueSlotAllocator.isValidSlotId(it) }

                // If an extreme legacy dataset exceeds transaction write comfort, reject safely without partial wipe
                if (legacyIds.size > 400) {
                    throw IllegalStateException("عدد العناصر القديمة كبير جداً للاستبدال الدفعي — احذفها أولاً على دفعات")
                }
                val legacyRefs = legacyIds.map { queueCollection(uid).document(it) }
                val toWrite = cleanedEntries.take(QueueSlotAllocator.MAX_SLOTS)

                val writtenCount = db.runTransaction { tx ->
                    requireUserId()
                    val slotSnaps = readAllSlots(tx, uid)
                    val legacySnaps = legacyRefs.map { tx.get(it) }

                    // Delete surviving legacy random-ID documents atomically
                    for (legacySnap in legacySnaps) {
                        if (legacySnap.exists()) {
                            tx.delete(legacySnap.reference)
                        }
                    }

                    // Overwrite/create slots 0..(toWrite.size - 1) with guaranteed rotated itemInstanceId
                    for (i in toWrite.indices) {
                        val cleanAnswers = toWrite[i]
                        val normalized = cleanAnswers.map { normalizeAnswerForStorage(it, smartArabic) }
                        val existingSlotSnap = slotSnaps[i]
                        val previousInstanceId = if (existingSlotSnap.exists()) {
                            existingSlotSnap.getString("itemInstanceId")
                        } else {
                            null
                        }
                        val payload = mapOf(
                            "userId" to uid,
                            "orderIndex" to i.toLong(),
                            "promptLabel" to "السؤال ${i + 1}",
                            "answers" to cleanAnswers,
                            "normalizedAnswers" to normalized,
                            "status" to QueueItemStatus.WAITING.name,
                            "itemInstanceId" to QueueSlotAllocator.generateInstanceId(avoid = previousInstanceId),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        tx.set(existingSlotSnap.reference, payload)
                    }

                    // Remove any previously occupied slots beyond the replacement list
                    for (j in toWrite.size until QueueSlotAllocator.MAX_SLOTS) {
                        if (slotSnaps[j].exists()) {
                            tx.delete(slotSnaps[j].reference)
                        }
                    }
                    toWrite.size
                }.await()
                Result.success(writtenCount)
            } else {
                val migration = migrateLegacyQueueIfNeeded(uid).getOrThrow()
                if (migration.overflowLegacyCount > 0) {
                    throw IllegalStateException(
                        "يحتوي الطابور على ${migration.overflowLegacyCount} سؤال قديم فوق الحد (40) — احذف الفائض أو اختر استبدال الطابور"
                    )
                }

                val preSnap = queueCollection(uid).get().await()
                val survivingLegacyIds = preSnap.documents
                    .map { it.id }
                    .filter { !QueueSlotAllocator.isValidSlotId(it) }
                if (survivingLegacyIds.size > QueueSlotAllocator.MAX_SLOTS) {
                    throw IllegalStateException(
                        "تجاوز الطابور 40 سؤالاً بسبب عناصر قديمة — احذف الفائض أو اختر استبدال الطابور"
                    )
                }
                val legacyRefs = survivingLegacyIds.map { queueCollection(uid).document(it) }

                val createdCount = db.runTransaction { tx ->
                    requireUserId()
                    val slotSnaps = readAllSlots(tx, uid)
                    val legacySnaps = legacyRefs.map { tx.get(it) }

                    val occupiedSlotIds = HashSet<String>()
                    val usedOrders = HashSet<Int>()
                    for (snap in slotSnaps) {
                        if (snap.exists()) {
                            occupiedSlotIds.add(snap.id)
                            snap.getLong("orderIndex")?.toInt()?.takeIf { it in 0 until QueueSlotAllocator.MAX_SLOTS }
                                ?.let { usedOrders.add(it) }
                        }
                    }
                    var survivingLegacyCount = 0
                    for (snap in legacySnaps) {
                        if (snap.exists()) {
                            survivingLegacyCount++
                            snap.getLong("orderIndex")?.toInt()?.takeIf { it in 0 until QueueSlotAllocator.MAX_SLOTS }
                                ?.let { usedOrders.add(it) }
                        }
                    }

                    val availableCapacity = (QueueSlotAllocator.MAX_SLOTS - occupiedSlotIds.size - survivingLegacyCount)
                        .coerceAtLeast(0)
                    if (availableCapacity == 0) {
                        throw IllegalStateException("الطابور ممتلئ (40 سؤالاً) — اختر استبدال الطابور")
                    }

                    val freeSlots = (0 until QueueSlotAllocator.MAX_SLOTS)
                        .filter { QueueSlotAllocator.slotDocId(it) !in occupiedSlotIds }
                    val freeOrders = QueueSlotAllocator.freeOrderIndices(usedOrders)
                    val limit = minOf(cleanedEntries.size, availableCapacity, freeSlots.size, freeOrders.size)
                    if (limit == 0) {
                        throw IllegalStateException("الطابور ممتلئ (40 سؤالاً) — اختر استبدال الطابور")
                    }

                    for (idx in 0 until limit) {
                        val cleanAnswers = cleanedEntries[idx]
                        val normalized = cleanAnswers.map { normalizeAnswerForStorage(it, smartArabic) }
                        val slot = freeSlots[idx]
                        val order = freeOrders[idx]
                        val docRef = queueCollection(uid).document(QueueSlotAllocator.slotDocId(slot))
                        val payload = mapOf(
                            "userId" to uid,
                            "orderIndex" to order.toLong(),
                            "promptLabel" to "السؤال ${order + 1}",
                            "answers" to cleanAnswers,
                            "normalizedAnswers" to normalized,
                            "status" to QueueItemStatus.WAITING.name,
                            "itemInstanceId" to QueueSlotAllocator.generateInstanceId(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        tx.set(docRef, payload)
                    }
                    limit
                }.await()
                Result.success(createdCount)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateQueueItem(
        itemId: String,
        promptLabel: String? = null,
        answers: List<String>? = null,
        orderIndex: Int? = null,
        status: QueueItemStatus? = null,
        smartArabic: Boolean = true,
        expectedInstanceId: String? = null
    ): Result<Unit> {
        var path = "users/${runCatching { requireUserId() }.getOrElse { "unauthenticated" }}/answer_queue/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "معرف الإجابة غير صالح" }
            val docRef = queueCollection(uid).document(itemId)
            path = docRef.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (promptLabel != null) {
                updates["promptLabel"] = ArabicNormalizer.sanitizePromptLabel(
                    promptLabel,
                    ArabicNormalizer.MAX_PROMPT_LABEL_CODE_POINTS
                )
            }
            if (status != null) updates["status"] = status.name
            if (answers != null) {
                val cleanAnswers = sanitizeAnswersForStorage(answers)
                require(cleanAnswers.isNotEmpty()) { "أدخل كلمة واحدة على الأقل" }
                updates["answers"] = cleanAnswers
                updates["normalizedAnswers"] = cleanAnswers.map { normalizeAnswerForStorage(it, smartArabic) }
            }

            if (orderIndex != null) {
                require(orderIndex in 0 until QueueSlotAllocator.MAX_SLOTS) { "الترتيب خارج النطاق المسموح (0..39)" }
                db.runTransaction { tx ->
                    requireUserId()
                    val slotSnaps = readAllSlots(tx, uid)
                    val targetSnap = slotSnaps.firstOrNull { it.id == itemId } ?: tx.get(docRef)
                    if (!targetSnap.exists()) {
                        throw IllegalStateException("العنصر المطلوب تعديله غير موجود")
                    }
                    if (expectedInstanceId != null) {
                        val serverInstance = targetSnap.getString("itemInstanceId")?.trim() ?: ""
                        if (serverInstance != expectedInstanceId.trim()) {
                            throw IllegalStateException("تغيّرت نسخة السؤال داخل الخانة — أُلغي التحديث")
                        }
                    }
                    val conflict = slotSnaps.any {
                        it.exists() && it.id != itemId && it.getLong("orderIndex")?.toInt() == orderIndex
                    }
                    if (conflict) {
                        throw IllegalStateException("هذا الترتيب مستخدم بالفعل — أعد المحاولة")
                    }
                    updates["orderIndex"] = orderIndex.toLong()
                    tx.update(docRef, updates)
                }.await()
            } else if (expectedInstanceId != null) {
                // Single-document conditional transaction prevents stale REVEALED/COMPLETED/ACTIVE writes
                // if the slot was replaced remotely between capturing identity and committing.
                db.runTransaction { tx ->
                    requireUserId()
                    val targetSnap = tx.get(docRef)
                    if (!targetSnap.exists()) {
                        throw IllegalStateException("العنصر المطلوب تعديله غير موجود")
                    }
                    val serverInstance = targetSnap.getString("itemInstanceId")?.trim() ?: ""
                    if (serverInstance != expectedInstanceId.trim()) {
                        throw IllegalStateException("تغيّرت نسخة السؤال داخل الخانة — أُلغي التحديث")
                    }
                    tx.update(docRef, updates)
                }.await()
            } else {
                // Status/label/answer edits preserve itemInstanceId and createdAt without 40 extra slot reads
                requireUserId()
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun swapQueueOrder(
        first: QueueItem,
        second: QueueItem,
        firstNewIndex: Int = second.orderIndex.toInt().coerceIn(0, 39),
        secondNewIndex: Int = first.orderIndex.toInt().coerceIn(0, 39)
    ): Result<Unit> {
        var path = "users/session/answer_queue"
        return try {
            val uid = requireUserId()
            require(first.id.isNotBlank() && second.id.isNotBlank() && first.id != second.id) {
                "لا يمكن تبديل السؤال مع نفسه"
            }
            require(firstNewIndex in 0 until QueueSlotAllocator.MAX_SLOTS && secondNewIndex in 0 until QueueSlotAllocator.MAX_SLOTS) {
                "الترتيب خارج النطاق المسموح (0..39)"
            }
            require(firstNewIndex != secondNewIndex) { "لا يمكن تعيين نفس الترتيب لسؤالين" }

            val firstRef = queueCollection(uid).document(first.id)
            val secondRef = queueCollection(uid).document(second.id)

            db.runTransaction { tx ->
                    requireUserId()
                val slotSnaps = readAllSlots(tx, uid)
                val firstSnap = slotSnaps.firstOrNull { it.id == first.id } ?: tx.get(firstRef)
                val secondSnap = slotSnaps.firstOrNull { it.id == second.id } ?: tx.get(secondRef)

                if (!firstSnap.exists() || !secondSnap.exists()) {
                    throw IllegalStateException("تغيّر الطابور أثناء الترتيب — أعد المحاولة")
                }

                // Prefer authoritative server order indices inside the transaction when distinct
                val authFirstOrder = firstSnap.getLong("orderIndex")?.toInt()
                val authSecondOrder = secondSnap.getLong("orderIndex")?.toInt()
                val targetFirstOrder: Int
                val targetSecondOrder: Int
                if (
                    authFirstOrder != null && authSecondOrder != null &&
                    authFirstOrder in 0 until QueueSlotAllocator.MAX_SLOTS &&
                    authSecondOrder in 0 until QueueSlotAllocator.MAX_SLOTS &&
                    authFirstOrder != authSecondOrder
                ) {
                    targetFirstOrder = authSecondOrder
                    targetSecondOrder = authFirstOrder
                } else {
                    val otherUsed = slotSnaps
                        .filter { it.exists() && it.id != first.id && it.id != second.id }
                        .mapNotNull { it.getLong("orderIndex")?.toInt() }
                        .toSet()
                    if (firstNewIndex in otherUsed || secondNewIndex in otherUsed) {
                        throw IllegalStateException("تعارض في ترتيب الأسئلة — أعد المحاولة")
                    }
                    targetFirstOrder = firstNewIndex
                    targetSecondOrder = secondNewIndex
                }

                // Normal Branch 1 update preserves itemInstanceId and createdAt verbatim
                tx.update(
                    firstRef,
                    mapOf("orderIndex" to targetFirstOrder.toLong(), "updatedAt" to FieldValue.serverTimestamp())
                )
                tx.update(
                    secondRef,
                    mapOf("orderIndex" to targetSecondOrder.toLong(), "updatedAt" to FieldValue.serverTimestamp())
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQueueItem(itemId: String): Result<Unit> {
        var path = "users/session/answer_queue/$itemId"
        return try {
            val uid = requireUserId()
            val docRef = queueCollection(uid).document(itemId)
            path = docRef.path
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCompletedRound(
        promptLabel: String,
        revealedAnswer: String,
        tiktokUsername: String,
        totalParticipants: Int,
        winners: List<MatchedWinner>,
        mode: RoundMode,
        roundId: String? = null,
        completedItem: QueueItem? = null,
        nextItem: QueueItem? = null
    ): Result<Unit> {
        var path = "users/session/rounds"
        return try {
            val uid = requireUserId()
            val safeRoundId = roundId?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
                raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
            }
            val docRef = if (safeRoundId != null) {
                roundsCollection(uid).document(safeRoundId)
            } else {
                roundsCollection(uid).document()
            }
            path = docRef.path
            val winnerMaps = winners.take(10).map { w ->
                val safeUsername = ArabicNormalizer.sanitizeDisplayText(
                    w.uniqueUsername.ifBlank { w.userId },
                    ArabicNormalizer.MAX_WINNER_USERNAME_CODE_POINTS
                ).ifBlank { "viewer" }
                mapOf(
                    "rank" to w.rank.coerceIn(1, 10).toLong(),
                    "username" to safeUsername,
                    "comment" to "",
                    "deltaMs" to w.deltaFromStartMs.coerceIn(0L, 86_400_000L)
                )
            }
            val safePrompt = ArabicNormalizer.sanitizePromptLabel(
                promptLabel,
                ArabicNormalizer.MAX_PROMPT_LABEL_CODE_POINTS
            )
            val payload = mapOf(
                "userId" to uid,
                "promptLabel" to safePrompt,
                "revealedAnswer" to "—",
                "tiktokUsername" to ArabicNormalizer.sanitizeTikTokUsername(tiktokUsername).take(40),
                "totalParticipants" to totalParticipants.coerceIn(0, 1_000_000).toLong(),
                "topWinners" to winnerMaps,
                "mode" to mode.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (safeRoundId != null) {
                // Idempotent create inside transaction: retries after transient errors or partial status failures
                // never duplicate a round record and stay compatible with immutable rounds rules.
                db.runTransaction { tx ->
                    requireUserId()
                    val existing = tx.get(docRef)
                    if (existing.exists()) {
                        // An ambiguous retry may only confirm the same immutable payload.
                        check(payload.filterKeys { it != "createdAt" }.all { (key, value) ->
                            existing.get(key) == value
                        }) { "Round ID already contains a different result" }
                    } else {
                        val completedRef = completedItem?.let { queueCollection(uid).document(it.id) }
                        val nextRef = nextItem?.let { queueCollection(uid).document(it.id) }
                        fun verify(item: QueueItem, snap: com.google.firebase.firestore.DocumentSnapshot) {
                            check(snap.exists() && snap.getString("itemInstanceId").orEmpty().trim() == item.itemInstanceId.trim() &&
                                snap.get("answers") == item.answers && snap.getString("promptLabel").orEmpty() == item.promptLabel) {
                                "Question changed before completion"
                            }
                            if (mode == RoundMode.LIVE) check(snap.getString("status") != QueueItemStatus.COMPLETED.name) { "Question already completed" }
                        }
                        if (completedItem != null && completedRef != null) verify(completedItem, tx.get(completedRef))
                        if (nextItem != null && nextRef != null) {
                            check(nextRef != completedRef)
                            verify(nextItem, tx.get(nextRef))
                        }
                        requireUserId()
                        tx.set(docRef, payload)
                        if (mode == RoundMode.LIVE && completedRef != null) tx.update(completedRef, mapOf("status" to QueueItemStatus.COMPLETED.name, "updatedAt" to FieldValue.serverTimestamp()))
                        if (mode == RoundMode.LIVE && nextRef != null) tx.update(nextRef, mapOf("status" to QueueItemStatus.ACTIVE.name, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    Unit
                }.await()
            } else {
                requireUserId()
                docRef.set(payload).await()
            }
            pruneExpiredRounds()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Deletes round history entries older than 30 minutes (ROUND_TTL_MS) from Firestore.
     */
    suspend fun pruneExpiredRounds(): Result<Int> {
        var path = "users/session/rounds"
        return try {
            val uid = requireUserId()
            val cutoffTimestamp = com.google.firebase.Timestamp(
                java.util.Date(System.currentTimeMillis() - ROUND_TTL_MS)
            )
            val expiredSnap = roundsCollection(uid)
                .whereLessThan("createdAt", cutoffTimestamp)
                .get()
                .await()
            if (expiredSnap.isEmpty) return Result.success(0)
            expiredSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                requireUserId()
                batch.commit().await()
            }
            Result.success(expiredSnap.size())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRound(roundId: String): Result<Unit> {
        var path = "users/session/rounds/$roundId"
        return try {
            val uid = requireUserId()
            val docRef = roundsCollection(uid).document(roundId)
            path = docRef.path
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val ROUND_TTL_MS: Long = 30L * 60L * 1000L
    }

    /**
     * Permanently deletes the authenticated user's queue items, round history, and profile document
     * (required for Google Play user data deletion compliance).
     */
    suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users/session"
        return try {
            val uid = requireUserId()
            val queueSnap = queueCollection(uid).get(com.google.firebase.firestore.Source.SERVER).await()
            val roundsSnap = roundsCollection(uid).get(com.google.firebase.firestore.Source.SERVER).await()
            val docsToDelete = queueSnap.documents + roundsSnap.documents
            docsToDelete.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                requireUserId()
                batch.commit().await()
            }
            path = userDoc(uid).path
            requireUserId()
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val target = firestoreError ?: (error as? Exception)
        if (target != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(target, op, path)
        }
    }
}
