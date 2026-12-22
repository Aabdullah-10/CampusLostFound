package com.campuslostfound.app.ui.admin

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.campuslostfound.app.R
import com.campuslostfound.app.data.remote.AdminItemDto
import com.campuslostfound.app.databinding.ItemAdminItemBinding
import com.campuslostfound.app.ui.common.ArabicDateFormatter
import com.campuslostfound.app.ui.common.categoryLabel
import com.campuslostfound.app.ui.common.cleanLocation
import com.campuslostfound.app.ui.common.custodyStatusLabelRes

class AdminItemsAdapter(
    private val onEdit: (AdminItemDto) -> Unit,
    private val onDelete: (AdminItemDto) -> Unit
) : RecyclerView.Adapter<AdminItemsAdapter.ItemViewHolder>() {

    private var items: List<AdminItemDto> = emptyList()

    fun submitList(newItems: List<AdminItemDto>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemViewHolder {
        val binding = ItemAdminItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ItemViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ItemViewHolder, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class ItemViewHolder(private val binding: ItemAdminItemBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: AdminItemDto) {
            val context = itemView.context
            val unavailable = context.getString(R.string.admin_details_not_available)
            binding.tvAdminItemTitle.text = item.title.takeIf { it.isNotBlank() } ?: unavailable
            val status = itemAdminStatus(item.reviewStatus, item.deliveredAt)
            binding.tvAdminItemStatus.text = context.getString(adminStatusLabelRes(status))
            binding.tvAdminItemStatus.setBackgroundResource(adminStatusBackgroundRes(status))
            binding.tvAdminItemStatus.setTextColor(ContextCompat.getColor(context, adminStatusTextColorRes(status)))

            val category = categoryLabel(context, item.category)
            val custody = context.getString(custodyStatusLabelRes(item.custodyStatus ?: item.type))
            binding.tvAdminItemCategory.text = category + " • " + custody

            val location = cleanLocation(item.location)
            binding.tvAdminItemLocation.visibility = if (location.isBlank()) View.GONE else View.VISIBLE
            binding.tvAdminItemLocation.text = context.getString(R.string.admin_details_location_label) + ": " + location

            val owner = item.ownerName?.takeIf { it.isNotBlank() } ?: item.finderName?.takeIf { it.isNotBlank() } ?: unavailable
            binding.tvAdminItemOwner.text = context.getString(R.string.admin_item_owner_label) + ": " + owner

            val date = ArabicDateFormatter.formatFull(item.foundAt ?: item.date)
            binding.tvAdminItemDate.visibility = if (date.isBlank()) View.GONE else View.VISIBLE
            binding.tvAdminItemDate.text = context.getString(R.string.admin_details_date_label) + ": " + date

            binding.btnEditItem.setOnClickListener { onEdit(item) }
            binding.btnDeleteItem.setOnClickListener { onDelete(item) }
        }
    }
}
