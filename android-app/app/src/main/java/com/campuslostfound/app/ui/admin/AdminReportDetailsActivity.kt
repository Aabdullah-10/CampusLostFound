package com.campuslostfound.app.ui.admin

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.campuslostfound.app.BuildConfig
import com.campuslostfound.app.R
import com.campuslostfound.app.data.remote.AdminApi
import com.campuslostfound.app.data.remote.AdminReportDto
import com.campuslostfound.app.data.remote.ApiException
import com.campuslostfound.app.databinding.ActivityAdminReportDetailsBinding
import com.campuslostfound.app.repository.AdminRepository
import com.campuslostfound.app.repository.SessionRepository
import com.campuslostfound.app.ui.common.ArabicDateFormatter
import com.campuslostfound.app.ui.common.navigateAfterAuthentication
import com.campuslostfound.app.ui.common.navigateToUnauthenticated
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AdminReportDetailsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminReportDetailsBinding
    private val sessionRepository by lazy { SessionRepository(applicationContext) }
    private val adminRepository by lazy { AdminRepository(AdminApi(BuildConfig.API_BASE_URL)) }
    private var reportId: String = ""
    private var authRedirected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminReportDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnBack.setOnClickListener { finish() }
        binding.btnApprove.setOnClickListener { approve() }
        binding.btnReject.setOnClickListener { promptReject() }
        reportId = intent.getStringExtra(EXTRA_REPORT_ID).orEmpty()
        if (reportId.isBlank()) {
            Toast.makeText(this, getString(R.string.error_generic), Toast.LENGTH_LONG).show()
            finish()
            return
        }
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first()
            if (token.isNullOrBlank()) {
                handleAuthFailure()
                return@launch
            }
            binding.progress.visibility = View.VISIBLE
            binding.content.visibility = View.GONE
            val result = adminRepository.reportDetail(reportId, token)
            binding.progress.visibility = View.GONE
            result.fold(
                onSuccess = { report ->
                    binding.content.visibility = View.VISIBLE
                    render(report)
                },
                onFailure = { error -> handleError(error) }
            )
        }
    }

    private fun render(report: AdminReportDto) {
        val unavailable = getString(R.string.admin_details_not_available)
        binding.tvTitle.text = report.itemTitle?.takeIf { it.isNotBlank() } ?: unavailable
        binding.tvStatus.text = getString(adminStatusLabelRes(report.reviewStatus ?: report.status))
        binding.tvReporter.text = report.reporterName?.takeIf { it.isNotBlank() } ?: unavailable
        binding.tvType.text = getString(adminReportTypeLabelRes(report.reportType))
        binding.tvNotes.text = report.notes?.takeIf { it.isNotBlank() } ?: report.rejectReason?.takeIf { it.isNotBlank() } ?: unavailable
        binding.tvCreatedAt.text = ArabicDateFormatter.formatFull(report.createdAt).ifBlank { unavailable }
        binding.tvReviewedAt.text = ArabicDateFormatter.formatFull(report.reviewedAt).ifBlank { unavailable }
    }

    private fun approve() {
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first() ?: return@launch handleAuthFailure()
            binding.progress.visibility = View.VISIBLE
            val result = adminRepository.approveReport(reportId, token)
            binding.progress.visibility = View.GONE
            result.fold(
                onSuccess = {
                    Toast.makeText(this@AdminReportDetailsActivity, getString(R.string.admin_approve_success), Toast.LENGTH_SHORT).show()
                    load()
                },
                onFailure = { handleError(it) }
            )
        }
    }

    private fun promptReject() {
        val input = android.widget.EditText(this)
        input.hint = getString(R.string.admin_reject_reason_hint)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.admin_reject)
            .setView(input)
            .setPositiveButton(R.string.admin_reject) { _, _ ->
                val reason = input.text?.toString()?.trim().orEmpty()
                if (reason.isBlank()) {
                    Toast.makeText(this, getString(R.string.admin_reject_reason_required), Toast.LENGTH_LONG).show()
                } else {
                    reject(reason)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun reject(reason: String) {
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first() ?: return@launch handleAuthFailure()
            binding.progress.visibility = View.VISIBLE
            val result = adminRepository.rejectReport(reportId, reason, token)
            binding.progress.visibility = View.GONE
            result.fold(
                onSuccess = {
                    Toast.makeText(this@AdminReportDetailsActivity, getString(R.string.admin_reject_success), Toast.LENGTH_SHORT).show()
                    load()
                },
                onFailure = { handleError(it) }
            )
        }
    }

    private fun handleError(error: Throwable) {
        val kind = adminErrorKind(error)
        when (kind) {
            AdminErrorKind.UNAUTHORIZED -> handleAuthFailure()
            AdminErrorKind.FORBIDDEN -> {
                Toast.makeText(this, getString(R.string.admin_not_admin), Toast.LENGTH_LONG).show()
                handleForbidden()
            }
            else -> Toast.makeText(this, adminErrorMessage(this, kind, (error as? ApiException)?.message), Toast.LENGTH_LONG).show()
        }
    }

    private fun handleForbidden() {
        if (authRedirected) return
        authRedirected = true
        navigateAfterAuthentication(this, null)
    }

    private fun handleAuthFailure() {
        if (authRedirected) return
        authRedirected = true
        lifecycleScope.launch {
            sessionRepository.logout()
            navigateToUnauthenticated(this@AdminReportDetailsActivity)
        }
    }

    override fun onDestroy() {
        adminRepository.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_REPORT_ID = "extra_report_id"
    }
}
