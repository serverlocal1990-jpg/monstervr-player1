package com.irisvr.player.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.irisvr.player.R
import com.irisvr.player.databinding.FragmentLibraryBinding
import com.irisvr.player.library.MediaStoreVideos
import com.irisvr.player.library.PlaylistStore
import com.irisvr.player.library.VideoEntry

/**
 * "Media" tab: all local videos, newest first.
 * Tap to choose VR/2D playback; long-press to add to a playlist.
 */
class MediaFragment : Fragment() {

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
            onClick = { entry -> (entry.payload as? VideoEntry)?.let { choosePlayback(it) } },
            onLongClick = { entry ->
                (entry.payload as? VideoEntry)?.let { showAddToPlaylist(it) } != null
            },
        )
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.adapter = adapter

        binding.emptyAction.setOnClickListener { onEmptyAction() }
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
        if (!MainActivity.hasVideoPermission(requireContext())) {
            adapter.submit(emptyList())
            binding.emptyText.setText(R.string.permission_needed)
            binding.emptyAction.setText(R.string.grant_permission)
            binding.emptyState.visibility = View.VISIBLE
            return
        }
        val videos = MediaStoreVideos.query(requireContext())
        adapter.submit(videos.map { EntryItem(it.title, it.folder, it) })
        if (videos.isEmpty()) {
            binding.emptyText.setText(R.string.no_videos)
            binding.emptyAction.setText(R.string.add_server)
            binding.emptyState.visibility = View.VISIBLE
        } else {
            binding.emptyState.visibility = View.GONE
        }
    }

    private fun onEmptyAction() {
        val activity = activity as? MainActivity ?: return
        if (MainActivity.hasVideoPermission(requireContext())) {
            MainActivity.showOpenStreamDialog(activity, activity.serverStore)
        } else {
            activity.requestVideoPermission()
        }
    }

    private fun choosePlayback(video: VideoEntry) {
        MainActivity.showWatchChooser(requireContext(), video.uri, video.title)
    }

    private fun showAddToPlaylist(video: VideoEntry) {
        val names = playlistStore.names()
        val options = names + getString(R.string.new_playlist)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.add_to_playlist)
            .setItems(options.toTypedArray()) { _, which ->
                if (which == names.size) {
                    MainActivity.showNewPlaylistDialog(requireContext()) { name ->
                        playlistStore.create(name)
                        playlistStore.add(name, video.uri.toString(), video.title)
                        toastAdded(name)
                    }
                } else {
                    playlistStore.add(names[which], video.uri.toString(), video.title)
                    toastAdded(names[which])
                }
            }
            .show()
    }

    private fun toastAdded(name: String) {
        Toast.makeText(
            requireContext(),
            getString(R.string.added_to_playlist, name),
            Toast.LENGTH_SHORT,
        ).show()
    }
}
