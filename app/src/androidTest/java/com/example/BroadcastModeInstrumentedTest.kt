package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.QueueItem
import com.example.data.model.UserProfile
import com.example.ui.screens.BroadcastAudienceScreen
import com.example.ui.screens.LiveBoardScreen
import com.example.ui.screens.buildAudiencePresentation
import com.example.ui.state.LiveBoardState
import com.example.ui.theme.TaraqqubTheme
import org.junit.Rule
import org.junit.Test

class BroadcastModeInstrumentedTest {
    @get:Rule val compose = createComposeRule()

    @Test fun creatorOpensReadOnlyAudienceAndReturnsWithoutStartingOrResettingRound() {
        val inAudience = mutableStateOf(false)
        var roundMutations = 0
        val item = QueueItem(id="slot_0",itemInstanceId="v1",promptLabel="Public question",answers=listOf("SECRET_ANSWER"))
        val state=LiveBoardState(activeQueueItemId=item.id,activeQueueItemInstanceId=item.itemInstanceId, connectionStatus=com.example.data.model.LiveConnectionStatus.CONNECTED_LIVE)
        val profile=UserProfile()
        compose.setContent {
            TaraqqubTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    if (inAudience.value) {
                        BroadcastAudienceScreen(buildAudiencePresentation(state,listOf(item),profile),onExit={inAudience.value=false})
                    } else {
                        LiveBoardScreen(
                            liveState=state,profile=profile,queueItems=listOf(item),
                            onConnectLive={},onDisconnect={},onStartOrResumeRound={roundMutations++},
                            onPauseRound={roundMutations++},onResetRound={roundMutations++},
                            onCompleteAndAdvance={roundMutations++},onNavigateToQueue={},
                            onSelectDisplayMode={},onSaveStreamBrand={_,_->},canEnterAudience=true,onEnterAudience={inAudience.value=true}
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("creator_screen").assertIsDisplayed()
        compose.onNodeWithTag("enter_audience_button").performScrollTo().performClick()
        compose.onNodeWithTag("audience_screen").assertIsDisplayed()
        compose.onNodeWithTag("creator_screen").assertDoesNotExist()
        compose.onNodeWithTag("play_pause_round_button").assertDoesNotExist()
        compose.onNodeWithText("SECRET_ANSWER").assertDoesNotExist()
        compose.onNodeWithTag("exit_audience_button").performTouchInput { longClick() }
        compose.onNodeWithTag("creator_screen").assertIsDisplayed()
        compose.runOnIdle { check(roundMutations==0) }
    }
}
