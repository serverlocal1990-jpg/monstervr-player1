package com.irisvr.player.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayoutMediator
import com.irisvr.player.R
import com.irisvr.player.databinding.ActivityMainBinding
import com.irisvr.player.library.PlaylistStore
import com.irisvr.player.library.ServerStore
import com.irisvr.player.playback.PlaybackConfig

/**
 * Library shell: 4 tabs (Media, Folders, Playlists, Servers) plus the Open stream
 * dialog. Opens straight into working defaults - no onboarding, no setup wizard.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    val serverStore: ServerStore by lazy { ServerStore(applicationContext) }
    val playlistStore: PlaylistStore by lazy { PlaylistStore(applicationContext) }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Fragments re-query in onResume when the system dialog has closed.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.pager.adapter = LibraryPagerAdapter(this)
        TabLayoutMediator(binding.tabLayout, binding.pager) { tab, position ->
            tab.text = when (position) {
                TAB_MEDIA -> getString(R.string.tab_media)
                TAB_FOLDERS -> getString(R.string.tab_folders)
                TAB_PLAYLISTS -> getString(R.string.tab_playlists)
                else -> getString(R.string.tab_servers)
            }
        }.attach()

        binding.openStreamButton.setOnClickListener {
            showOpenStreamDialog(this, serverStore)
        }
    }

    fun requestVideoPermission() {
        val permission = videoPermission()
        if (ContextCompat.checkSelfPermission(this, permission) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(permission)
        }
    }

    private class LibraryPagerAdapter(
        activity: AppCompatActivity,
    ) : FragmentStateAdapter(activity) {

        override fun getItemCount(): Int = TAB_COUNT

        override fun createFragment(position: Int): Fragment = when (position) {
            TAB_MEDIA -> MediaFragment()
            TAB_FOLDERS -> FoldersFragment()
            TAB_PLAYLISTS -> PlaylistsFragment()
            else -> ServersFragment()
        }
    }

    companion object {
        private const val TAB_MEDIA = 0
        private const val TAB_FOLDERS = 1
        private const val TAB_PLAYLISTS = 2
        private const val TAB_SERVERS = 3
        private const val TAB_COUNT = 4

        private fun videoPermission(): String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_VIDEO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

        fun hasVideoPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, videoPermission()) ==
                PackageManager.PERMISSION_GRANTED

        /** Playback chooser: Watch in VR (2-eye stereo) vs Watch in 2D. */
        fun showWatchChooser(context: Context, uri: Uri, title: String?) {
            MaterialAlertDialogBuilder(context)
                .setTitle(title ?: context.getString(R.string.open_stream))
                .setItems(
                    arrayOf(
                        context.getString(R.string.watch_in_vr),
                        context.getString(R.string.watch_in_2d),
                    ),
                ) { _, which ->
                    VrPlayerActivity.start(
                        context,
                        PlaybackConfig(uri = uri, vrEnabled = which == TAB_MEDIA),
                    )
                }
                .show()
        }

        /**
         * Open stream URL dialog (.m3u8 / MP4). Saving also stores the URL in the
         * Servers tab for reuse, then offers the VR/2D chooser.
         */
        fun showOpenStreamDialog(activity: Activity, serverStore: ServerStore) {
            val pad = (20 * activity.resources.displayMetrics.density).toInt()
            val container = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad / 2, pad, 0)
            }
            val nameInput = EditText(activity).apply {
                hint = activity.getString(R.string.server_name)
                setSingleLine()
                inputType = InputType.TYPE_CLASS_TEXT
            }
            val urlInput = EditText(activity).apply {
                hint = activity.getString(R.string.server_url)
                setSingleLine()
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            }
            container.addView(nameInput)
            container.addView(urlInput)

            MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.open_stream)
                .setView(container)
                .setPositiveButton(R.string.save) { _, _ ->
                    val name = nameInput.text.toString().trim()
                    val url = urlInput.text.toString().trim()
                    if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                        serverStore.add(name, url)
                        showWatchChooser(activity, Uri.parse(url), name.ifBlank { url })
                    } else {
                        Toast.makeText(activity, R.string.invalid_url, Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        /** Creates a new (initially empty) playlist by name. */
        fun showNewPlaylistDialog(context: Context, onCreated: (String) -> Unit) {
            val pad = (20 * context.resources.displayMetrics.density).toInt()
            val input = EditText(context).apply {
                hint = context.getString(R.string.playlist_name)
                setSingleLine()
                inputType = InputType.TYPE_CLASS_TEXT
            }
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad / 2, pad, 0)
                addView(input)
            }
            MaterialAlertDialogBuilder(context)
                .setTitle(R.string.create_playlist)
                .setView(container)
                .setPositiveButton(R.string.save) { _, _ ->
                    val name = input.text.toString().trim()
                    if (name.isNotBlank()) onCreated(name)
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }
}
