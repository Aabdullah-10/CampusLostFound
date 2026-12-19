package com.campuslostfound.app.ui.common

import com.campuslostfound.app.R

fun custodyStatusLabelRes(status: String?): Int = when (status?.trim()?.uppercase()) {
    "AT_SECURITY" -> R.string.status_at_security
    "WITH_FINDER" -> R.string.status_with_finder
    else -> R.string.status_unknown_ar
}

fun publicationStatusLabelRes(status: String?): Int = when (status?.trim()?.uppercase()) {
    "DRAFT" -> R.string.status_draft
    "PUBLISHED" -> R.string.status_published
    else -> R.string.status_unknown_ar
}
