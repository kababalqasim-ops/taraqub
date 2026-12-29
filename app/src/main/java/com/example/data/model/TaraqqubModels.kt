package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class QueueItemStatus {
    WAITING,
    ACTIVE,
    REVEALED,
    COMPLETED;

    companion object {
        fun fromRaw(raw: String?): QueueItemStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WAITING
    }
}

enum class RoundMode {
    LIVE,
    SIMULATION;

    companion object {
        fun fromRaw(raw: String?): RoundMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SIMULATION
    }
}

enum class AnswerVisibilityState {
    /** Default on live broadcast — text is strictly hidden/masked against cheating */
    MASKED,
    /** Host is holding to peek privately/briefly */
    PEEKING,
    /** Host explicitly revealed the answer to viewers */
    REVEALED
}

enum class LiveConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED_LIVE,
    CONNECTED_SIMULATION,
    ERROR
}

enum class AppAppearance(val label: String) {
    SYSTEM("حسب النظام"),
    LIGHT("فاتح"),
    DARK("داكن");

    companion object {
        fun fromRaw(raw: String?): AppAppearance =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

enum class SupportCategory(val label: String) {
    BUG("خلل تقني"),
    CONNECTION("مشكلة اتصال البث"),
    ACCOUNT("الحساب والدخول"),
    SUGGESTION("اقتراح تطوير"),
    OTHER("أخرى");
}

enum class WinnerDisplayMode(val label: String) {
    PYRAMID("هرمي"),
    SEQUENCE("تسلسلي"),
    CHAMPION("البطل"),
    GRID("شبكة"),
    STRIP("شريط"),
    AUTO_SIZE("تلقائي");

    companion object {
        fun fromRaw(raw: String?): WinnerDisplayMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PYRAMID
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "مضيف ترقب",
    val email: String = "",
    val tiktokUsername: String = "",
    val developerTiktokUrl: String = DEFAULT_DEV_TIKTOK_URL,
    val wssBridgeUrl: String = "",
    val showAvatars: Boolean = true,
    val autoAdvanceQueue: Boolean = false,
    val smartArabicMatch: Boolean = true,
    val equivalentDigits: Boolean = true,
    val equivalentCommas: Boolean = true,
    val privacyMaskInQueue: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val DEFAULT_DEV_TIKTOK_URL = "https://www.tiktok.com/@rabieealiraqi"
    }
}

@Keep
@IgnoreExtraProperties
data class QueueItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderIndex: Long = 0L,
    val promptLabel: String = "",
    val answers: List<String> = emptyList(),
    val normalizedAnswers: List<String> = emptyList(),
    val status: String = QueueItemStatus.WAITING.name,
    val itemInstanceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: QueueItemStatus get() = QueueItemStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class WinnerSummary(
    val rank: Long = 0L,
    val username: String = "",
    val comment: String = "",
    val deltaMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class RoundHistory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val promptLabel: String = "",
    val revealedAnswer: String = "",
    val tiktokUsername: String = "",
    val totalParticipants: Long = 0L,
    val topWinners: List<Map<String, Any>> = emptyList(),
    val mode: String = RoundMode.SIMULATION.name,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedMode: RoundMode get() = RoundMode.fromRaw(mode)

    fun parsedWinners(): List<WinnerSummary> = topWinners.mapIndexed { idx, map ->
        WinnerSummary(
            rank = (map["rank"] as? Number)?.toLong() ?: (idx + 1L),
            username = map["username"] as? String ?: "",
            comment = map["comment"] as? String ?: "",
            deltaMs = (map["deltaMs"] as? Number)?.toLong() ?: 0L
        )
    }
}

data class LiveComment(
    val userId: String,
    val uniqueUsername: String,
    val displayName: String,
    val avatarUrl: String,
    val text: String,
    val arrivedNano: Long,
    val arrivedEpochMs: Long,
    val sequenceNumber: Long
)

data class MatchedWinner(
    val rank: Int,
    val userId: String,
    val uniqueUsername: String,
    val displayName: String,
    val avatarUrl: String,
    val commentText: String,
    val matchedWord: String,
    val arrivedEpochMs: Long,
    val deltaFromStartMs: Long,
    val deltaFromFirstMs: Long
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
