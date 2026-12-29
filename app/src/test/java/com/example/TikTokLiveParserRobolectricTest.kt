package com.example

import com.example.data.live.TikTokLiveCommentParser
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TikTokLiveParserRobolectricTest {

    @Test
    fun parsesEulerStreamBatchAndFiltersNonChatEvents() {
        val batchJson = """
            {
              "messages": [
                {
                  "event": "RoomUser",
                  "viewerCount": 140
                },
                {
                  "event": "Chat",
                  "user": {
                    "userId": "u_77",
                    "uniqueId": "ali_baghdad",
                    "nickname": "علي\u202E البغدادي",
                    "profilePictureUrl": "https://cdn.example.com/a.jpg"
                  },
                  "content": "الجواب بغداد"
                },
                {
                  "event": "Chat",
                  "user": {
                    "uniqueId": "noor_iq",
                    "nickname": "نور",
                    "avatarUrl": "http://insecure.example.com/bad.jpg"
                  },
                  "content": "مدينه بغداد"
                }
              ]
            }
        """.trimIndent()

        var seq = 0L
        val parsed = TikTokLiveCommentParser.parseFrame(
            rawJson = batchJson,
            nextSequence = { ++seq },
            arrivedNano = 100L,
            arrivedEpochMs = 200L
        )

        assertEquals(2, parsed.size)
        assertEquals("ali_baghdad", parsed[0].uniqueUsername)
        assertEquals("علي البغدادي", parsed[0].displayName)
        assertEquals("https://cdn.example.com/a.jpg", parsed[0].avatarUrl)
        assertEquals("الجواب بغداد", parsed[0].text)
        // Insecure http avatar must be stripped
        assertEquals("", parsed[1].avatarUrl)
    }

    @Test
    fun parsesSingleEventRelayPayload() {
        val relayJson = """
            {
              "type": "chat",
              "data": {
                "user": {
                  "userId": "99",
                  "uniqueId": "zaid_iq",
                  "nickname": "زيد"
                },
                "comment": "بغداد"
              }
            }
        """.trimIndent()

        var seq = 0L
        val parsed = TikTokLiveCommentParser.parseFrame(
            rawJson = relayJson,
            nextSequence = { ++seq }
        )
        assertEquals(1, parsed.size)
        assertEquals("zaid_iq", parsed[0].uniqueUsername)
        assertEquals("بغداد", parsed[0].text)
    }
    @Test
    fun detailedFramesReportLossAndPreserveProviderIdentityAndOrdering() {
        var seq = 0L
        val body = """{"messages":[{"event":"chat","user":{"userId":"stable","uniqueId":"name1"},"msgId":"event-1","content":"answer"},{"event":"chat","user":{"userId":"stable","uniqueId":"name2"},"msgId":"event-2","content":"answer"}]}"""
        val frame = TikTokLiveCommentParser.parseFrameDetailed(body, { ++seq }, 100L, 200L)
        assertEquals(2, frame.observed)
        assertEquals(listOf("stable","stable"), frame.comments.map { it.userId })
        assertEquals(listOf("event-1","event-2"), frame.comments.map { it.providerEventId })
        assertEquals(listOf(1L,2L), frame.comments.map { it.sequenceNumber })
        assertEquals(listOf(100L,100L), frame.comments.map { it.arrivedNano })
        val huge = """{"messages":[""" + List(129) { "{}" }.joinToString(",") + "]}"
        val rejected = TikTokLiveCommentParser.parseFrameDetailed(huge, { ++seq }, 101L, 201L)
        assertEquals(129, rejected.dropped)
        assertEquals(0, rejected.comments.size)
        assertEquals(true, TikTokLiveCommentParser.parseFrameDetailed("{", { ++seq }, 102L, 202L).unknownLoss)
    }

    @org.junit.Test fun acceptsFullAnswerLengthWithoutTruncation() {
        val message = "كلمة".repeat(45)
        val json = org.json.JSONObject().put("event", "chat").put("data",
            org.json.JSONObject().put("comment", message).put("user",
                org.json.JSONObject().put("id", "123").put("uniqueId", "participant")))
        val comments = com.example.data.live.TikTokLiveCommentParser.parseFrame(json.toString(), { 1L })
        org.junit.Assert.assertEquals(message, comments.single().text)
    }
}
