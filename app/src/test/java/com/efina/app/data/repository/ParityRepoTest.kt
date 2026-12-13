package com.efina.app.data.repository

import com.efina.app.data.remote.api.EfinaApi
import com.efina.app.data.remote.dto.SessionDeviceDto
import com.efina.app.data.remote.dto.UserStatsDto
import com.efina.app.data.remote.dto.UserStatsResponseDto
import com.efina.app.data.remote.interceptor.TokenManager
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class ParityRepoTest {

    private val api = mockk<EfinaApi>()
    private val tokenManager = mockk<TokenManager>(relaxed = true)
    private val auth = AuthRepositoryImpl(api, tokenManager)
    private val insights = InsightsRepositoryImpl(api)

    @Test
    fun `getSessions maps is_current flag`() = runTest {
        coEvery { api.getSessions() } returns Response.success(
            listOf(
                SessionDeviceDto(
                    id = "s1", device_info = "Pixel", ip_address = "1.2.3.4",
                    last_active = "now", created_at = "then", is_current = 1
                )
            )
        )
        val sessions = auth.getSessions().getOrThrow()
        assertEquals(1, sessions.size)
        assertTrue(sessions[0].isCurrent)
        assertEquals("Pixel", sessions[0].deviceInfo)
    }

    @Test
    fun `getUserStats unwraps stats envelope`() = runTest {
        coEvery { api.getUserStats() } returns Response.success(
            UserStatsResponseDto(
                stats = UserStatsDto(
                    active_streak = 5, total_transactions = 42, xp = 120, level = 3,
                    tier = "gold", xp_to_next_level = 30, xp_progress_percent = 75
                )
            )
        )
        val stats = insights.getUserStats().getOrThrow()
        assertEquals(3, stats.level)
        assertEquals("gold", stats.tier)
        assertEquals(75, stats.xpProgressPercent)
    }

    @Test
    fun `revokeSession surfaces server error`() = runTest {
        coEvery { api.revokeSession(id = "s1", allOther = null) } returns
            Response.error<Unit>(404, "{}".toResponseBody())
        assertTrue(auth.revokeSession("s1").isFailure)
    }

    @Test
    fun `confirmPasswordReset sends token and password`() = runTest {
        coEvery { api.confirmPasswordReset(any()) } returns Response.success(Unit)
        assertTrue(auth.confirmPasswordReset(" tok ", "secret1").isSuccess)
    }
}
