package check

import com.example.data.model.*
import com.example.ui.screens.buildAudiencePresentation
import com.example.ui.state.LiveBoardState

fun main() {
    val question = QueueItem(id="slot_0",itemInstanceId="current",promptLabel="Public Question",answers=listOf("SECRET_ANSWER"))
    val winner=MatchedWinner(1,"PRIVATE_ID","PRIVATE_HANDLE","Public Winner","","SECRET_COMMENT","SECRET_ANSWER",0L,143L,0L)
    val current=LiveBoardState(activeQueueItemId=question.id,activeQueueItemInstanceId=question.itemInstanceId,
        roundStarted=true,roundRunning=true,winners=listOf(winner),connectionStatus=LiveConnectionStatus.CONNECTED_LIVE,
        currentMode=RoundMode.LIVE,resultRoundMode=RoundMode.LIVE,resultQuestionLabel="Public Question",
        latestCommentPreview="PRIVATE_PREVIEW",connectionError="PRIVATE_ERROR",bridgeApiKeySet=true)
    val profile=UserProfile(email="private@example.com",showAvatars=false)
    val clean=buildAudiencePresentation(current,listOf(question),profile)
    check(clean.winners.single().name=="Public Winner")
    check(clean.winners.single().rank==1)
    check(clean.winners.single().elapsedMs==143L)
    check(clean.winners.single().avatarUrl.isEmpty())
    listOf("SECRET_ANSWER","SECRET_COMMENT","PRIVATE_ID","PRIVATE_HANDLE","PRIVATE_PREVIEW","PRIVATE_ERROR","private@example.com").forEach {
        check(it !in clean.toString())
    }
    check(!clean.simulation&&!clean.invalid)
    val invalid=buildAudiencePresentation(current.copy(roundIntegrityError="secret reason"),listOf(question),profile)
    check(invalid.invalid&&invalid.winners.isEmpty()&&"secret reason" !in invalid.toString())
    val stale=buildAudiencePresentation(current.copy(activeQueueItemInstanceId="old"),listOf(question),profile)
    check(stale.invalid&&stale.winners.isEmpty())
    val pending=buildAudiencePresentation(current.copy(resultRoundMode=RoundMode.SIMULATION,roundPendingSave=true,roundRunning=false),listOf(question),profile)
    check(pending.simulation&&pending.pending&&pending.winners.size==1)
    val edited=buildAudiencePresentation(current,listOf(question.copy(promptLabel="Changed Prompt")),profile)
    check(edited.question=="Public Question")
    val ready=buildAudiencePresentation(current.copy(roundRunning=false,roundStarted=false),listOf(question),profile)
    check(ready.winners.isEmpty())
    for (mode in WinnerDisplayMode.entries) {
        check(buildAudiencePresentation(current.copy(winnerDisplayMode=mode),listOf(question),profile).layout==mode)
    }
    println("AUDIENCE PRESENTATION PASS: public-only fields, ordering, secret exclusion, no avatars, invalid/stale result protection, simulation labeling, pending save, frozen title, waiting state, four layouts")
}
