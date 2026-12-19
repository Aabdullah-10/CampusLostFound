package com.campuslostfound.app.ui.common

import com.campuslostfound.app.BuildConfig

fun resolveImageUrl(path: String?): String? {
    val raw = path?.trim().orEmpty()
    if (raw.isBlank()) return null
    if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
    return BuildConfig.API_BASE_URL.trimEnd('/') + "/" + raw.trimStart('/')
}
