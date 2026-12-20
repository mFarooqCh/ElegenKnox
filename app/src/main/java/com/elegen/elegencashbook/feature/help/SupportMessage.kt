package com.elegen.elegencashbook.feature.help

import java.net.URLEncoder

/** wa.me wants the international number with no "+", spaces or dashes. */
const val SUPPORT_WHATSAPP_NUMBER = "923171120889"

enum class SupportCategory(val label: String) {
    BOOK("Book"),
    BUSINESS("Business"),
    LOGIN("Login"),
    SHARING("Sharing"),
    CALCULATOR_FEEDBACK("Calculator feedback"),
    OTHER("Other"),
}

data class DeviceInfo(val appVersion: String, val androidVersion: String, val deviceModel: String)

fun canSubmitSupport(category: SupportCategory?, description: String): Boolean =
    category != null && description.isNotBlank()

/** Deliberately carries no uid/email/balance: the user sees and sends this from their own WhatsApp. */
fun buildSupportMessage(category: SupportCategory, description: String, device: DeviceInfo): String =
    "ElegenCashBook support request\n" +
        "Category: ${category.label}\n\n" +
        "${description.trim()}\n\n" +
        "App ${device.appVersion} · Android ${device.androidVersion} · ${device.deviceModel}"

// URLEncoder is form-encoding ("+" for space); WhatsApp shows a literal "+" unless spaces are %20.
fun supportWhatsAppUrl(message: String): String =
    "https://wa.me/$SUPPORT_WHATSAPP_NUMBER?text=" + URLEncoder.encode(message, "UTF-8").replace("+", "%20")
