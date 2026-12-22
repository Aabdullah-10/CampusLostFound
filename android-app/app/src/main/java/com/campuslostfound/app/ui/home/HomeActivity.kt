package com.campuslostfound.app.ui.home

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.DialogFragment
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.lifecycle.lifecycleScope
import coil.load
import com.campuslostfound.app.BuildConfig
import com.campuslostfound.app.R
import com.campuslostfound.app.data.local.SessionUser
import com.campuslostfound.app.data.remote.ApiException
import com.campuslostfound.app.data.remote.AuthApi
import com.campuslostfound.app.data.remote.CreateItemRequestDto
import com.campuslostfound.app.data.remote.ItemApi
import com.campuslostfound.app.data.remote.ItemDto
import com.campuslostfound.app.databinding.ActivityHomeBinding
import com.campuslostfound.app.databinding.ItemFeedCardBinding
import com.campuslostfound.app.repository.AuthRepository
import com.campuslostfound.app.repository.ItemRepository
import com.campuslostfound.app.repository.SessionRepository
import com.campuslostfound.app.ui.common.ArabicDateFormatter
import com.campuslostfound.app.ui.common.navigateToUnauthenticated
import com.campuslostfound.app.ui.common.custodyStatusLabelRes
import com.campuslostfound.app.ui.common.resolveImageUrl
import com.campuslostfound.app.ui.details.ItemDetailsActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class HomeActivity : AppCompatActivity() {
    companion object {
        private const val LOGOUT_DIALOG_TAG = "LogoutConfirmationDialogFragment"
    }
    private lateinit var binding: ActivityHomeBinding
    private val sessionRepository by lazy { SessionRepository(applicationContext) }
    private val itemRepository by lazy { ItemRepository(ItemApi(BuildConfig.API_BASE_URL)) }
    private val authRepository by lazy { AuthRepository(AuthApi(BuildConfig.API_BASE_URL)) }
    private var ownerFeed = false
    private var authRedirected = false
    private var selectedCategory: String? = null
    private var currentAccountKey: String = "guest"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyWindowInsets()
        setupFeedLayout()
        setupBottomNavigation()
        setupSearch()
        setupReportForm()
        if (intent.getBooleanExtra("extra_open_account", false)) {
            binding.bottomNavigation.selectedItemId = R.id.nav_account
            showAccount()
        } else {
            loadFeed()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("extra_open_account", false)) {
            binding.bottomNavigation.selectedItemId = R.id.nav_account
            showAccount()
        }
    }

    private fun applyWindowInsets() {
        val accountInitialLeft = binding.accountContentRoot.paddingLeft
        val accountInitialTop = binding.accountContentRoot.paddingTop
        val accountInitialRight = binding.accountContentRoot.paddingRight
        val accountInitialBottom = binding.accountContentRoot.paddingBottom
        val initialLeft = binding.contentRoot.paddingLeft
        val initialTop = binding.contentRoot.paddingTop
        val initialRight = binding.contentRoot.paddingRight
        val initialBottom = binding.contentRoot.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.scrollRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            binding.contentRoot.updatePadding(
                left = initialLeft + bars.left,
                top = initialTop,
                right = initialRight + bars.right,
                bottom = initialBottom + ime.bottom
            )
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.bottomNavigation.updatePadding(bottom = bars.bottom)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.accountScrollView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            binding.accountContentRoot.updatePadding(
                left = accountInitialLeft + bars.left,
                top = accountInitialTop + bars.top,
                right = accountInitialRight + bars.right,
                bottom = accountInitialBottom + bars.bottom
            )
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.reportScrollView) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            binding.reportForm.reportFormScroll.updatePadding(bottom = ime.bottom)
            binding.reportForm.reportBottomBar.updatePadding(
                left = bars.left,
                right = bars.right
            )
            insets
        }
        ViewCompat.requestApplyInsets(binding.scrollRoot)
        ViewCompat.requestApplyInsets(binding.rootContainer)
        ViewCompat.requestApplyInsets(binding.accountScrollView)
        ViewCompat.requestApplyInsets(binding.reportScrollView)
    }

    private fun setupFeedLayout() {
        val columns = resources.getInteger(R.integer.grid_span_count)
        binding.itemFeedContainer.layoutManager = GridLayoutManager(this, columns)
        binding.itemFeedContainer.adapter = FeedAdapter(emptyList()) { item ->
            val intent = Intent(this, ItemDetailsActivity::class.java)
            intent.putExtra(ItemDetailsActivity.EXTRA_ITEM_ID, item.id)
            startActivity(intent)
        }
    }
    private fun setupBottomNavigation() {
        binding.bottomNavigation.selectedItemId = R.id.nav_home
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> showFeed(owner = false)
                R.id.nav_add_report -> showReportForm()
                R.id.nav_my_ads -> showFeed(owner = true)
                R.id.nav_account -> showAccount()
                else -> false
            }
            true
        }
        binding.avatarFrame.setOnClickListener { pickAccountPhoto() }
        binding.btnChangePhoto.setOnClickListener { pickAccountPhoto() }
        binding.btnRemovePhoto.setOnClickListener { removeAccountPhoto() }
        binding.btnLogout.setOnClickListener { showLogoutConfirmation() }
    }

    private fun setupSearch() {
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                loadFeed()
                true
            } else {
                false
            }
        }
    }

    private fun showFeed(owner: Boolean) {
        ownerFeed = owner
        binding.scrollRoot.visibility = View.VISIBLE
        binding.reportScrollView.visibility = View.GONE
        binding.accountScrollView.visibility = View.GONE
        binding.tvLatestTitle.setText(if (owner) R.string.my_ads_title else R.string.home_latest_title)
        loadFeed()
    }

    private fun showReportForm() {
        binding.scrollRoot.visibility = View.GONE
        binding.reportScrollView.visibility = View.VISIBLE
        binding.accountScrollView.visibility = View.GONE
    }

    private fun showAccount() {
        binding.scrollRoot.visibility = View.GONE
        binding.reportScrollView.visibility = View.GONE
        binding.accountScrollView.visibility = View.VISIBLE
        ViewCompat.requestApplyInsets(binding.accountScrollView)
        setAccountLoading(true)
        lifecycleScope.launch {
            val user = sessionRepository.readUser()
            renderAccount(user)
        }
    }

    private fun setAccountLoading(loading: Boolean) {
        binding.namePlaceholder.visibility = if (loading) View.VISIBLE else View.GONE
        binding.emailPlaceholder.visibility = if (loading) View.VISIBLE else View.GONE
        binding.nameRowPlaceholder.visibility = if (loading) View.VISIBLE else View.GONE
        binding.emailRowPlaceholder.visibility = if (loading) View.VISIBLE else View.GONE
        binding.phoneRowPlaceholder.visibility = if (loading) View.VISIBLE else View.GONE
        binding.tvProfileName.visibility = if (loading) View.GONE else binding.tvProfileName.visibility
        binding.tvProfileEmail.visibility = if (loading) View.GONE else binding.tvProfileEmail.visibility
        binding.tvAccountName.visibility = if (loading) View.GONE else binding.tvAccountName.visibility
        binding.tvAccountEmail.visibility = if (loading) View.GONE else binding.tvAccountEmail.visibility
        binding.tvAccountPhone.visibility = if (loading) View.GONE else binding.tvAccountPhone.visibility
        binding.dividerEmail.visibility = if (loading) View.GONE else binding.dividerEmail.visibility
        binding.dividerPhone.visibility = if (loading) View.GONE else binding.dividerPhone.visibility
    }

    private fun renderAccount(user: SessionUser?) {
        setAccountLoading(false)
        val name = user?.fullName?.trim().orEmpty()
        val email = user?.email?.trim().orEmpty()
        val phone = normalizePhoneDigits(user?.phoneNumber?.trim().orEmpty())

        binding.tvProfileName.text = name.ifBlank { getString(R.string.account_not_available) }
        binding.tvProfileName.visibility = View.VISIBLE
        binding.tvAvatarInitials.text = initials(name)
        binding.tvAvatarInitials.visibility = View.VISIBLE

        if (email.isBlank()) {
            binding.tvProfileEmail.visibility = View.GONE
            binding.rowEmail.visibility = View.GONE
            binding.dividerEmail.visibility = View.GONE
        } else {
            binding.tvProfileEmail.text = email
            binding.tvProfileEmail.visibility = View.VISIBLE
            binding.tvAccountEmail.text = email
            binding.tvAccountEmail.visibility = View.VISIBLE
            binding.rowEmail.visibility = View.VISIBLE
            binding.dividerEmail.visibility = View.VISIBLE
        }

        if (phone.isBlank()) {
            binding.rowPhone.visibility = View.GONE
            binding.dividerPhone.visibility = View.GONE
        } else {
            binding.tvAccountPhone.text = ArabicDateFormatter.toArabicIndic(phone)
            binding.tvAccountPhone.visibility = View.VISIBLE
            binding.rowPhone.visibility = View.VISIBLE
            binding.dividerPhone.visibility = View.VISIBLE
        }

        if (name.isBlank()) {
            binding.rowFullName.visibility = View.GONE
        } else {
            binding.tvAccountName.text = name
            binding.tvAccountName.visibility = View.VISIBLE
            binding.rowFullName.visibility = View.VISIBLE
        }

        binding.tvFooterVersion.text = getString(
            R.string.account_version_prefix,
            ArabicDateFormatter.toArabicIndic(BuildConfig.VERSION_NAME)
        )
        val key = accountKey(user)
        currentAccountKey = key
        binding.tvAccountEmail.setOnLongClickListener { copyPlain(email); true }
        binding.tvAccountPhone.setOnLongClickListener { copyPlain(phone); true }
        loadAccountPhoto(key)
    }

    private fun accountKey(user: SessionUser?): String {
        return user?.email?.takeIf { it.isNotBlank() } ?: "guest"
    }

    private fun normalizePhoneDigits(value: String): String {
        val normalized = StringBuilder()
        for (ch in value.filterNot { it.isWhitespace() }) {
            val digit = when (ch) {
                in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
                in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
                else -> ch
            }
            normalized.append(digit)
        }
        return normalized.toString()
    }

    private fun initials(name: String): String {
        val words = name.split(Regex("""\s+""")).filter { it.isNotBlank() }
        if (words.isEmpty()) return "?"
        return words.take(2).joinToString("") { word ->
            val first = word.first()
            if (first in 'a'..'z') first.uppercaseChar().toString() else first.toString()
        }
    }

    private fun copyPlain(value: String) {
        if (value.isBlank()) return
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("account", value))
        Snackbar.make(binding.accountScrollView, getString(R.string.account_copied), Snackbar.LENGTH_SHORT).show()
    }

    private fun loadAccountPhoto(key: String) {
        val path = sessionRepository.getProfilePhotoPath(key)
        val file = if (path.isNullOrBlank()) null else File(path)
        if (file != null && file.exists()) {
            binding.ivAvatar.load(file) {
                placeholder(R.drawable.bg_avatar_ring)
                error(R.drawable.bg_avatar_ring)
                crossfade(true)
            }
            binding.tvAvatarInitials.visibility = View.GONE
            binding.btnRemovePhoto.visibility = View.VISIBLE
        } else {
            binding.ivAvatar.setImageDrawable(null)
            binding.tvAvatarInitials.visibility = View.VISIBLE
            binding.btnRemovePhoto.visibility = View.GONE
        }
    }

    private fun loadFeed() {
        (binding.itemFeedContainer.adapter as? FeedAdapter)?.submitList(emptyList())
        binding.emptyStateCard.visibility = View.GONE
        lifecycleScope.launch {
            val token = if (ownerFeed) sessionRepository.authToken.first() else null
            val query = binding.etSearch.text?.toString()?.takeIf { it.isNotBlank() }
            val result = itemRepository.feed(
                query = query,
                type = null,
                category = selectedCategory,
                owner = if (ownerFeed) "me" else null,
                token = token,
                publicationStatus = "PUBLISHED"
            )
            result.fold(
                onSuccess = { feed ->
                    val items = feed.items
                    if (items.isEmpty()) {
                        showEmptyState()
                    } else {
                        items.forEach { renderItem(it) }
                    }
                },
                onFailure = { showFeedError(it) }
            )
        }
    }

    private fun showEmptyState() {
        binding.tvEmptyTitle.setText(if (ownerFeed) R.string.my_ads_empty_title else R.string.home_empty_title)
        binding.tvEmptySubtitle.setText(if (ownerFeed) R.string.my_ads_empty_subtitle else R.string.item_no_items)
        binding.emptyStateCard.visibility = View.VISIBLE
    }

    private fun showFeedError(error: Throwable) {
        if (handleUnauthorized(error)) return
        binding.tvEmptyTitle.setText(R.string.item_feed_error)
        binding.tvEmptySubtitle.setText(R.string.error_server_unavailable)
        binding.emptyStateCard.visibility = View.VISIBLE
    }

    private fun handleUnauthorized(error: Throwable): Boolean {
        if ((error as? ApiException)?.code != 401 || authRedirected) return false
        authRedirected = true
        lifecycleScope.launch {
            sessionRepository.logout()
            navigateToUnauthenticated(this@HomeActivity)
        }
        return true
    }

    private fun renderItem(item: ItemDto) {
        val adapter = binding.itemFeedContainer.adapter as? FeedAdapter ?: return
        val current = adapter.items.toMutableList()
        current += item
        adapter.submitList(current)
    }

    private fun reviewStatusBadge(item: ItemDto): Triple<String, Int, Int>? {
        val delivered = !item.deliveredAt.isNullOrBlank() || item.status.equals("DELIVERED", ignoreCase = true)
        if (delivered) {
            return Triple(
                getString(R.string.item_review_status_delivered),
                R.drawable.bg_item_status_delivered,
                R.color.status_delivered_text
            )
        }
        return when (item.reviewStatus?.trim()?.uppercase()) {
            "PENDING" -> Triple(
                getString(R.string.item_review_status_pending),
                R.drawable.bg_item_status_pending,
                R.color.status_pending_text
            )
            "APPROVED" -> Triple(
                getString(R.string.item_review_status_approved),
                R.drawable.bg_item_status_approved,
                R.color.status_approved_text
            )
            "REJECTED" -> {
                val reason = item.rejectReason?.trim().orEmpty()
                val label = if (reason.isBlank()) {
                    getString(R.string.item_review_status_rejected)
                } else {
                    getString(R.string.item_review_status_rejected) + " - " + reason
                }
                Triple(label, R.drawable.bg_item_status_rejected, R.color.status_rejected_text)
            }
            else -> null
        }
    }

    private inner class FeedAdapter(
        var items: List<ItemDto>,
        private val onDetails: (ItemDto) -> Unit
    ) : RecyclerView.Adapter<FeedAdapter.FeedViewHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FeedViewHolder {
            val card = ItemFeedCardBinding.inflate(layoutInflater, parent, false)
            return FeedViewHolder(card)
        }

        override fun onBindViewHolder(holder: FeedViewHolder, position: Int) = holder.bind(items[position])

        override fun getItemCount(): Int = items.size

        fun submitList(newItems: List<ItemDto>) {
            items = newItems
            notifyDataSetChanged()
        }

        inner class FeedViewHolder(private val card: ItemFeedCardBinding) : RecyclerView.ViewHolder(card.root) {
            fun bind(item: ItemDto) {
                card.tvItemType.text = getString(custodyStatusLabelRes(item.custodyStatus ?: item.status))
                card.tvItemTitle.text = item.title.ifBlank { getString(R.string.account_not_available) }
                card.tvItemReference.visibility = View.GONE
                val badge = reviewStatusBadge(item)
                card.tvReviewStatus.visibility = if (badge == null) View.GONE else View.VISIBLE
                if (badge != null) {
                    card.tvReviewStatus.text = badge.first
                    card.tvReviewStatus.setBackgroundResource(badge.second)
                    card.tvReviewStatus.setTextColor(ContextCompat.getColor(this@HomeActivity, badge.third))
                }
                val dateText = com.campuslostfound.app.ui.common.ArabicDateFormatter.formatFull(item.foundAt ?: item.date)
                card.tvItemDate.text = dateText
                card.tvItemDate.visibility = if (dateText.isBlank()) View.GONE else View.VISIBLE
                val location = com.campuslostfound.app.ui.common.cleanLocation(item.location)
                card.tvItemMeta.text = location.ifBlank { getString(R.string.item_location_unknown) }
                card.tvItemDescription.text = item.description?.takeIf { it.isNotBlank() }
                card.tvItemDescription.visibility = if (card.tvItemDescription.text.isNullOrBlank()) View.GONE else View.VISIBLE
                card.ivItemImage.load(resolveImageUrl(item.imageUrl)) {
                    placeholder(R.drawable.bg_image_placeholder)
                    error(R.drawable.bg_image_placeholder)
                    crossfade(true)
                }
                card.btnDetails.setOnClickListener { onDetails(item) }
            }
        }
    }
    private var selectedImageUri: Uri? = null
    private var selectedFoundDate: LocalDate? = null
    private var selectedFoundTime: LocalTime? = null
    private var isSubmittingReport = false

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) handleSelectedImage(uri)
    }

    private fun setupReportForm() {
        val categories = listOf(
            getString(R.string.found_report_category_prompt),
            getString(R.string.category_electronics),
            getString(R.string.category_cards_ids),
            getString(R.string.category_wallets_money),
            getString(R.string.category_keys),
            getString(R.string.category_bags_clothes),
            getString(R.string.category_documents_books),
            getString(R.string.category_other)
        )
        binding.reportForm.spCategory.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, categories)
        val now = LocalDateTime.now()
        selectedFoundDate = now.toLocalDate()
        selectedFoundTime = now.toLocalTime().withSecond(0).withNano(0)
        binding.reportForm.etFoundDate.setText(selectedFoundDate?.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")))
        binding.reportForm.etFoundTime.setText(selectedFoundTime?.format(DateTimeFormatter.ofPattern("HH:mm")))

        binding.reportForm.btnPickImage.setOnClickListener { pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        binding.reportForm.imagePickerCard.setOnClickListener { pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        binding.reportForm.btnRemoveImage.setOnClickListener { clearSelectedImage() }
        binding.reportForm.etFoundDate.setOnClickListener { showDatePicker() }
        binding.reportForm.etFoundTime.setOnClickListener { showTimePicker() }
        binding.reportForm.rgCustody.setOnCheckedChangeListener { _, checkedId ->
            syncCustodyCards(checkedId)
        }
        binding.reportForm.cardCustodySecurity.setOnClickListener { binding.reportForm.rgCustody.check(R.id.rbAtSecurity) }
        binding.reportForm.cardCustodyFinder.setOnClickListener { binding.reportForm.rgCustody.check(R.id.rbWithFinder) }
        syncCustodyCards(binding.reportForm.rgCustody.checkedRadioButtonId)
        setupLocationChips()
        binding.reportForm.btnPublishReport.setOnClickListener { submitFoundReport(draft = false) }
        binding.reportForm.btnSaveDraft.setOnClickListener { submitFoundReport(draft = true) }

        lifecycleScope.launch {
            val user = sessionRepository.readUser()
            val name = user?.fullName?.trim().orEmpty()
            if (name.isNotBlank() && binding.reportForm.etFinderName.text.isNullOrBlank()) {
                binding.reportForm.etFinderName.setText(name)
            }
        val phone = normalizePhoneDigits(user?.phoneNumber?.trim().orEmpty())
            if (phone.isNotBlank() && binding.reportForm.etPhone.text.isNullOrBlank()) {
                binding.reportForm.etPhone.setText(phone)
            }
        }
    }

    private fun showDatePicker() {
        val current = selectedFoundDate ?: LocalDate.now()
        DatePickerDialog(this, { _, year, month, dayOfMonth ->
            selectedFoundDate = LocalDate.of(year, month + 1, dayOfMonth)
            binding.reportForm.etFoundDate.setText(selectedFoundDate?.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")))
        }, current.year, current.monthValue - 1, current.dayOfMonth).show()
    }

    private fun showTimePicker() {
        val current = selectedFoundTime ?: LocalTime.now()
        TimePickerDialog(this, { _, hourOfDay, minute ->
            selectedFoundTime = LocalTime.of(hourOfDay, minute)
            binding.reportForm.etFoundTime.setText(selectedFoundTime?.format(DateTimeFormatter.ofPattern("HH:mm")))
        }, current.hour, current.minute, true).show()
    }

    private fun handleSelectedImage(uri: Uri) {
        val type = contentResolver.getType(uri)?.lowercase()
        val name = uri.lastPathSegment?.lowercase().orEmpty()
        val allowed = type in setOf("image/jpeg", "image/jpg", "image/png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png")
        if (!allowed) {
            showReportFieldError(getString(R.string.found_report_image_invalid), image = true)
            return
        }
        val size = runCatching {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
        if (size > 10L * 1024L * 1024L) {
            showReportFieldError(getString(R.string.found_report_image_too_large), image = true)
            return
        }
        selectedImageUri = uri
        binding.reportForm.ivSelectedImage.setImageURI(uri)
        binding.reportForm.ivSelectedImage.visibility = View.VISIBLE
        binding.reportForm.imagePlaceholder.visibility = View.GONE
        binding.reportForm.btnRemoveImage.visibility = View.VISIBLE
        binding.reportForm.tvImageError.visibility = View.GONE
    }

    private fun clearSelectedImage() {
        selectedImageUri = null
        binding.reportForm.ivSelectedImage.setImageDrawable(null)
        binding.reportForm.ivSelectedImage.visibility = View.GONE
        binding.reportForm.imagePlaceholder.visibility = View.VISIBLE
        binding.reportForm.btnRemoveImage.visibility = View.GONE
    }

    private fun submitFoundReport(draft: Boolean) {
        if (isSubmittingReport) return
        clearReportErrors()

        val title = binding.reportForm.etReportTitle.text?.toString()?.trim().orEmpty()
        val description = binding.reportForm.etReportDescription.text?.toString()?.trim()?.takeIf { it.isNotBlank() }
        val category = selectedCategoryValue()
        val location = binding.reportForm.etReportLocation.text?.toString()?.trim().orEmpty()
        val locationTags = selectedLocationTags()
        val custody = when (binding.reportForm.rgCustody.checkedRadioButtonId) {
            R.id.rbAtSecurity -> "AT_SECURITY"
            R.id.rbWithFinder -> "WITH_FINDER"
            else -> ""
        }
        val handoverOffice = getString(R.string.handover_office_name)
        val finderName = binding.reportForm.etFinderName.text?.toString()?.trim().orEmpty()
        val phoneRaw = binding.reportForm.etPhone.text?.toString()?.trim().orEmpty()
        val phone = normalizeEgyptianPhone(phoneRaw)
        val showPhone = binding.reportForm.cbShowPhone.isChecked
        val date = selectedFoundDate
        val time = selectedFoundTime

        var hasError = false
        if (title.length < 2) { binding.reportForm.tvTitleError.text = getString(R.string.found_report_title_required); binding.reportForm.tvTitleError.visibility = View.VISIBLE; hasError = true }
        if (category.isBlank()) { binding.reportForm.tvCategoryError.text = getString(R.string.found_report_category_required); binding.reportForm.tvCategoryError.visibility = View.VISIBLE; hasError = true }
        val foundAt = if (date == null || time == null) {
            binding.reportForm.tvDateTimeError.text = getString(R.string.found_report_datetime_required); binding.reportForm.tvDateTimeError.visibility = View.VISIBLE; hasError = true; null
        } else {
            val dt = LocalDateTime.of(date, time)
            if (dt.isAfter(LocalDateTime.now().plusMinutes(1))) {
                binding.reportForm.tvDateTimeError.text = getString(R.string.found_report_datetime_future); binding.reportForm.tvDateTimeError.visibility = View.VISIBLE; hasError = true; null
            } else dt.atZone(ZoneId.systemDefault()).toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        }
        if (location.isBlank()) { binding.reportForm.tvLocationError.text = getString(R.string.found_report_location_required); binding.reportForm.tvLocationError.visibility = View.VISIBLE; hasError = true }
        if (custody.isBlank()) { binding.reportForm.tvHandoverError.text = getString(R.string.found_report_handover_required); binding.reportForm.tvHandoverError.visibility = View.VISIBLE; hasError = true }

        if (finderName.length < 2) { binding.reportForm.tvFinderNameError.text = getString(R.string.found_report_finder_name_required); binding.reportForm.tvFinderNameError.visibility = View.VISIBLE; hasError = true }
        if (custody == "WITH_FINDER") {
            if (phoneRaw.isBlank() || phone == null) { binding.reportForm.tvPhoneError.text = getString(R.string.found_report_phone_required); binding.reportForm.tvPhoneError.visibility = View.VISIBLE; hasError = true }
        } else {
            if (phoneRaw.isNotBlank() && phone == null) { binding.reportForm.tvPhoneError.text = getString(R.string.found_report_phone_invalid); binding.reportForm.tvPhoneError.visibility = View.VISIBLE; hasError = true }
        }
        if (!draft && selectedImageUri == null) { showReportFieldError(getString(R.string.found_report_image_required), image = true); hasError = true }
        if (hasError || foundAt == null) return

        setReportSubmitting(true, draft)
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first()
            if (token.isNullOrBlank()) {
                setReportSubmitting(false, draft)
                showReportFieldError(getString(R.string.found_report_login_required), form = true)
                return@launch
            }

            var imageUrl: String? = null
            val localImage = selectedImageUri
            if (localImage != null) {
                val bytes = runCatching { contentResolver.openInputStream(localImage)?.use { it.readBytes() } }.getOrNull()
                if (bytes == null || bytes.isEmpty()) {
                    setReportSubmitting(false, draft)
                    showReportFieldError(getString(R.string.found_report_image_read_error), image = true)
                    return@launch
                }
                if (bytes.size > 10 * 1024 * 1024) {
                    setReportSubmitting(false, draft)
                    showReportFieldError(getString(R.string.found_report_image_too_large), image = true)
                    return@launch
                }
                val mime = contentResolver.getType(localImage) ?: guessMimeType(localImage)
                val upload = itemRepository.uploadImage(bytes, fileNameForMime(mime), mime, token)
                val uploadedUrl = upload.getOrElse { error ->
                    setReportSubmitting(false, draft)
                    handleReportSubmitError(error)
                    return@launch
                }
                imageUrl = uploadedUrl
            }

            val request = CreateItemRequestDto(
                type = "found",
                title = title,
                category = category,
                description = description,
                foundAt = foundAt,
                location = location,
                locationTags = locationTags,
                custodyStatus = custody,
                handoverOffice = if (custody == "AT_SECURITY") handoverOffice else null,
                finderName = finderName,
                phone = phone,
                showPhone = if (custody == "WITH_FINDER") phone != null else (showPhone && phone != null),
                imageUrl = imageUrl,
                draft = draft
            )
            val result = itemRepository.createFound(request, token)
            setReportSubmitting(false, draft)
            result.fold(
                onSuccess = {
                    Toast.makeText(this@HomeActivity, if (draft) R.string.found_report_draft_success else R.string.found_report_publish_success, Toast.LENGTH_LONG).show()
                    clearReportForm()
                    binding.bottomNavigation.selectedItemId = R.id.nav_home
                    showFeed(owner = false)
                },
                onFailure = { handleReportSubmitError(it) }
            )
        }
    }

    private fun handleReportSubmitError(error: Throwable) {
        if (handleUnauthorized(error)) return
        val message = when (error) {
            is ApiException -> error.message ?: getString(R.string.found_report_submit_error)
            is UnknownHostException -> getString(R.string.error_no_internet)
            is SocketTimeoutException, is IOException -> getString(R.string.error_server_unavailable)
            else -> getString(R.string.found_report_submit_error)
        }
        showReportFieldError(message, form = true)
    }

    private fun selectedCategoryValue(): String {
        return when (binding.reportForm.spCategory.selectedItemPosition) {
            1 -> "ELECTRONICS"
            2 -> "CARDS_IDS"
            3 -> "WALLETS_MONEY"
            4 -> "KEYS"
            5 -> "BAGS_CLOTHES"
            6 -> "DOCUMENTS_BOOKS"
            7 -> "OTHER"
            else -> ""
        }
    }

    private fun selectedLocationTags(): List<String> {
        val tags = mutableListOf<String>()
        if (binding.reportForm.chipBuildingA.isChecked) tags += getString(R.string.location_tag_building_a)
        if (binding.reportForm.chipLibrary.isChecked) tags += getString(R.string.location_tag_library)
        if (binding.reportForm.chipCafeteria.isChecked) tags += getString(R.string.location_tag_cafeteria)
        if (binding.reportForm.chipHall.isChecked) tags += getString(R.string.location_tag_hall)
        if (binding.reportForm.chipLabs.isChecked) tags += getString(R.string.location_tag_labs)
        return tags
    }

    private fun syncCustodyCards(checkedId: Int) {
        val atSecurity = checkedId == R.id.rbAtSecurity
        val withFinder = checkedId == R.id.rbWithFinder
        binding.reportForm.cardCustodySecurity.isSelected = atSecurity
        binding.reportForm.cardCustodyFinder.isSelected = withFinder
        binding.reportForm.rbAtSecurityIndicator.isChecked = atSecurity
        binding.reportForm.rbWithFinderIndicator.isChecked = withFinder
        binding.reportForm.tvPhoneLabel.text = getString(
            if (withFinder) R.string.found_report_phone_label_required else R.string.found_report_phone_label
        )
        binding.reportForm.cbShowPhone.text = getString(
            if (withFinder) R.string.found_report_show_phone_required else R.string.found_report_show_phone
        )
        binding.reportForm.cbShowPhone.isEnabled = !withFinder
        if (withFinder) {
            binding.reportForm.cbShowPhone.isChecked = true
        } else {
            binding.reportForm.cbShowPhone.isChecked = false
        }
        binding.reportForm.tvOfficeFixedHint.visibility = if (atSecurity) View.VISIBLE else View.GONE
        binding.reportForm.tvPhoneError.visibility = View.GONE
        binding.reportForm.tvHandoverError.visibility = View.GONE
    }

    private fun setupLocationChips() {
        val chips = listOf(
            binding.reportForm.chipBuildingA,
            binding.reportForm.chipLibrary,
            binding.reportForm.chipCafeteria,
            binding.reportForm.chipHall,
            binding.reportForm.chipLabs
        )
        var syncing = false
        binding.reportForm.chipGroupLocations.setOnCheckedStateChangeListener { _, checkedIds ->
            if (syncing) return@setOnCheckedStateChangeListener
            val checkedId = checkedIds.firstOrNull()
            if (checkedId == null) return@setOnCheckedStateChangeListener
            val chip = chips.firstOrNull { it.id == checkedId } ?: return@setOnCheckedStateChangeListener
            val text = chip.text?.toString().orEmpty()
            val current = binding.reportForm.etReportLocation.text?.toString().orEmpty()
            if (current != text) {
                syncing = true
                binding.reportForm.etReportLocation.setText(text)
                binding.reportForm.etReportLocation.setSelection(binding.reportForm.etReportLocation.text?.length ?: 0)
                syncing = false
            }
        }
        binding.reportForm.etReportLocation.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                if (syncing) return
                val value = s?.toString().orEmpty()
                val match = chips.firstOrNull { it.text?.toString() == value }
                syncing = true
                if (match == null) {
                    binding.reportForm.chipGroupLocations.clearCheck()
                } else if (!match.isChecked) {
                    binding.reportForm.chipGroupLocations.check(match.id)
                }
                syncing = false
            }
        })
    }

    private fun guessMimeType(uri: Uri): String {
        val name = uri.lastPathSegment?.lowercase().orEmpty()
        return if (name.endsWith(".png")) "image/png" else "image/jpeg"
    }

    private fun fileNameForMime(mime: String): String = if (mime.lowercase().contains("png")) "found-item.png" else "found-item.jpg"

    private fun normalizeEgyptianPhone(input: String): String? {
        val digits = input.filter { it.isDigit() }
        val normalized = when {
            digits.startsWith("00201") && digits.length == 14 -> "0" + digits.substring(2)
            digits.startsWith("201") && digits.length == 12 -> "0" + digits.substring(2)
            digits.startsWith("01") && digits.length == 11 -> digits
            digits.isBlank() -> ""
            else -> return null
        }
        if (normalized.isBlank()) return null
        val validPrefixes = listOf("010", "011", "012", "015")
        return if (validPrefixes.any { normalized.startsWith(it) }) normalized else null
    }

    private fun clearReportErrors() {
        binding.reportForm.tvImageError.visibility = View.GONE
        binding.reportForm.tvTitleError.visibility = View.GONE
        binding.reportForm.tvCategoryError.visibility = View.GONE
        binding.reportForm.tvDateTimeError.visibility = View.GONE
        binding.reportForm.tvLocationError.visibility = View.GONE
        binding.reportForm.tvHandoverError.visibility = View.GONE
        binding.reportForm.tvFinderNameError.visibility = View.GONE
        binding.reportForm.tvPhoneError.visibility = View.GONE
        binding.reportForm.tvFormError.visibility = View.GONE
    }

    private fun showReportFieldError(message: String, image: Boolean = false, form: Boolean = false) {
        when {
            image -> { binding.reportForm.tvImageError.text = message; binding.reportForm.tvImageError.visibility = View.VISIBLE }
            form -> { binding.reportForm.tvFormError.text = message; binding.reportForm.tvFormError.visibility = View.VISIBLE }
            else -> Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    private fun setReportSubmitting(loading: Boolean, draft: Boolean) {
        isSubmittingReport = loading
        binding.reportForm.progressSubmit.visibility = if (loading) View.VISIBLE else View.GONE
        binding.reportForm.btnPublishReport.isEnabled = !loading
        binding.reportForm.btnSaveDraft.isEnabled = !loading
        binding.reportForm.btnPickImage.isEnabled = !loading
        binding.reportForm.btnRemoveImage.isEnabled = !loading
        binding.reportForm.btnPublishReport.text = getString(if (loading && !draft) R.string.found_report_publishing else R.string.found_report_publish)
        binding.reportForm.btnSaveDraft.text = getString(if (loading && draft) R.string.found_report_saving_draft else R.string.found_report_save_draft)
    }

    private val pickAccountPhotoLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) saveAccountPhoto(uri)
    }

    private fun pickAccountPhoto() {
        pickAccountPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    private fun saveAccountPhoto(uri: Uri) {
        lifecycleScope.launch {
            val key = currentAccountKey
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val source = contentResolver.openInputStream(uri) ?: throw IllegalArgumentException()
                    val original = source.use { BitmapFactory.decodeStream(it) }
                        ?: throw IllegalArgumentException()
                    val scale = minOf(1f, 512f / maxOf(original.width, original.height).toFloat())
                    val width = maxOf(1, (original.width * scale).toInt())
                    val height = maxOf(1, (original.height * scale).toInt())
                    val scaled = Bitmap.createScaledBitmap(original, width, height, true)
                    val file = File(filesDir, sessionRepository.profileKey(key) + ".jpg")
                    FileOutputStream(file).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    }
                    if (scaled !== original) scaled.recycle()
                    original.recycle()
                    file.absolutePath
                }
            }
            result.fold(
                onSuccess = { path ->
                    sessionRepository.saveProfilePhotoPath(key, path)
                    loadAccountPhoto(key)
                },
                onFailure = {
                    Snackbar.make(binding.accountScrollView, getString(R.string.account_photo_save_error), Snackbar.LENGTH_LONG).show()
                }
            )
        }
    }

    private fun removeAccountPhoto() {
        lifecycleScope.launch {
            val key = currentAccountKey
            val path = sessionRepository.getProfilePhotoPath(key)
            sessionRepository.saveProfilePhotoPath(key, null)
            withContext(Dispatchers.IO) {
                if (!path.isNullOrBlank()) runCatching { File(path).delete() }
            }
            loadAccountPhoto(key)
        }
    }

    private fun showLogoutConfirmation() {
        if (supportFragmentManager.findFragmentByTag(LOGOUT_DIALOG_TAG) != null) return
        LogoutConfirmationDialogFragment().show(supportFragmentManager, LOGOUT_DIALOG_TAG)
    }

    private fun clearReportForm() {
        binding.reportForm.etReportTitle.text?.clear()
        binding.reportForm.etReportDescription.text?.clear()
        binding.reportForm.spCategory.setSelection(0)
        binding.reportForm.etReportLocation.text?.clear()

        binding.reportForm.etPhone.text?.clear()
        binding.reportForm.cbShowPhone.isChecked = false
        binding.reportForm.rgCustody.check(R.id.rbWithFinder)
        syncCustodyCards(R.id.rbWithFinder)
        binding.reportForm.chipGroupLocations.clearCheck()
        clearSelectedImage()
        clearReportErrors()
        val now = LocalDateTime.now()
        selectedFoundDate = now.toLocalDate()
        selectedFoundTime = now.toLocalTime().withSecond(0).withNano(0)
        binding.reportForm.etFoundDate.setText(selectedFoundDate?.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")))
        binding.reportForm.etFoundTime.setText(selectedFoundTime?.format(DateTimeFormatter.ofPattern("HH:mm")))
        lifecycleScope.launch {
            val name = sessionRepository.readUser()?.fullName?.trim().orEmpty()
            if (name.isNotBlank()) binding.reportForm.etFinderName.setText(name) else binding.reportForm.etFinderName.text?.clear()
        }
    }

    private fun logout() {
        lifecycleScope.launch {
            val token = sessionRepository.authToken.first()
            if (!token.isNullOrBlank()) {
                runCatching { authRepository.logout(token) }
            }
            sessionRepository.logout()
            navigateToUnauthenticated(this@HomeActivity)
        }
    }

    override fun onDestroy() {
        itemRepository.close()
        authRepository.close()
        super.onDestroy()
    }

    class LogoutConfirmationDialogFragment : DialogFragment() {
        override fun onCreateDialog(savedInstanceState: Bundle?): android.app.Dialog {
            val builder = MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.account_logout_title)
                .setMessage(R.string.account_logout_message)
                .setPositiveButton(R.string.account_logout_confirm) { _, _ ->
                    (activity as? HomeActivity)?.logout()
                }
                .setNegativeButton(R.string.cancel) { _, _ -> }
            val dialog = builder.create()
            dialog.setOnShowListener {
                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setTextColor(getColorCompat(R.color.danger_red))
                dialog.getButton(DialogInterface.BUTTON_NEGATIVE).setTextColor(getColorCompat(R.color.primary_navy))
            }
            return dialog
        }

        override fun onStart() {
            super.onStart()
            dialog?.window?.decorView?.layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        private fun getColorCompat(resId: Int): Int {
            return ContextCompat.getColor(requireContext(), resId)
        }
    }
}

