package com.campuslostfound.app.ui.details

import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import coil.load
import com.campuslostfound.app.BuildConfig
import com.campuslostfound.app.R
import com.campuslostfound.app.data.remote.ItemApi
import com.campuslostfound.app.databinding.ActivityItemDetailsBinding
import com.campuslostfound.app.repository.ItemRepository
import com.campuslostfound.app.repository.SessionRepository
import com.campuslostfound.app.ui.common.ArabicDateFormatter
import com.campuslostfound.app.ui.common.categoryLabel
import com.campuslostfound.app.ui.common.cleanLocation
import com.campuslostfound.app.ui.common.resolveImageUrl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ItemDetailsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityItemDetailsBinding
    private val sessionRepository by lazy { SessionRepository(applicationContext) }
    private val itemRepository by lazy { ItemRepository(ItemApi(BuildConfig.API_BASE_URL)) }
    private var currentImageUrl: String? = null
    private var currentShareText: String = ""
    private var currentItemId: String = ""
    private var currentItemTitle: String = ""
    private var currentItemLocation: String = ""
    private var currentAtOffice: Boolean = true
    private var currentFinderName: String = ""
    private var currentFinderPhone: String = ""
    private var currentImageUrlForClaim: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityItemDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupWindowInsets()
        setupActionBarLayout()
        setupStepNumbers()
        binding.btnBack.setOnClickListener { finish() }
        binding.btnBackToHome.setOnClickListener { navigateHome() }
        binding.btnAccount.setOnClickListener { navigateHome(openAccount = true) }
        binding.btnRetry.setOnClickListener { load() }
        binding.btnZoomImage.setOnClickListener { openImageViewer() }
        binding.btnShare.setOnClickListener { shareItem() }
        binding.btnClaim.setOnClickListener { openClaimInfo() }
        load()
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
        binding.actionButtonsContainer.orientation = if (horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        val claimParams = binding.btnClaim.layoutParams as LinearLayout.LayoutParams
        val shareParams = binding.btnShare.layoutParams as LinearLayout.LayoutParams
        if (horizontal) {
            claimParams.width = 0
            claimParams.weight = 1f
            claimParams.topMargin = 0
            claimParams.marginStart = 0
            claimParams.marginEnd = dp(8)
            shareParams.width = 0
            shareParams.weight = 1f
            shareParams.topMargin = 0
            shareParams.marginStart = 0
            shareParams.marginEnd = 0
        } else {
            claimParams.width = ViewGroup.LayoutParams.MATCH_PARENT
            claimParams.weight = 0f
            claimParams.topMargin = 0
            claimParams.marginStart = 0
            claimParams.marginEnd = 0
            shareParams.width = ViewGroup.LayoutParams.MATCH_PARENT
            shareParams.weight = 0f
            shareParams.topMargin = dp(8)
            shareParams.marginStart = 0
            shareParams.marginEnd = 0
        }
        binding.btnClaim.layoutParams = claimParams
        binding.btnShare.layoutParams = shareParams
    }

    private fun setupStepNumbers() {
        binding.tvStepNumber1.text = ArabicDateFormatter.toArabicIndic("1")
        binding.tvStepNumber2.text = ArabicDateFormatter.toArabicIndic("2")
        binding.tvStepNumber3.text = ArabicDateFormatter.toArabicIndic("3")
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun load() {
        val id = intent.getStringExtra(EXTRA_ITEM_ID).orEmpty()
        if (id.isBlank()) {
            showError(getString(R.string.details_not_found))
            return
        }
        binding.progress.visibility = View.VISIBLE
        binding.errorGroup.visibility = View.GONE
        binding.scrollContent.visibility = View.INVISIBLE
        binding.bottomActionBar.visibility = View.GONE
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first()
            val result = itemRepository.detail(id, token)
            binding.progress.visibility = View.GONE
            result.fold(
                onSuccess = { item ->
                    binding.scrollContent.visibility = View.VISIBLE
                    binding.bottomActionBar.visibility = View.VISIBLE
                    val atOffice = (item.custodyStatus ?: item.status)?.trim()?.uppercase() == "AT_SECURITY"
                    val unavailable = (item.status ?: "").trim().uppercase() in setOf("DELIVERED", "UNAVAILABLE", "CLOSED")
                    currentItemId = item.id
                    currentItemTitle = item.title
                    currentItemLocation = cleanLocation(item.location).ifBlank { getString(R.string.item_location_unknown) }
                    currentAtOffice = atOffice
                    currentFinderName = item.finderName?.trim().orEmpty()
                    currentFinderPhone = item.phone?.trim().orEmpty()
                    currentImageUrlForClaim = item.imageUrl.orEmpty()
                    currentImageUrl = item.imageUrl
                    binding.ivImage.load(resolveImageUrl(item.imageUrl)) {
                        placeholder(R.drawable.bg_image_placeholder)
                        error(R.drawable.bg_image_placeholder)
                        crossfade(true)
                    }
                    binding.tvStatusPill.text = getString(if (atOffice) R.string.details_status_office else R.string.details_status_finder)
                    binding.badgeOfficial.visibility = if (atOffice) View.VISIBLE else View.GONE
                    binding.tvCategoryPill.text = categoryLabel(this@ItemDetailsActivity, item.category)
                    binding.tvTitle.text = item.title
                    val description = item.description?.trim().orEmpty()
                    binding.tvDescription.text = description
                    binding.tvDescription.visibility = if (description.isBlank()) View.GONE else View.VISIBLE

                    binding.tvGuaranteeTitle.text = getString(if (atOffice) R.string.details_guarantee_title_office else R.string.details_guarantee_title_finder)
                    binding.tvGuaranteeBody.text = getString(if (atOffice) R.string.details_guarantee_body_office else R.string.details_guarantee_body_finder)

                    val foundDate = ArabicDateFormatter.formatFull(item.foundAt ?: item.date)
                    binding.tvFoundDate.text = foundDate
                    binding.rowFoundDate.visibility = if (foundDate.isBlank()) View.GONE else View.VISIBLE

                    val publishedSource = item.publishedAt ?: item.createdAt
                    val publishedFull = ArabicDateFormatter.formatFull(publishedSource)
                    if (publishedFull.isBlank()) {
                        binding.rowPublishedDate.visibility = View.GONE
                        binding.datesDivider.visibility = View.GONE
                    } else {
                        val relative = ArabicDateFormatter.formatRelative(publishedSource)
                        binding.tvPublishedDate.text = getString(R.string.details_published_at_prefix, publishedFull, relative)
                        binding.rowPublishedDate.visibility = View.VISIBLE
                        binding.datesDivider.visibility = if (foundDate.isBlank()) View.GONE else View.VISIBLE
                    }
                    binding.cardDates.visibility = if (foundDate.isBlank() && publishedFull.isBlank()) View.GONE else View.VISIBLE

                    val location = cleanLocation(item.location).ifBlank { getString(R.string.item_location_unknown) }
                    binding.tvLocation.text = location
                    binding.tvHandover.text = if (atOffice) getString(R.string.details_handover_value_office) else getString(R.string.details_handover_value_finder)
                    binding.tvFinder.text = item.finderName?.takeIf { it.isNotBlank() } ?: "-"
                    val phone = item.phone?.takeIf { it.isNotBlank() }
                    val showPhone = !phone.isNullOrBlank() && (!atOffice || item.showPhone)
                    binding.tvContact.text = if (showPhone) ArabicDateFormatter.toArabicIndic(phone) else getString(R.string.details_contact_office)

                    if (description.isBlank()) {
                        binding.notesBox.visibility = View.GONE
                    } else {
                        binding.notesBox.visibility = View.VISIBLE
                        binding.tvNotes.text = description
                    }

                    binding.cardSteps.visibility = if (atOffice) View.VISIBLE else View.GONE
                    binding.btnClaim.visibility = if (item.isMine) View.GONE else View.VISIBLE
                    binding.btnClaim.isEnabled = !unavailable
                    binding.btnClaim.alpha = if (unavailable) 0.5f else 1f
                    binding.btnClaim.text = getString(if (unavailable) R.string.claim_item_unavailable else R.string.details_claim_button)

                    currentShareText = buildString {
                        append(item.title)
                        append('\n')
                        append(getString(R.string.details_location_label))
                        append(": ")
                        append(location)
                        val dateForShare = ArabicDateFormatter.formatFull(item.foundAt ?: item.date)
                        if (dateForShare.isNotBlank()) {
                            append('\n')
                            append(dateForShare)
                        }
                        append('\n')
                        append(getString(R.string.details_share_footer))
                    }
                },
                onFailure = { showError(getString(R.string.home_load_error)) }
            )
        }
    }

    private fun openImageViewer() {
        val url = resolveImageUrl(currentImageUrl) ?: return
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val imageView = ImageView(this)
        imageView.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        imageView.setBackgroundColor(0xFF000000.toInt())
        imageView.scaleType = ImageView.ScaleType.FIT_CENTER
        imageView.contentDescription = null
        imageView.load(url) {
            placeholder(R.drawable.bg_image_placeholder)
            error(R.drawable.bg_image_placeholder)
        }
        imageView.setOnClickListener { dialog.dismiss() }
        dialog.setContentView(imageView)
        dialog.show()
    }

    private fun shareItem() {
        if (currentShareText.isBlank()) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, currentShareText)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.details_share_button)))
    }

    private fun openClaimInfo() {
        if (currentItemId.isBlank()) return
        val intent = Intent(this, com.campuslostfound.app.ui.claim.ClaimInfoActivity::class.java)
        intent.putExtra(EXTRA_ITEM_ID, currentItemId)
        intent.putExtra(EXTRA_ITEM_TITLE, currentItemTitle)
        intent.putExtra(EXTRA_ITEM_LOCATION, currentItemLocation)
        intent.putExtra(EXTRA_ITEM_AT_OFFICE, currentAtOffice)
        intent.putExtra(EXTRA_FINDER_NAME, currentFinderName)
        intent.putExtra(EXTRA_FINDER_PHONE, currentFinderPhone)
        intent.putExtra(EXTRA_IMAGE_URL, currentImageUrlForClaim)
        startActivity(intent)
    }

    private fun navigateHome(openAccount: Boolean = false) {
        val intent = Intent(this, com.campuslostfound.app.ui.home.HomeActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (openAccount) {
            intent.putExtra(EXTRA_OPEN_ACCOUNT, true)
        }
        startActivity(intent)
        finish()
    }

    private fun showError(message: String) {
        binding.progress.visibility = View.GONE
        binding.scrollContent.visibility = View.GONE
        binding.bottomActionBar.visibility = View.GONE
        binding.errorGroup.visibility = View.VISIBLE
        binding.tvError.text = message
    }

    override fun onDestroy() {
        itemRepository.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_OPEN_ACCOUNT = "extra_open_account"
        const val EXTRA_ITEM_TITLE = "extra_item_title"
        const val EXTRA_ITEM_LOCATION = "extra_item_location"
        const val EXTRA_ITEM_AT_OFFICE = "extra_item_at_office"
        const val EXTRA_FINDER_NAME = "extra_finder_name"
        const val EXTRA_FINDER_PHONE = "extra_finder_phone"
        const val EXTRA_IMAGE_URL = "extra_image_url"
    }
}
