package com.irisvr.player.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.irisvr.player.R
import com.irisvr.player.databinding.FragmentLibraryBinding
import com.irisvr.player.library.MediaStoreVideos
import com.irisvr.player.library.VideoEntry

/**
 * "Folders" tab: local videos grouped by their storage folder.
 * Tap a folder, then pick one of its videos to watch.
 */
class FoldersFragment : Fragment() {

    private var _binding: FragmentLibraryBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: EntryAdapter
    private var videosByFolder: Map<String, List<VideoEntry>> = emptyMap()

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
        adapter = EntryAdapter(
            onClick = { entry -> (entry.payload as? String)?.let { showFolderVideos(it) } },
        )
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.adapter = adapter

        binding.emptyAction.setOnClickListener {
            (activity as? MainActivity)?.requestVideoPermission()
        }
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
            videosByFolder = emptyMap()
            binding.emptyText.setText(R.string.permission_needed)
            binding.emptyAction.setText(R.string.grant_permission)
            binding.emptyAction.visibility = View.VISIBLE
            binding.emptyState.visibility = View.VISIBLE
            return
        }
        videosByFolder = MediaStoreVideos.query(requireContext())
            .filter { it.folder.isNotBlank() }
            .groupBy { it.folder }
            .toSortedMap()
        adapter.submit(
            videosByFolder.map { (folder, videos) ->
                EntryItem(
                    title = folder,
                    subtitle = resources.getQuantityString(
                        R.plurals.videos_plural,
                        videos.size,
                        videos.size,
                    ),
                    payload = folder,
                )
            },
        )
        if (videosByFolder.isEmpty()) {
            binding.emptyText.setText(R.string.no_folders)
            binding.emptyAction.visibility = View.GONE
            binding.emptyState.visibility = View.VISIBLE
        } else {
            binding.emptyState.visibility = View.GONE
        }
    }

    private fun showFolderVideos(folder: String) {
        val videos = videosByFolder[folder] ?: return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(folder)
            .setItems(videos.map { it.title }.toTypedArray()) { _, which ->
                val video = videos[which]
                MainActivity.showWatchChooser(requireContext(), video.uri, video.title)
            }
            .show()
    }
}
