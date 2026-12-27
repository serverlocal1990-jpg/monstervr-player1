package com.irisvr.player.ui

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.irisvr.player.R
import com.irisvr.player.databinding.FragmentLibraryBinding
import com.irisvr.player.library.ServerEntry
import com.irisvr.player.library.ServerStore

/**
 * "Servers" tab: saved stream/server URLs added through the Open stream dialog.
 * Tap to choose VR/2D playback; long-press to remove an entry.
 */
class ServersFragment : Fragment() {

    private var _binding: FragmentLibraryBinding? = null
    private val binding get() = _binding!!

    private lateinit var serverStore: ServerStore
    private lateinit var adapter: EntryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentLibraryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        serverStore = ServerStore(requireContext())
        adapter = EntryAdapter(
            onClick = { entry -> (entry.payload as? ServerEntry)?.let { choosePlayback(it) } },
            onLongClick = { entry ->
                (entry.payload as? ServerEntry)?.let { confirmDelete(it) } != null
            },
        )
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.adapter = adapter

        binding.emptyAction.setOnClickListener { addStream() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun refresh() {
        val entries = serverStore.entries()
        adapter.submit(entries.map { EntryItem(it.name, it.url, it) })
        if (entries.isEmpty()) {
            binding.emptyText.setText(R.string.no_servers)
            binding.emptyAction.setText(R.string.add_server)
            binding.emptyState.visibility = View.VISIBLE
        } else {
            binding.emptyState.visibility = View.GONE
        }
    }

    private fun addStream() {
        val activity = activity as? MainActivity ?: return
        MainActivity.showOpenStreamDialog(activity, activity.serverStore)
    }

    private fun choosePlayback(entry: ServerEntry) {
        MainActivity.showWatchChooser(requireContext(), Uri.parse(entry.url), entry.name)
    }

    private fun confirmDelete(entry: ServerEntry) {
        MaterialAlertDialogBuilder(requireContext())
            .setMessage(getString(R.string.delete_confirm, entry.name))
            .setPositiveButton(R.string.delete) { _, _ ->
                serverStore.remove(entry.url)
                refresh()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
