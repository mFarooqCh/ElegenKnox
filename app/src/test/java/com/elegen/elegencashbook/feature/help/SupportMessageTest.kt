package com.elegen.elegencashbook.feature.help

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SupportMessageTest {

    private val device = DeviceInfo(appVersion = "1.2.1", androidVersion = "14", deviceModel = "Samsung SM-A515F")

    @Test
    fun `message has category, trimmed description and device line`() {
        val msg = buildSupportMessage(SupportCategory.SHARING, "  Invite link not working \n", device)
        assertEquals(
            "ElegenCashBook support request\n" +
                "Category: Sharing\n\n" +
                "Invite link not working\n\n" +
                "App 1.2.1 · Android 14 · Samsung SM-A515F",
            msg,
        )
    }

    @Test
    fun `whatsapp url targets the support number with the message percent-encoded`() {
        val url = supportWhatsAppUrl("Category: Book\nHi & bye")
        assertEquals(
            "https://wa.me/$SUPPORT_WHATSAPP_NUMBER?text=Category%3A%20Book%0AHi%20%26%20bye",
            url,
        )
    }

    @Test
    fun `support number is digits only, as wa_me requires`() {
        assertTrue(SUPPORT_WHATSAPP_NUMBER.all { it.isDigit() })
    }

    @Test
    fun `submit needs both a category and a non-blank description`() {
        assertFalse(canSubmitSupport(null, "Something broke"))
        assertFalse(canSubmitSupport(SupportCategory.BOOK, "   "))
        assertTrue(canSubmitSupport(SupportCategory.BOOK, "Something broke"))
    }

    @Test
    fun `every category has a distinct user-facing label`() {
        val labels = SupportCategory.entries.map { it.label }
        assertEquals(labels.size, labels.toSet().size)
        assertTrue("Calculator feedback" in labels)
    }
}
