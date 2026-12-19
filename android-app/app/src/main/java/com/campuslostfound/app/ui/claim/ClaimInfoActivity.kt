package com.campuslostfound.app.ui.claim

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updatePadding
import coil.load
import com.campuslostfound.app.R
import com.campuslostfound.app.databinding.ActivityClaimInfoBinding
import com.campuslostfound.app.ui.common.ArabicDateFormatter
import com.campuslostfound.app.ui.common.resolveImageUrl
import com.campuslostfound.app.ui.details.ItemDetailsActivity
import com.google.android.material.snackbar.Snackbar
import java.net.URLEncoder

class ClaimInfoActivity : AppCompatActivity() {
    private lateinit var binding: ActivityClaimInfoBinding
    private var itemTitle: String = ""
    private var finderPhoneRaw: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityClaimInfoBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupWindowInsets()
        setupActionBarLayout()
        setupStepNumbers()
        bindData()
        binding.btnBack.setOnClickListener { finish() }
        binding.btnBackToDetails.setOnClickListener { finish() }
        binding.btnCall.setOnClickListener { dialPhone() }
        binding.btnWhatsapp.setOnClickListener { openWhatsapp() }
        binding.btnCopyNumber.setOnClickListener { copyNumber() }
    }

    private fun setupWindowInsets() {
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        val topStart = binding.topBar.paddingStart
        val topTop = binding.topBar.paddingTop
        val topEnd = binding.topBar.paddingEnd
        val topBottom = binding.topBar.paddingBottom
        val innerStart = binding.bottomBarInner.paddingStart
        val innerTop = binding.bottomBarInner.paddingTop
        val innerEnd = binding.bottomBarInner.paddingEnd
        val innerBottom = binding.bottomBarInner.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            binding.topBar.updatePadding(
                left = topStart + bars.left,
                top = topTop + bars.top,
                right = topEnd + bars.right,
                bottom = topBottom
            )
            binding.bottomBarInner.updatePadding(
                left = innerStart + bars.left,
                top = innerTop,
                right = innerEnd + bars.right,
                bottom = innerBottom + bars.bottom
            )
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun setupActionBarLayout() {
        val horizontal = resources.getBoolean(R.bool.details_bar_horizontal)
        binding.contactButtonsContainer.orientation = if (horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        val callParams = binding.btnCall.layoutParams as LinearLayout.LayoutParams
        val waParams = binding.btnWhatsapp.layoutParams as LinearLayout.LayoutParams
        val copyParams = binding.btnCopyNumber.layoutParams as LinearLayout.LayoutParams
        if (horizontal) {
            callParams.width = 0
            callParams.weight = 1f
            callParams.topMargin = 0
            callParams.marginEnd = dp(8)
            waParams.width = 0
            waParams.weight = 1f
            waParams.topMargin = 0
            waParams.marginEnd = dp(8)
            copyParams.width = 0
            copyParams.weight = 1f
            copyParams.topMargin = 0
        } else {
            callParams.width = ViewGroup.LayoutParams.MATCH_PARENT
            callParams.weight = 0f
            callParams.topMargin = 0
            callParams.marginEnd = 0
            waParams.width = ViewGroup.LayoutParams.MATCH_PARENT
            waParams.weight = 0f
            waParams.topMargin = dp(8)
            waParams.marginEnd = 0
            copyParams.width = ViewGroup.LayoutParams.MATCH_PARENT
            copyParams.weight = 0f
            copyParams.topMargin = dp(8)
        }
        binding.btnCall.layoutParams = callParams
        binding.btnWhatsapp.layoutParams = waParams
        binding.btnCopyNumber.layoutParams = copyParams
    }

    private fun setupStepNumbers() {
        binding.tvStepNumber1.text = ArabicDateFormatter.toArabicIndic("1")
        binding.tvStepNumber2.text = ArabicDateFormatter.toArabicIndic("2")
        binding.tvStepNumber3.text = ArabicDateFormatter.toArabicIndic("3")
        binding.tvStepNumber4.text = ArabicDateFormatter.toArabicIndic("4")
    }

    private fun bindData() {
        itemTitle = intent.getStringExtra(ItemDetailsActivity.EXTRA_ITEM_TITLE).orEmpty()
        val location = intent.getStringExtra(ItemDetailsActivity.EXTRA_ITEM_LOCATION).orEmpty()
        val atOffice = intent.getBooleanExtra(ItemDetailsActivity.EXTRA_ITEM_AT_OFFICE, true)
        val finderName = intent.getStringExtra(ItemDetailsActivity.EXTRA_FINDER_NAME).orEmpty()
        finderPhoneRaw = intent.getStringExtra(ItemDetailsActivity.EXTRA_FINDER_PHONE).orEmpty().trim()

        binding.tvItemTitle.text = itemTitle.ifBlank { getString(R.string.account_not_available) }
        binding.tvItemLocation.text = location.ifBlank { getString(R.string.item_location_unknown) }
        binding.tvItemLocation.visibility = if (binding.tvItemLocation.text.isNullOrBlank()) View.GONE else View.VISIBLE
        binding.tvStatusPill.text = getString(if (atOffice) R.string.claim_status_office else R.string.claim_status_finder)
        val imageUrl = intent.getStringExtra(ItemDetailsActivity.EXTRA_IMAGE_URL)
        binding.ivItemThumb.load(resolveImageUrl(imageUrl)) {
            placeholder(R.drawable.bg_image_placeholder)
            error(R.drawable.bg_image_placeholder)
            crossfade(true)
        }

        binding.tvStep1.text = getString(if (atOffice) R.string.claim_office_step_1 else R.string.claim_finder_step_1)
        binding.tvStep2.text = getString(if (atOffice) R.string.claim_office_step_2 else R.string.claim_finder_step_2)
        binding.tvStep3.text = getString(if (atOffice) R.string.claim_office_step_3 else R.string.claim_finder_step_3)
        binding.tvStep4.text = getString(if (atOffice) R.string.claim_office_step_4 else R.string.claim_finder_step_4)

        binding.tvWarning.text = if (atOffice) {
            getString(R.string.claim_office_warning, getString(R.string.claim_deadline_text))
        } else {
            getString(R.string.claim_finder_warning)
        }

        if (atOffice) {
            binding.cardContact.visibility = View.GONE
        } else {
            binding.cardContact.visibility = View.VISIBLE
            binding.tvContactName.text = finderName.ifBlank { getString(R.string.account_not_available) }
            if (finderPhoneRaw.isBlank()) {
                binding.tvContactPhone.visibility = View.GONE
                binding.contactButtonsContainer.visibility = View.GONE
                binding.tvNoPhoneFallback.visibility = View.VISIBLE
            } else {
                binding.tvContactPhone.visibility = View.VISIBLE
                binding.tvContactPhone.text = ArabicDateFormatter.toArabicIndic(finderPhoneRaw)
                binding.contactButtonsContainer.visibility = View.VISIBLE
                binding.tvNoPhoneFallback.visibility = View.GONE
            }
        }
    }

    private fun dialPhone() {
        val phone = finderPhoneRaw
        if (phone.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        startActivity(intent)
    }

    private fun openWhatsapp() {
        val phone = finderPhoneRaw
        if (phone.isBlank()) return
        val digits = phone.filter { it.isDigit() }
        val local = when {
            digits.startsWith("0") -> digits.drop(1)
            digits.startsWith("20") -> digits.drop(2)
            else -> digits
        }
        val waNumber = "20$local"
        val message = getString(R.string.claim_whatsapp_message, itemTitle.ifBlank { getString(R.string.details_title) })
        val url = "https://wa.me/$waNumber?text=" + URLEncoder.encode(message, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            startActivity(intent)
        } catch (_: Exception) {
            Snackbar.make(binding.root, getString(R.string.claim_whatsapp_not_installed), Snackbar.LENGTH_LONG).show()
        }
    }

    private fun copyNumber() {
        val phone = finderPhoneRaw
        if (phone.isBlank()) return
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("phone", phone))
        Snackbar.make(binding.root, getString(R.string.claim_number_copied), Snackbar.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
