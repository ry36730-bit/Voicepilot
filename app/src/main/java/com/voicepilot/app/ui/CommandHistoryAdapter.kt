package com.voicepilot.app.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.voicepilot.app.R
import com.voicepilot.app.core.CommandEntry
import com.voicepilot.app.databinding.ItemCommandHistoryBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CommandHistoryAdapter : RecyclerView.Adapter<CommandHistoryAdapter.VH>() {

    private val items = mutableListOf<CommandEntry>()
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    fun submitList(newItems: List<CommandEntry>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemCommandHistoryBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val entry = items[position]
        with(holder.binding) {
            tvSpoken.text = "\"${entry.spokenText}\""
            tvResult.text = entry.resultMessage
            tvMeta.text = "${entry.skillName} • ${timeFormat.format(Date(entry.timestamp))}"
            val colorRes = if (entry.success) R.color.status_ok else R.color.status_warn
            tvMeta.setTextColor(ContextCompat.getColor(root.context, colorRes))
        }
    }

    override fun getItemCount(): Int = items.size

    class VH(val binding: ItemCommandHistoryBinding) : RecyclerView.ViewHolder(binding.root)
}
