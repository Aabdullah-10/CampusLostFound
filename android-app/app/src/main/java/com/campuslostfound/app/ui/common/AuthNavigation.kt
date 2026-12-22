package com.campuslostfound.app.ui.common

import android.app.Activity
import android.content.Intent
import com.campuslostfound.app.ui.admin.AdminActivity
import com.campuslostfound.app.ui.auth.LoginActivity
import com.campuslostfound.app.ui.home.HomeActivity

fun isAdminRole(role: String?): Boolean = role?.trim().equals("admin", ignoreCase = true)

fun destinationForRole(role: String?): Class<out Activity> {
    return if (isAdminRole(role)) AdminActivity::class.java else HomeActivity::class.java
}

fun navigateAfterAuthentication(activity: Activity, role: String?) {
    val intent = Intent(activity, destinationForRole(role))
    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    activity.startActivity(intent)
    activity.finish()
}

fun navigateToUnauthenticated(activity: Activity) {
    val intent = Intent(activity, LoginActivity::class.java)
    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    activity.startActivity(intent)
    activity.finish()
}
