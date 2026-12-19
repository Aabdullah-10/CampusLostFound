package com.campuslostfound.app.ui.common

import android.content.Context
import com.campuslostfound.app.R

fun categoryLabel(context: Context, raw: String?): String {
    val value = raw?.trim().orEmpty()
    if (value.isBlank()) return context.getString(R.string.category_other)
    return when (value.uppercase()) {
        "ELECTRONICS" -> context.getString(R.string.category_electronics)
        "CARDS_IDS" -> context.getString(R.string.category_cards_ids)
        "WALLETS_MONEY" -> context.getString(R.string.category_wallets_money)
        "KEYS" -> context.getString(R.string.category_keys)
        "BAGS_CLOTHES" -> context.getString(R.string.category_bags_clothes)
        "DOCUMENTS_BOOKS" -> context.getString(R.string.category_documents_books)
        "OTHER" -> context.getString(R.string.category_other)
        else -> if (value.any { it in '\u0600'..'\u06FF' }) value else context.getString(R.string.category_other)
    }
}

fun cleanLocation(raw: String?): String {
    val value = raw?.trim().orEmpty()
    if (value.isBlank()) return ""
    val paren = Regex("""^(.+?)\s*\((.+?)\)\s*$""").matchEntire(value)
    if (paren != null) {
        val a = paren.groupValues[1].trim()
        val b = paren.groupValues[2].trim()
        if (a == b) return a
    }
    return value
}
