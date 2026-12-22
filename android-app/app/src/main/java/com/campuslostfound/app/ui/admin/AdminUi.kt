package com.campuslostfound.app.ui.admin

import android.content.Context
import com.campuslostfound.app.R
import com.campuslostfound.app.data.remote.ApiException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

enum class AdminErrorKind {
    GENERIC,
    NO_INTERNET,
    SERVER,
    UNAUTHORIZED,
    FORBIDDEN
}

fun adminErrorKind(error: Throwable): AdminErrorKind {
    return when (error) {
        is ApiException -> when (error.code) {
            401 -> AdminErrorKind.UNAUTHORIZED
            403 -> AdminErrorKind.FORBIDDEN
            else -> AdminErrorKind.GENERIC
        }
        is UnknownHostException -> AdminErrorKind.NO_INTERNET
        is SocketTimeoutException, is IOException -> AdminErrorKind.SERVER
        else -> AdminErrorKind.GENERIC
    }
}

fun adminErrorMessage(context: Context, kind: AdminErrorKind, fallback: String? = null): String {
    return when (kind) {
        AdminErrorKind.NO_INTERNET -> context.getString(R.string.error_no_internet)
        AdminErrorKind.SERVER -> context.getString(R.string.error_server_unavailable)
        AdminErrorKind.UNAUTHORIZED -> context.getString(R.string.admin_session_expired)
        AdminErrorKind.FORBIDDEN -> context.getString(R.string.admin_not_admin)
        AdminErrorKind.GENERIC -> fallback?.takeIf { it.isNotBlank() } ?: context.getString(R.string.error_generic)
    }
}

fun adminStatusLabelRes(status: String?): Int = when (status?.trim()?.uppercase()) {
    "PENDING" -> R.string.item_review_status_pending
    "APPROVED" -> R.string.item_review_status_approved
    "REJECTED" -> R.string.item_review_status_rejected
    "DELIVERED" -> R.string.item_review_status_delivered
    else -> R.string.status_unknown_ar
}

fun adminStatusBackgroundRes(status: String?): Int = when (status?.trim()?.uppercase()) {
    "PENDING" -> R.drawable.bg_item_status_pending
    "APPROVED" -> R.drawable.bg_item_status_approved
    "REJECTED" -> R.drawable.bg_item_status_rejected
    "DELIVERED" -> R.drawable.bg_item_status_delivered
    else -> R.drawable.bg_item_status_pending
}

fun adminStatusTextColorRes(status: String?): Int = when (status?.trim()?.uppercase()) {
    "PENDING" -> R.color.status_pending_text
    "APPROVED" -> R.color.status_approved_text
    "REJECTED" -> R.color.status_rejected_text
    "DELIVERED" -> R.color.status_delivered_text
    else -> R.color.status_pending_text
}

fun adminReportTypeLabelRes(type: String?): Int = when (type?.trim()?.uppercase()) {
    "LOST" -> R.string.admin_report_type_lost
    "FOUND" -> R.string.admin_report_type_found
    else -> R.string.admin_report_type_other
}

fun itemAdminStatus(itemStatus: String?, deliveredAt: String?): String? {
    if (!deliveredAt.isNullOrBlank()) return "DELIVERED"
    return itemStatus?.trim()?.uppercase()?.takeIf {
        it in setOf("PENDING", "APPROVED", "REJECTED", "DELIVERED")
    }
}
