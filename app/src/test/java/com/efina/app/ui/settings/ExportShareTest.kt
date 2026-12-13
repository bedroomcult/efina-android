package com.efina.app.ui.settings

import com.efina.app.data.remote.dto.ExportTransactionDto
import com.efina.app.ui.routeForUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportShareTest {

    @Test
    fun `csv mirrors web columns and quotes text fields`() {
        val csv = ExportShare.transactionsCsv(
            listOf(
                ExportTransactionDto(
                    amount = -25000.0, type = "expense", description = "Say, \"hi\"",
                    date = "2026-12-13T08:30:00.000Z", account_name = "Cash",
                    parent_category_name = "Food", category_name = "Lunch"
                )
            )
        )
        val lines = csv.lines()
        assertEquals("Date,Time,Description,Type,Amount,Account,Parent Category,Category", lines[0])
        assertEquals(
            "2026-12-13,08:30,\"Say, \"\"hi\"\"\",expense,-25000.0,\"Cash\",\"Food\",\"Lunch\"",
            lines[1]
        )
    }

    @Test
    fun `reset deep links carry the token`() {
        val byScheme = routeForUri("efina://app/reset-password?token=abc%3D")
        assertEquals("reset_password?token=abc%253D", byScheme)
        val byHost = routeForUri("https://efina.himz.my.id/reset-password?token=xyz")
        assertEquals("reset_password?token=xyz", byHost)
        val bare = routeForUri("efina://app/reset-password")
        assertEquals("reset_password", bare)
    }

    @Test
    fun `unknown and normal links unchanged`() {
        assertEquals("settings", routeForUri("efina://app/settings"))
        assertEquals(null, routeForUri("efina://app/reset-passwords"))
        assertTrue(routeForUri("efina://app/transfer")!!.contains("mode=transfer"))
    }
}
