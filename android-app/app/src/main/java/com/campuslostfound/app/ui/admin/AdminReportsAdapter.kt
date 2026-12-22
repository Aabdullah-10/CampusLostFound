package com.campuslostfound.app.ui.admin

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.campuslostfound.app.R
import com.campuslostfound.app.data.remote.AdminReportDto
import com.campuslostfound.app.databinding.ItemAdminReportBinding
import com.campuslostfound.app.ui.common.ArabicDateFormatter

class AdminReportsAdapter(
    private val onReportClick: (AdminReportDto) -> Unit
) : RecyclerView.Adapter<AdminReportsAdapter.ReportViewHolder>() {

    private var reports: List<AdminReportDto> = emptyList()

    fun submitList(newReports: List<AdminReportDto>) {
        reports = newReports
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportViewHolder {
        val binding = ItemAdminReportBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ReportViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ReportViewHolder, position: Int) = holder.bind(reports[position])

    override fun getItemCount(): Int = reports.size

    inner class ReportViewHolder(private val binding: ItemAdminReportBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(report: AdminReportDto) {
            val context = itemView.context
            val unavailable = context.getString(R.string.admin_details_not_available)
            binding.tvReportItemTitle.text = report.itemTitle?.takeIf { it.isNotBlank() } ?: unavailable
            val status = report.reviewStatus?.takeIf { it.isNotBlank() } ?: report.status
            binding.tvReportStatus.text = context.getString(adminStatusLabelRes(status))
            binding.tvReportStatus.setBackgroundResource(adminStatusBackgroundRes(status))
            binding.tvReportStatus.setTextColor(ContextCompat.getColor(context, adminStatusTextColorRes(status)))

            val reporter = report.reporterName?.takeIf { it.isNotBlank() } ?: unavailable
            binding.tvReportReporter.text = context.getString(R.string.admin_report_reporter_label) + ": " + reporter
            binding.tvReportType.text = context.getString(R.string.admin_report_type_label) + ": " +
                context.getString(adminReportTypeLabelRes(report.reportType))

            val notes = report.notes?.takeIf { it.isNotBlank() }
                ?: report.rejectReason?.takeIf { it.isNotBlank() }
            binding.tvReportNotes.visibility = if (notes.isNullOrBlank()) android.view.View.GONE else android.view.View.VISIBLE
            if (!notes.isNullOrBlank()) {
                binding.tvReportNotes.text = context.getString(R.string.admin_report_notes_label) + ": " + notes
            }

            val created = ArabicDateFormatter.formatFull(report.createdAt)
            binding.tvReportCreatedAt.visibility = if (created.isBlank()) android.view.View.GONE else android.view.View.VISIBLE
            binding.tvReportCreatedAt.text = context.getString(R.string.admin_report_created_label) + ": " + created

            val reviewed = ArabicDateFormatter.formatFull(report.reviewedAt)
            binding.tvReportReviewedAt.visibility = if (reviewed.isBlank()) android.view.View.GONE else android.view.View.VISIBLE
            binding.tvReportReviewedAt.text = context.getString(R.string.admin_report_reviewed_label) + ": " + reviewed

            binding.reportCardRoot.setOnClickListener { onReportClick(report) }
        }
    }
}
