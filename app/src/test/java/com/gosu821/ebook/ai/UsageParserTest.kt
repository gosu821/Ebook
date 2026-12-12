package com.gosu821.ebook.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageParserTest {
    @Test fun anthropicTokens() {
        val u = UsageParser.parse(mapOf(
            "Anthropic-Ratelimit-Tokens-Remaining" to "30000", "anthropic-ratelimit-tokens-limit" to "40000",
            "anthropic-ratelimit-tokens-reset" to "2026-12-12T13:40:00Z",
        ))!!
        assertEquals(75, u.percentLeft)
        assertEquals("token", u.unit)
        assertEquals("2026-12-12T13:40:00Z", u.reset)
    }
    @Test fun openAiTokens() {
        val u = UsageParser.parse(mapOf("x-ratelimit-remaining-tokens" to "1000", "x-ratelimit-limit-tokens" to "4000", "x-ratelimit-reset-tokens" to "6s"))!!
        assertEquals(25, u.percentLeft); assertEquals("6s", u.reset)
    }
    @Test fun fallsBackToRequests() {
        val u = UsageParser.parse(mapOf("x-ratelimit-remaining-requests" to "9", "x-ratelimit-limit-requests" to "10"))!!
        assertEquals(90, u.percentLeft); assertEquals("lượt", u.unit)
    }
    @Test fun nothingReported() = assertNull(UsageParser.parse(mapOf("content-type" to "application/json")))
    @Test fun garbageValues() = assertNull(UsageParser.parse(mapOf("x-ratelimit-remaining-tokens" to "abc", "x-ratelimit-limit-tokens" to "10")))
    @Test fun zeroLimitIgnored() = assertNull(UsageParser.parse(mapOf("x-ratelimit-remaining-tokens" to "0", "x-ratelimit-limit-tokens" to "0")))
    @Test fun remainingAboveLimitIsCapped() =
        assertEquals(100, UsageParser.parse(mapOf("x-ratelimit-remaining-tokens" to "50", "x-ratelimit-limit-tokens" to "10"))!!.percentLeft)
}
