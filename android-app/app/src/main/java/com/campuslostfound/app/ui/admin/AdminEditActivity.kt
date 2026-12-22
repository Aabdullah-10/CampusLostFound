package com.campuslostfound.app.ui.admin

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.campuslostfound.app.BuildConfig
import com.campuslostfound.app.R
import com.campuslostfound.app.data.remote.AdminApi
import com.campuslostfound.app.data.remote.ApiException
import com.campuslostfound.app.data.remote.CreateItemRequestDto
import com.campuslostfound.app.databinding.ActivityAdminEditBinding
import com.campuslostfound.app.repository.AdminRepository
import com.campuslostfound.app.repository.SessionRepository
import com.campuslostfound.app.ui.common.navigateAfterAuthentication
import com.campuslostfound.app.ui.common.navigateToUnauthenticated
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AdminEditActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminEditBinding
    private val sessionRepository by lazy { SessionRepository(applicationContext) }
    private val adminRepository by lazy { AdminRepository(AdminApi(BuildConfig.API_BASE_URL)) }
    private var itemId: String = ""
    private var currentType: String = "FOUND"
    private var authRedirected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminEditBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnBack.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener { save() }
        itemId = intent.getStringExtra(EXTRA_ITEM_ID).orEmpty()
        if (itemId.isBlank()) {
            Toast.makeText(this, getString(R.string.error_generic), Toast.LENGTH_LONG).show()
            finish()
            return
        }
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first() ?: return@launch                 handleAuthFailure()
            binding.btnSave.isEnabled = false
            val result = adminRepository.items("all", "", 1, 100, token)
            result.fold(
                onSuccess = { list ->
                    val item = list.items.firstOrNull { it.id == itemId }
                    if (item == null) {
                        Toast.makeText(this@AdminEditActivity, getString(R.string.admin_items_empty_title), Toast.LENGTH_LONG).show()
                        finish()
                        return@fold
                    }
                    currentType = item.type.ifBlank { "FOUND" }
                    binding.etTitle.setText(item.title)
                    binding.etDescription.setText(item.description.orEmpty())
                    binding.etCategory.setText(item.category.orEmpty())
                    binding.etLocation.setText(item.location.orEmpty())
                    binding.etFinderName.setText(item.finderName.orEmpty())
                    binding.etPhone.setText(item.phone.orEmpty())
                    binding.btnSave.isEnabled = true
                },
                onFailure = { handleError(it) }
            )
        }
    }

    private fun save() {
        val title = binding.etTitle.text?.toString()?.trim().orEmpty()
        if (title.isBlank()) {
            Toast.makeText(this, getString(R.string.found_report_title_required), Toast.LENGTH_LONG).show()
            return
        }
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first() ?: return@launch                 handleAuthFailure()
            binding.btnSave.isEnabled = false
            val request = CreateItemRequestDto(
                type = currentType,
                title = title,
                category = binding.etCategory.text?.toString()?.trim().takeIf { !it.isNullOrBlank() },
                description = binding.etDescription.text?.toString()?.trim().takeIf { !it.isNullOrBlank() },
                location = binding.etLocation.text?.toString()?.trim().takeIf { !it.isNullOrBlank() },
                finderName = binding.etFinderName.text?.toString()?.trim().takeIf { !it.isNullOrBlank() },
                phone = binding.etPhone.text?.toString()?.trim().takeIf { !it.isNullOrBlank() }
            )
            val result = adminRepository.updateItem(itemId, request, token)
            binding.btnSave.isEnabled = true
            result.fold(
                onSuccess = {
                    Toast.makeText(this@AdminEditActivity, getString(R.string.admin_edit_success), Toast.LENGTH_SHORT).show()
                    finish()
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
            navigateToUnauthenticated(this@AdminEditActivity)
        }
    }

    override fun onDestroy() {
        adminRepository.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ITEM_ID = "extra_item_id"
    }
}
