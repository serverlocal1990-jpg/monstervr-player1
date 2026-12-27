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
import com.irisvr.player.library.PlaylistItem
import com.irisvr.player.library.PlaylistStore

/**
 * "Playlists" tab: named lists built from the Media tab (long-press a video).
 * Tap a playlist to play one of its items; long-press to delete the playlist.
 */
class PlaylistsFragment : Fragment() {

    private var _binding: FragmentLibraryBinding? = null
    private val binding get() = _binding!!

    private lateinit var playlistStore: PlaylistStore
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
        playlistStore = PlaylistStore(requireContext())
        adapter = EntryAdapter(
            onClick = { entry -> (entry.payload as? String)?.let { showPlaylist(it) } },
            onLongClick = { entry ->
                (entry.payload as? String)?.let { confirmDelete(it) } != null
            },
        )
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.adapter = adapter

        binding.emptyAction.setOnClickListener { createPlaylist() }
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
        val names = playlistStore.names()
        adapter.submit(
            names.map { name ->
                EntryItem(
                    title = name,
                    subtitle = resources.getQuantityString(
                        R.plurals.videos_plural,
                        playlistStore.items(name).size,
                        playlistStore.items(name).size,
                    ),
                    payload = name,
                )
            },
        )
        if (names.isEmpty()) {
            binding.emptyText.setText(R.string.no_playlists)
            binding.emptyAction.setText(R.string.create_playlist)
            binding.emptyState.visibility = View.VISIBLE
        } else {
            binding.emptyState.visibility = View.GONE
        }
    }

    private fun createPlaylist() {
        MainActivity.showNewPlaylistDialog(requireContext()) { name ->
            playlistStore.create(name)
            refresh()
        }
    }

    private fun showPlaylist(name: String) {
        val items: List<PlaylistItem> = playlistStore.items(name)
        if (items.isEmpty()) {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(name)
                .setMessage(R.string.no_videos)
                .setPositiveButton(R.string.cancel, null)
                .show()
            return
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(name)
            .setItems(items.map { it.title }.toTypedArray()) { _, which ->
                val item = items[which]
                MainActivity.showWatchChooser(requireContext(), Uri.parse(item.uri), item.title)
            }
            .show()
    }

    private fun confirmDelete(name: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setMessage(getString(R.string.delete_confirm, name))
            .setPositiveButton(R.string.delete) { _, _ ->
                playlistStore.delete(name)
                refresh()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
