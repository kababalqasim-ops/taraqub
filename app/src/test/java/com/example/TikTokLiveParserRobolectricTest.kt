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
    fun preservesArrivalTimestampsAndMonotonicSequencesAcrossBatchFrames() {
        val batchJson = """
            {
              "messages": [
                {
                  "event": "Chat",
                  "user": { "userId": "1", "uniqueId": "u1", "nickname": "أول" },
                  "content": "بغداد"
                },
                {
                  "event": "Chat",
                  "user": { "userId": "2", "uniqueId": "u2", "nickname": "ثاني" },
                  "content": "بغداد"
                },
                {
                  "event": "Chat",
                  "user": { "userId": "3", "uniqueId": "u3", "nickname": "ثالث" },
                  "content": "بغداد"
                }
              ]
            }
        """.trimIndent()

        var seq = 10L
        val fixedNano = 987_654_321L
        val fixedEpoch = 1_760_000_000_123L
        val parsed = TikTokLiveCommentParser.parseFrame(
            rawJson = batchJson,
            nextSequence = { ++seq },
            arrivedNano = fixedNano,
            arrivedEpochMs = fixedEpoch
        )

        assertEquals(3, parsed.size)
        assertEquals(listOf(11L, 12L, 13L), parsed.map { it.sequenceNumber })
        parsed.forEach { comment ->
            assertEquals(fixedNano, comment.arrivedNano)
            assertEquals(fixedEpoch, comment.arrivedEpochMs)
        }
    }
}
