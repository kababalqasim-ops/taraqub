package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.firestore.QueueSlotAllocator
import com.example.data.firestore.TaraqqubRepository
import com.example.data.model.QueueItemStatus
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import com.google.android.gms.tasks.Task
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.UUID

/**
 * Real end-to-end integration tests exercising TaraqqubRepository.runTransaction
 * against the local Firebase Auth Emulator (127.0.0.1:9099) and Firestore Emulator (127.0.0.1:8086)
 * enforcing the exact project firestore.rules.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TaraqqubRepositoryEmulatorTest {

    private companion object {
        const val PROJECT_ID = "demo-taraqqub-int"
        const val AUTH_HOST = "127.0.0.1"
        const val AUTH_PORT = 9099
        const val FIRESTORE_HOST = "127.0.0.1"
        const val FIRESTORE_PORT = 8086
        @Volatile private var emulatorsConfiguredForApp: String? = null
    }

    private lateinit var app: FirebaseApp
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var repository: TaraqqubRepository
    private lateinit var uid: String
    private lateinit var email: String
    private var skipCleanup = false

    private fun <T> awaitTaskWithLooper(task: Task<T>, label: String, timeoutMs: Long = 10_000L): T {
        val deadline = System.currentTimeMillis() + timeoutMs
        val mainLooper = shadowOf(Looper.getMainLooper())
        while (!task.isComplete && System.currentTimeMillis() < deadline) {
            mainLooper.idle()
            Thread.sleep(20)
        }
        if (!task.isComplete) {
            error("Timed out after ${timeoutMs}ms waiting for Firebase Task: $label")
        }
        task.exception?.let { throw it }
        return task.result
    }

    private fun isPortOpen(host: String, port: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(host, port), 500) }
        true
    } catch (_: Exception) {
        false
    }

    @Before
    fun setUp() {
        assumeTrue(
            "Local Auth/Firestore emulators must be running on 127.0.0.1:9099 & 127.0.0.1:8086",
            isPortOpen(AUTH_HOST, AUTH_PORT) && isPortOpen(FIRESTORE_HOST, FIRESTORE_PORT)
        )

        val context = ApplicationProvider.getApplicationContext<Context>()
        val options = FirebaseOptions.Builder()
            .setProjectId(PROJECT_ID)
            .setApplicationId("1:1234567890:android:abcdef123456")
            .setApiKey("fake-local-emulator-api-key")
            .build()

        // Reuse the DEFAULT FirebaseApp across tests so FirebaseAuth's static emulator registry
        // never hits a deleted-app reference between Robolectric test methods.
        app = FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
            ?: FirebaseApp.initializeApp(context, options)

        check(app.options.projectId == PROJECT_ID) { "Refusing to run integration tests against a non-demo Firebase project" }
        auth = FirebaseAuth.getInstance(app)
        db = FirebaseFirestore.getInstance(app)
        if (emulatorsConfiguredForApp != app.name) {
            auth.useEmulator(AUTH_HOST, AUTH_PORT)
            db.useEmulator(FIRESTORE_HOST, FIRESTORE_PORT)
            db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
            emulatorsConfiguredForApp = app.name
        }

        // Create a real verified Gmail account in the local Auth Emulator
        val suffix = UUID.randomUUID().toString().replace("-", "").take(8)
        email = "host.$suffix@gmail.com"
        val password = "TestPassword123!"
        uid = createVerifiedAuthUser(email, password)
        awaitTaskWithLooper(auth.signInWithEmailAndPassword(email, password), "signInWithEmailAndPassword")
        awaitTaskWithLooper(auth.currentUser!!.getIdToken(true), "getIdToken(true)")

        repository = TaraqqubRepository(
            db = db,
            userIdProvider = { auth.currentUser?.uid ?: throw IllegalStateException("unauthenticated") }
        )
        skipCleanup = false
    }

    @After
    fun tearDown() {
        if (!skipCleanup && ::uid.isInitialized) {
            runCatching { clearEmulatorUserDocs() }
        }
        if (::auth.isInitialized) {
            runCatching { auth.signOut() }
        }
    }

    private fun createVerifiedAuthUser(email: String, password: String): String {
        val createJson = """{"email":"$email","password":"$password","emailVerified":true}"""
        val createResp = httpPostJson(
            "http://$AUTH_HOST:$AUTH_PORT/identitytoolkit.googleapis.com/v1/projects/$PROJECT_ID/accounts",
            createJson,
            bearerToken = "owner"
        )
        return Regex(""""localId"\s*:\s*"([^"]+)"""").find(createResp)?.groupValues?.get(1)
            ?: error("Auth Emulator admin create missing localId: $createResp")
    }

    private fun seedLegacyRandomDoc(docId: String, orderIndex: Int, answer: String) {
        val nowIso = java.time.Instant.now().minusSeconds(10).toString()
        val body = """
            {
              "fields": {
                "userId": {"stringValue": "$uid"},
                "orderIndex": {"integerValue": "$orderIndex"},
                "promptLabel": {"stringValue": "قديم $orderIndex"},
                "answers": {"arrayValue": {"values": [{"stringValue": "$answer"}]}},
                "normalizedAnswers": {"arrayValue": {"values": [{"stringValue": "$answer"}]}},
                "status": {"stringValue": "WAITING"},
                "createdAt": {"timestampValue": "$nowIso"},
                "updatedAt": {"timestampValue": "$nowIso"}
              }
            }
        """.trimIndent()
        httpPatchJson(
            "http://$FIRESTORE_HOST:$FIRESTORE_PORT/v1/projects/$PROJECT_ID/databases/(default)/documents/users/$uid/answer_queue/$docId",
            body,
            bearerToken = "owner"
        )
    }

    private fun clearEmulatorUserDocs() {
        val req = URL("http://$FIRESTORE_HOST:$FIRESTORE_PORT/emulator/v1/projects/$PROJECT_ID/databases/(default)/documents/users/$uid")
        val conn = req.openConnection() as HttpURLConnection
        conn.requestMethod = "DELETE"
        conn.connectTimeout = 2000
        conn.readTimeout = 2000
        conn.responseCode
        conn.disconnect()
    }

    private fun httpPostJson(urlStr: String, body: String, bearerToken: String? = null): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            if (bearerToken != null) setRequestProperty("Authorization", "Bearer $bearerToken")
            connectTimeout = 3000
            readTimeout = 3000
        }
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.readText().orEmpty()
        val code = conn.responseCode
        conn.disconnect()
        if (code !in 200..299) {
            error("HTTP $code from $urlStr: $text")
        }
        return text
    }

    private fun httpPatchJson(urlStr: String, body: String, bearerToken: String): String {
        val client = java.net.http.HttpClient.newHttpClient()
        val request = java.net.http.HttpRequest.newBuilder()
            .uri(java.net.URI.create(urlStr))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer $bearerToken")
            .timeout(java.time.Duration.ofSeconds(5))
            .method("PATCH", java.net.http.HttpRequest.BodyPublishers.ofString(body, Charsets.UTF_8))
            .build()
        val response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString(Charsets.UTF_8))
        if (response.statusCode() !in 200..299) {
            error("HTTP ${response.statusCode()} from $urlStr: ${response.body()}")
        }
        return response.body()
    }

    @Test
    fun repository_concurrentAdditions_allocateDistinctSlotsAndOrders() = runBlocking {
        val results = withContext(Dispatchers.IO) {
            listOf(
                async { repository.addQueueItem(0, "س1", listOf("بغداد"), true) },
                async { repository.addQueueItem(0, "س2", listOf("البصرة"), true) }
            ).awaitAll()
        }
        assertTrue("Both concurrent adds must succeed via transaction retry: $results", results.all { it.isSuccess })
        val id1 = results[0].getOrThrow()
        val id2 = results[1].getOrThrow()
        assertNotEquals("Concurrent additions must land in distinct slots", id1, id2)
        assertTrue(QueueSlotAllocator.isValidSlotId(id1))
        assertTrue(QueueSlotAllocator.isValidSlotId(id2))

        val snap = db.collection("users").document(uid).collection("answer_queue").get().await()
        assertEquals(2, snap.size())
        assertEquals(2, snap.documents.mapNotNull { it.getLong("orderIndex") }.toSet().size)
    }

    @Test
    fun repository_contentionOnSameSlotAndConditionalUpdate_preventsStaleOverwrite() = runBlocking {
        val slotId = repository.addQueueItem(0, "س أصلي", listOf("بغداد"), true).getOrThrow()
        val initialSnap = db.collection("users").document(uid).collection("answer_queue").document(slotId).get().await()
        val originalInstanceId = initialSnap.getString("itemInstanceId")!!

        // Replace slot atomically with a new question version
        val replaceRes = repository.addBulkQueueItems(listOf(listOf("دمشق")), replaceExisting = true, smartArabic = true)
        assertTrue("replaceExisting must succeed: $replaceRes", replaceRes.isSuccess)

        val replacedSnap = db.collection("users").document(uid).collection("answer_queue").document("slot_0").get().await()
        val newInstanceId = replacedSnap.getString("itemInstanceId")!!
        assertNotEquals("itemInstanceId MUST rotate on slot replacement", originalInstanceId, newInstanceId)

        // Conditional update carrying the old instanceId MUST fail and preserve the new question untouched
        val staleReveal = repository.updateQueueItem(
            itemId = "slot_0",
            status = QueueItemStatus.REVEALED,
            expectedInstanceId = originalInstanceId
        )
        assertTrue("Stale conditional update must fail", staleReveal.isFailure)

        val afterSnap = db.collection("users").document(uid).collection("answer_queue").document("slot_0").get().await()
        assertEquals("WAITING", afterSnap.getString("status"))
        assertEquals(listOf("دمشق"), afterSnap.get("answers"))
        assertEquals(newInstanceId, afterSnap.getString("itemInstanceId"))
    }

    @Test
    fun repository_failedTransaction_preservesOldQuestionData() = runBlocking {
        repository.addQueueItem(0, "السؤال المحمي", listOf("النجف"), true).getOrThrow()
        val beforeSnap = db.collection("users").document(uid).collection("answer_queue").document("slot_0").get().await()
        val oldInstance = beforeSnap.getString("itemInstanceId")!!

        // Invalid orderIndex conflict (update with occupied orderIndex) or invalid blank answer fails cleanly
        repository.addQueueItem(1, "السؤال الثاني", listOf("كربلاء"), true).getOrThrow()
        val conflictRes = repository.updateQueueItem(itemId = "slot_0", orderIndex = 1, expectedInstanceId = oldInstance)
        assertTrue("Conflicting orderIndex update must fail", conflictRes.isFailure)

        val afterSnap = db.collection("users").document(uid).collection("answer_queue").document("slot_0").get().await()
        assertEquals(0L, afterSnap.getLong("orderIndex"))
        assertEquals(listOf("النجف"), afterSnap.get("answers"))
        assertEquals(oldInstance, afterSnap.getString("itemInstanceId"))
    }

    @Test
    fun repository_legacyMigrationOverflow_preservesDocsAndRetryAfterDeleteSucceeds() = runBlocking {
        // Fill all 40 deterministic slots via bulk replace
        val forty = (1..40).map { listOf("جواب_$it") }
        assertTrue(repository.addBulkQueueItems(forty, replaceExisting = true, smartArabic = true).isSuccess)

        // Seed 2 legacy random-ID docs beyond the 40 cap
        seedLegacyRandomDoc("legacy_overflow_1", 0, "قديم1")
        seedLegacyRandomDoc("legacy_overflow_2", 1, "قديم2")

        // Migration must NOT delete overflow legacy docs
        val plan1 = repository.migrateLegacyQueueIfNeeded(uid).getOrThrow()
        assertEquals(0, plan1.migratedCount)
        assertEquals(2, plan1.overflowLegacyCount)
        assertTrue(db.collection("users").document(uid).collection("answer_queue").document("legacy_overflow_1").get().await().exists())
        assertTrue(db.collection("users").document(uid).collection("answer_queue").document("legacy_overflow_2").get().await().exists())

        // Adding a 41st item must fail without losing legacy docs
        val add41 = repository.addQueueItem(0, "فائض", listOf("زيادة"), true)
        assertTrue("41st item must be rejected", add41.isFailure)

        // Free 1 slot and retry migration -> moves exactly 1 legacy doc atomically, preserves the other
        assertTrue(repository.deleteQueueItem("slot_39").isSuccess)
        val plan2 = repository.migrateLegacyQueueIfNeeded(uid).getOrThrow()
        assertEquals(1, plan2.migratedCount)
        assertEquals(1, plan2.overflowLegacyCount)

        val finalSnap = db.collection("users").document(uid).collection("answer_queue").get().await()
        assertEquals(41, finalSnap.size()) // 40 slots + 1 surviving unmigrated overflow legacy doc (zero data loss)
        assertFalse(
            finalSnap.documents.any { it.id == "legacy_overflow_1" } &&
                finalSnap.documents.any { it.id == "legacy_overflow_2" }
        )
    }

    @Test
    fun repository_capAt40_enforcedAcrossConcurrentAddAndReplace() = runBlocking {
        val forty = (1..40).map { listOf("س_$it") }
        assertEquals(40, repository.addBulkQueueItems(forty, replaceExisting = true, smartArabic = true).getOrThrow())

        val oldIds = db.collection("users").document(uid).collection("answer_queue").get().await()
            .documents.associate { it.id to it.getString("itemInstanceId") }
        assertEquals(40, oldIds.size)

        // 41st add MUST fail
        val over = repository.addQueueItem(5, "س41", listOf("فائض"), true)
        assertTrue(over.isFailure)

        // Full replace MUST succeed and rotate EVERY slot's itemInstanceId
        val fortyNew = (1..40).map { listOf("جديد_$it") }
        assertEquals(40, repository.addBulkQueueItems(fortyNew, replaceExisting = true, smartArabic = true).getOrThrow())

        val newSnap = db.collection("users").document(uid).collection("answer_queue").get().await()
        assertEquals(40, newSnap.size())
        for (doc in newSnap.documents) {
            val newInst = doc.getString("itemInstanceId")!!
            assertNotEquals("Slot ${doc.id} MUST rotate itemInstanceId on replace", oldIds[doc.id], newInst)
        }
    }

    @Test
    fun repository_concurrentSameSlotContention_neverCorruptsAndRetriesCleanly() = runBlocking {
        repository.addQueueItem(0, "الأصل", listOf("بغداد"), true).getOrThrow()
        val originalInst = db.collection("users").document(uid)
            .collection("answer_queue").document("slot_0").get().await()
            .getString("itemInstanceId")!!

        // Fire two truly concurrent transactions targeting slot_0:
        // (1) bulk replace replacing slot_0 with a new question ("عمان")
        // (2) conditional reveal carrying originalInst
        val results = withContext(Dispatchers.IO) {
            val replaceTask = async {
                repository.addBulkQueueItems(listOf(listOf("عمان")), replaceExisting = true, smartArabic = true)
            }
            val revealTask = async {
                repository.updateQueueItem(
                    itemId = "slot_0",
                    status = QueueItemStatus.REVEALED,
                    expectedInstanceId = originalInst
                )
            }
            replaceTask.await() to revealTask.await()
        }

        val (replaceRes, _) = results
        assertTrue("Replace transaction must succeed (retrying on contention if needed): $replaceRes", replaceRes.isSuccess)

        // Regardless of transaction commit order, slot_0 MUST hold the new question "عمان" in WAITING state
        // with a rotated itemInstanceId — NEVER the old REVEALED status on the new question.
        val finalSlot = db.collection("users").document(uid)
            .collection("answer_queue").document("slot_0").get().await()
        assertEquals(listOf("عمان"), finalSlot.get("answers"))
        assertEquals("WAITING", finalSlot.getString("status"))
        assertNotEquals(originalInst, finalSlot.getString("itemInstanceId"))
    }

    @Test
    fun repository_failedMigrationPermissionDenied_preservesLegacyAndOwnerRetrySucceeds() = runBlocking {
        val legacyId = "legacy_keep_me_1"
        seedLegacyRandomDoc(legacyId, 0, "أمان")

        // Sign in as a second verified Gmail account so Firestore rules genuinely reject migration of owner's legacy doc
        val otherEmail = "other.${UUID.randomUUID().toString().replace("-", "").take(8)}@gmail.com"
        val otherPass = "OtherPass123!"
        createVerifiedAuthUser(otherEmail, otherPass)
        awaitTaskWithLooper(auth.signInWithEmailAndPassword(otherEmail, otherPass), "signInOther")
        awaitTaskWithLooper(auth.currentUser!!.getIdToken(true), "otherToken")

        val failRes = repository.migrateLegacyQueueIfNeeded(uid)
        assertTrue("Migration by non-owner must be rejected by firestore.rules", failRes.isFailure)

        // Sign back in as owner and verify the original legacy doc survived untouched
        awaitTaskWithLooper(auth.signInWithEmailAndPassword(email, "TestPassword123!"), "signInOwnerAgain")
        awaitTaskWithLooper(auth.currentUser!!.getIdToken(true), "ownerTokenAgain")

        val stillThere = db.collection("users").document(uid)
            .collection("answer_queue").document(legacyId).get().await()
        assertTrue("Legacy doc must survive failed migration", stillThere.exists())
        assertEquals(listOf("أمان"), stillThere.get("answers"))

        // Retry with authenticated owner MUST migrate atomically and delete legacy doc
        val retryRes = repository.migrateLegacyQueueIfNeeded(uid)
        assertTrue("Retry migration must succeed: $retryRes", retryRes.isSuccess)
        assertEquals(1, retryRes.getOrThrow().migratedCount)
        assertFalse(
            db.collection("users").document(uid)
                .collection("answer_queue").document(legacyId).get().await().exists()
        )
        val migrated = db.collection("users").document(uid)
            .collection("answer_queue").document("slot_0").get().await()
        assertTrue(migrated.exists())
        assertEquals(listOf("أمان"), migrated.get("answers"))
        assertTrue(!migrated.getString("itemInstanceId").isNullOrBlank())
    }

    @Test
    fun repository_saveCompletedRound_isIdempotentForSameRoundId() = runBlocking {
        val deterministicRoundId = "rnd_slot_0_inst_abc123_1"
        val prompt101 = "س".repeat(101)
        val first = repository.saveCompletedRound(
            promptLabel = prompt101,
            revealedAnswer = "بغداد",
            tiktokUsername = "taraqqub_host",
            totalParticipants = 12,
            winners = emptyList(),
            mode = com.example.data.model.RoundMode.SIMULATION,
            roundId = deterministicRoundId
        )
        assertTrue("First idempotent save must succeed: $first", first.isSuccess)

        // Retry with the exact same roundId MUST succeed without duplicating the round record
        val retry = repository.saveCompletedRound(
            promptLabel = prompt101,
            revealedAnswer = "بغداد",
            tiktokUsername = "taraqqub_host",
            totalParticipants = 12,
            winners = emptyList(),
            mode = com.example.data.model.RoundMode.SIMULATION,
            roundId = deterministicRoundId
        )
        assertTrue("Retry idempotent save must succeed: $retry", retry.isSuccess)

        val roundsSnap = db.collection("users").document(uid).collection("rounds").get().await()
        assertEquals("Deterministic roundId must yield exactly one round document", 1, roundsSnap.size())
        assertEquals("س".repeat(100), roundsSnap.documents[0].getString("promptLabel"))
    }

    @Test
    fun repository_updateQueueItem_staleExpectedInstanceId_protectsPromptAnswersAndStatus() = runBlocking {
        val promptEmoji = "سؤال " + "👨‍👩‍👧‍👦".repeat(3)
        repository.addQueueItem(0, promptEmoji, listOf("بغداد"), true).getOrThrow()
        val oldInstance = db.collection("users").document(uid)
            .collection("answer_queue").document("slot_0").get().await()
            .getString("itemInstanceId")!!

        // Matching version edit succeeds and preserves composite ZWJ emoji in promptLabel
        val validEdit = repository.updateQueueItem(
            itemId = "slot_0",
            promptLabel = promptEmoji,
            answers = listOf("البصرة"),
            status = QueueItemStatus.ACTIVE,
            expectedInstanceId = oldInstance
        )
        assertTrue("Valid versioned update must succeed: $validEdit", validEdit.isSuccess)

        // Replace slot remotely so itemInstanceId rotates
        repository.addBulkQueueItems(listOf(listOf("القاهرة")), replaceExisting = true, smartArabic = true).getOrThrow()
        val newSnap = db.collection("users").document(uid)
            .collection("answer_queue").document("slot_0").get().await()
        val newInstance = newSnap.getString("itemInstanceId")!!
        val newPrompt = newSnap.getString("promptLabel")!!
        assertNotEquals(oldInstance, newInstance)

        // Stale update attempting to mutate promptLabel, answers, and status MUST fail without touching new question
        val staleEdit = repository.updateQueueItem(
            itemId = "slot_0",
            promptLabel = "عنوان قديم",
            answers = listOf("قديم"),
            status = QueueItemStatus.REVEALED,
            expectedInstanceId = oldInstance
        )
        assertTrue("Stale update carrying old instanceId must fail", staleEdit.isFailure)

        val afterSnap = db.collection("users").document(uid)
            .collection("answer_queue").document("slot_0").get().await()
        assertEquals(newPrompt, afterSnap.getString("promptLabel"))
        assertEquals(listOf("القاهرة"), afterSnap.get("answers"))
        assertEquals("WAITING", afterSnap.getString("status"))
        assertEquals(newInstance, afterSnap.getString("itemInstanceId"))
    }
    @Test
    fun completedLiveRoundAndQueueTransitionAreAtomicAndRetrySafe() = runBlocking {
        repository.addQueueItem(0, "First", listOf("answer"), true).getOrThrow()
        repository.addQueueItem(1, "Second", listOf("next"), true).getOrThrow()
        val user = db.collection("users").document(uid)
        val queue = user.collection("answer_queue")
        val first = queue.document("slot_0").get().await().toObject(com.example.data.model.QueueItem::class.java)!!
        val next = queue.document("slot_1").get().await().toObject(com.example.data.model.QueueItem::class.java)!!
        val roundId = java.util.UUID.randomUUID().toString()
        suspend fun save(id: String, completed: com.example.data.model.QueueItem, count: Int) =
            repository.saveCompletedRound("First", "", "host", count, emptyList(),
                com.example.data.model.RoundMode.LIVE, id, completed, next)
        val staleResult = save(java.util.UUID.randomUUID().toString(), first.copy(itemInstanceId="stale"), 1)
        assertTrue(staleResult.isFailure)
        assertEquals(0, user.collection("rounds").get().await().size())
        assertEquals(QueueItemStatus.WAITING.name, queue.document("slot_0").get().await().getString("status"))
        assertTrue(save(roundId, first, 1).isSuccess)
        assertTrue(save(roundId, first, 1).isSuccess)
        assertTrue(save(roundId, first, 2).isFailure)
        assertTrue(save(java.util.UUID.randomUUID().toString(), first, 1).isFailure)
        assertEquals(1, user.collection("rounds").get().await().size())
        assertEquals(QueueItemStatus.COMPLETED.name, queue.document("slot_0").get().await().getString("status"))
        assertEquals(QueueItemStatus.ACTIVE.name, queue.document("slot_1").get().await().getString("status"))
    }
}
