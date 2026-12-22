package com.campuslostfound.app.ui.admin

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.campuslostfound.app.BuildConfig
import com.campuslostfound.app.R
import com.campuslostfound.app.data.remote.AdminApi
import com.campuslostfound.app.data.remote.AdminStatsDto
import com.campuslostfound.app.data.remote.ApiException
import com.campuslostfound.app.data.remote.AuthApi
import com.campuslostfound.app.databinding.ActivityAdminBinding
import com.campuslostfound.app.repository.AdminRepository
import com.campuslostfound.app.repository.AuthRepository
import com.campuslostfound.app.repository.SessionRepository
import com.campuslostfound.app.ui.common.navigateAfterAuthentication
import com.campuslostfound.app.ui.common.navigateToUnauthenticated
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminBinding
    private val sessionRepository by lazy { SessionRepository(applicationContext) }
    private val adminRepository by lazy { AdminRepository(AdminApi(BuildConfig.API_BASE_URL)) }
    private val authRepository by lazy { AuthRepository(AuthApi(BuildConfig.API_BASE_URL)) }
    private val reportsAdapter by lazy { AdminReportsAdapter { openReport(it.reportId) } }
    private val itemsAdapter by lazy {
        AdminItemsAdapter(
            onEdit = { openEditItem(it.id) },
            onDelete = { confirmDeleteItem(it.id, it.title) }
        )
    }

    private var currentTab: Int = R.id.nav_admin_dashboard
    private var reportsStatus: String = "all"
    private var itemsStatus: String = "all"
    private var reportsPage: Int = 1
    private var itemsPage: Int = 1
    private var authRedirected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.adminToolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_admin_logout) {
                confirmLogout()
                true
            } else {
                false
            }
        }

        binding.reportsRecycler.layoutManager = LinearLayoutManager(this)
        binding.reportsRecycler.adapter = reportsAdapter
        binding.itemsRecycler.layoutManager = LinearLayoutManager(this)
        binding.itemsRecycler.adapter = itemsAdapter

        setupFilters()
        setupActions()
        setupBottomNav()
        showTab(currentTab)
        loadDashboard()
    }

    private fun setupBottomNav() {
        binding.adminBottomNavigation.selectedItemId = R.id.nav_admin_dashboard
        binding.adminBottomNavigation.setOnItemSelectedListener { item ->
            showTab(item.itemId)
            true
        }
    }

    private fun setupFilters() {
        binding.spReportStatus.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selected = statusValueForPosition(position)
                if (selected != reportsStatus) {
                    reportsStatus = selected
                    reportsPage = 1
                    if (currentTab == R.id.nav_admin_reports) loadReports()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        binding.spItemStatus.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selected = statusValueForPosition(position)
                if (selected != itemsStatus) {
                    itemsStatus = selected
                    itemsPage = 1
                    if (currentTab == R.id.nav_admin_items) loadItems()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun setupActions() {
        binding.btnRefreshDashboard.setOnClickListener { loadDashboard() }
        binding.btnDashboardRetry.setOnClickListener { loadDashboard() }
        binding.btnRefreshReports.setOnClickListener { loadReports() }
        binding.btnReportsRetry.setOnClickListener { loadReports() }
        binding.btnRefreshItems.setOnClickListener { loadItems() }
        binding.btnItemsRetry.setOnClickListener { loadItems() }
        binding.btnReportSearch.setOnClickListener { reportsPage = 1; loadReports() }
        binding.btnItemSearch.setOnClickListener { itemsPage = 1; loadItems() }
        binding.btnReportsPrev.setOnClickListener {
            if (reportsPage > 1) {
                reportsPage -= 1
                loadReports()
            }
        }
        binding.btnReportsNext.setOnClickListener {
            reportsPage += 1
            loadReports()
        }
        binding.btnItemsPrev.setOnClickListener {
            if (itemsPage > 1) {
                itemsPage -= 1
                loadItems()
            }
        }
        binding.btnItemsNext.setOnClickListener {
            itemsPage += 1
            loadItems()
        }
    }

    private fun showTab(tabId: Int) {
        currentTab = tabId
        binding.dashboardScroll.visibility = if (tabId == R.id.nav_admin_dashboard) View.VISIBLE else View.GONE
        binding.reportsScroll.visibility = if (tabId == R.id.nav_admin_reports) View.VISIBLE else View.GONE
        binding.itemsScroll.visibility = if (tabId == R.id.nav_admin_items) View.VISIBLE else View.GONE
        when (tabId) {
            R.id.nav_admin_dashboard -> loadDashboard()
            R.id.nav_admin_reports -> loadReports()
            R.id.nav_admin_items -> loadItems()
        }
    }

    private fun loadDashboard() {
        if (currentTab != R.id.nav_admin_dashboard) return
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first()
            if (token.isNullOrBlank()) {
                handleAuthFailure()
                return@launch
            }
            binding.dashboardProgress.visibility = View.VISIBLE
            binding.dashboardErrorCard.visibility = View.GONE
            binding.dashboardEmptyCard.visibility = View.GONE
            val result = adminRepository.stats(token)
            binding.dashboardProgress.visibility = View.GONE
            result.fold(
                onSuccess = { stats -> renderStats(stats) },
                onFailure = { error -> showDashboardError(error) }
            )
        }
    }

    private fun renderStats(stats: AdminStatsDto) {
        binding.tvStatUsers.text = getString(R.string.admin_stat_users, stats.totalUsers)
        binding.tvStatReports.text = getString(R.string.admin_stat_reports, stats.totalReports)
        binding.tvStatPendingReports.text = getString(R.string.admin_stat_pending_reports, stats.pendingReports)
        binding.tvStatApprovedReports.text = getString(R.string.admin_stat_approved_reports, stats.approvedReports)
        binding.tvStatRejectedReports.text = getString(R.string.admin_stat_rejected_reports, stats.rejectedReports)
        binding.tvStatPendingItems.text = getString(R.string.admin_stat_pending_items, stats.pendingItems)
        binding.tvStatApprovedItems.text = getString(R.string.admin_stat_approved_items, stats.approvedItems)
        binding.tvStatRejectedItems.text = getString(R.string.admin_stat_rejected_items, stats.rejectedItems)
        binding.tvStatDeliveredItems.text = getString(R.string.admin_stat_delivered_items, stats.deliveredItems)
        binding.tvStatTotalItems.text = getString(R.string.admin_stat_total_items, stats.totalItems)
        binding.dashboardEmptyCard.visibility = View.GONE
    }

    private fun loadReports() {
        if (currentTab != R.id.nav_admin_reports) return
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first()
            if (token.isNullOrBlank()) {
                handleAuthFailure()
                return@launch
            }
            binding.reportsProgress.visibility = View.VISIBLE
            binding.reportsErrorCard.visibility = View.GONE
            binding.reportsEmptyCard.visibility = View.GONE
            val query = binding.etReportSearch.text?.toString()?.trim().orEmpty()
            val result = adminRepository.reports(reportsStatus, query, reportsPage, 20, token)
            binding.reportsProgress.visibility = View.GONE
            result.fold(
                onSuccess = { data ->
                    reportsAdapter.submitList(data.reports)
                    binding.reportsEmptyCard.visibility = if (data.reports.isEmpty()) View.VISIBLE else View.GONE
                    binding.tvReportsPage.text = reportsPage.toString()
                    binding.btnReportsPrev.isEnabled = reportsPage > 1
                    binding.btnReportsNext.isEnabled = data.reports.size >= data.limit
                },
                onFailure = { error -> showReportsError(error) }
            )
        }
    }

    private fun loadItems() {
        if (currentTab != R.id.nav_admin_items) return
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first()
            if (token.isNullOrBlank()) {
                handleAuthFailure()
                return@launch
            }
            binding.itemsProgress.visibility = View.VISIBLE
            binding.itemsErrorCard.visibility = View.GONE
            binding.itemsEmptyCard.visibility = View.GONE
            val query = binding.etItemSearch.text?.toString()?.trim().orEmpty()
            val result = adminRepository.items(itemsStatus, query, itemsPage, 20, token)
            binding.itemsProgress.visibility = View.GONE
            result.fold(
                onSuccess = { data ->
                    itemsAdapter.submitList(data.items)
                    binding.itemsEmptyCard.visibility = if (data.items.isEmpty()) View.VISIBLE else View.GONE
                    binding.tvItemsPage.text = itemsPage.toString()
                    binding.btnItemsPrev.isEnabled = itemsPage > 1
                    binding.btnItemsNext.isEnabled = data.items.size >= data.limit
                },
                onFailure = { error -> showItemsError(error) }
            )
        }
    }

    private fun showDashboardError(error: Throwable) {
        val kind = adminErrorKind(error)
        if (handleAuthErrorKind(kind)) return
        binding.dashboardErrorCard.visibility = View.VISIBLE
        binding.tvDashboardError.text = adminErrorMessage(this, kind, (error as? ApiException)?.message)
    }

    private fun showReportsError(error: Throwable) {
        val kind = adminErrorKind(error)
        if (handleAuthErrorKind(kind)) return
        binding.reportsErrorCard.visibility = View.VISIBLE
        binding.tvReportsError.text = adminErrorMessage(this, kind, (error as? ApiException)?.message)
    }

    private fun showItemsError(error: Throwable) {
        val kind = adminErrorKind(error)
        if (handleAuthErrorKind(kind)) return
        binding.itemsErrorCard.visibility = View.VISIBLE
        binding.tvItemsError.text = adminErrorMessage(this, kind, (error as? ApiException)?.message)
    }

    private fun handleAuthErrorKind(kind: AdminErrorKind): Boolean {
        return when (kind) {
            AdminErrorKind.UNAUTHORIZED -> {
                handleAuthFailure()
                true
            }
            AdminErrorKind.FORBIDDEN -> {
                Toast.makeText(this, getString(R.string.admin_not_admin), Toast.LENGTH_LONG).show()
                handleForbidden()
                true
            }
            else -> false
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
            navigateToUnauthenticated(this@AdminActivity)
        }
    }

    private fun statusValueForPosition(position: Int): String {
        return when (position) {
            1 -> "pending"
            2 -> "approved"
            3 -> "rejected"
            4 -> "delivered"
            else -> "all"
        }
    }

    private fun openReport(reportId: String) {
        if (reportId.isBlank()) return
        val intent = Intent(this, AdminReportDetailsActivity::class.java)
        intent.putExtra(AdminReportDetailsActivity.EXTRA_REPORT_ID, reportId)
        startActivity(intent)
    }

    private fun openEditItem(itemId: String) {
        if (itemId.isBlank()) return
        val intent = Intent(this, AdminEditActivity::class.java)
        intent.putExtra(AdminEditActivity.EXTRA_ITEM_ID, itemId)
        startActivity(intent)
    }

    private fun confirmDeleteItem(itemId: String, title: String) {
        if (itemId.isBlank()) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.admin_item_delete)
            .setMessage(getString(R.string.admin_delete_confirm_message, title.ifBlank { getString(R.string.admin_details_not_available) }))
            .setPositiveButton(R.string.admin_item_delete) { _, _ -> deleteItem(itemId) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun deleteItem(itemId: String) {
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first()
            if (token.isNullOrBlank()) {
                handleAuthFailure()
                return@launch
            }
            val result = adminRepository.deleteItem(itemId, token)
            result.fold(
                onSuccess = {
                    Toast.makeText(this@AdminActivity, getString(R.string.admin_delete_success), Toast.LENGTH_SHORT).show()
                    loadItems()
                    loadDashboard()
                },
                onFailure = { error ->
                    val kind = adminErrorKind(error)
                    if (!handleAuthErrorKind(kind)) {
                        Toast.makeText(this@AdminActivity, adminErrorMessage(this@AdminActivity, kind, (error as? ApiException)?.message), Toast.LENGTH_LONG).show()
                    }
                }
            )
        }
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.account_logout_title)
            .setMessage(R.string.account_logout_message)
            .setPositiveButton(R.string.account_logout_confirm) { _, _ -> performLogout() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun performLogout() {
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first()
            if (!token.isNullOrBlank()) {
                runCatching { authRepository.logout(token) }
            }
            sessionRepository.logout()
            navigateToUnauthenticated(this@AdminActivity)
        }
    }

    override fun onDestroy() {
        adminRepository.close()
        authRepository.close()
        super.onDestroy()
    }
}
