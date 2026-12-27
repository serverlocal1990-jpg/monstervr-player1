package com.irisvr.player.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.irisvr.player.databinding.ItemEntryBinding

/**
 * One row in a library list: a title, an optional subtitle and any payload the
 * hosting fragment needs (e.g. a [com.irisvr.player.library.VideoEntry]).
 */
data class EntryItem(
    val title: String,
    val subtitle: String,
    val payload: Any? = null,
)

/**
 * Lean single-view-type list adapter shared by all library tabs.
 */
class EntryAdapter(
    private val onClick: (EntryItem) -> Unit,
    private val onLongClick: ((EntryItem) -> Boolean)? = null,
) : RecyclerView.Adapter<EntryAdapter.ViewHolder>() {

    private val items = mutableListOf<EntryItem>()

    fun submit(newItems: List<EntryItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(
            ItemEntryBinding.inflate(LayoutInflater.from(parent.context), parent, false),
        )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(
        private val binding: ItemEntryBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: EntryItem) {
            binding.entryTitle.text = item.title
            binding.entrySubtitle.text = item.subtitle
            binding.entrySubtitle.visibility =
                if (item.subtitle.isBlank()) View.GONE else View.VISIBLE
            binding.root.setOnClickListener { onClick(item) }
            binding.root.setOnLongClickListener { onLongClick?.invoke(item) ?: false }
        }
    }
}
