package com.qs

import android.app.Dialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.documentfile.provider.DocumentFile
import androidx.viewpager2.widget.ViewPager2
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private var viewPager: ViewPager2? = null
    private lateinit var emptyView: View
    private lateinit var pickBtn: Button
    private lateinit var btnShuffle: TextView
    private var historyStore: HistoryStore? = null

    private lateinit var videoList: MutableList<Uri>

    private val prefs by lazy { getSharedPreferences("app", MODE_PRIVATE) }

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                prefs.edit().putString("folder", uri.toString()).apply()
                loadVideos(uri)
            } catch (e: Throwable) {
                Toast.makeText(this, "选择目录失败: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val crashPrefs = getSharedPreferences("crash", MODE_PRIVATE)
        if (crashPrefs.contains(CrashHandler.KEY_CRASH)) {
            startActivity(Intent(this, CrashReportActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_main)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
        }

        viewPager = findViewById(R.id.viewPager)
        emptyView = findViewById(R.id.emptyView)
        pickBtn = findViewById(R.id.pickBtn)
        btnShuffle = findViewById(R.id.btnShuffle)

        try {
            historyStore = HistoryStore(this)
        } catch (e: Throwable) {
            Toast.makeText(this, "历史记录模块不可用: ${e.message}", Toast.LENGTH_SHORT).show()
        }

        viewPager?.orientation = ViewPager2.ORIENTATION_VERTICAL
        viewPager?.offscreenPageLimit = 1
        pickBtn.visibility = View.VISIBLE
        emptyView.visibility = View.VISIBLE
        viewPager?.visibility = View.GONE
        btnShuffle.visibility = View.GONE
        pickBtn.setOnClickListener { pickFolder.launch(null) }

        val savedUri = prefs.getString("folder", null)
        if (savedUri != null) {
            try {
                loadVideos(Uri.parse(savedUri))
            } catch (e: Throwable) {
                Toast.makeText(this, "加载目录失败: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }

        viewPager?.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                (viewPager?.adapter as? VideoAdapter)?.setCurrent(position)
                syncShuffleButtonVisibility()
            }
        })

        // 随机按钮点击：跳转随机视频，跳转后隐藏按钮
        btnShuffle.setOnClickListener {
            if (!::videoList.isInitialized || videoList.isEmpty()) return@setOnClickListener
            val randomPos = videoList.indices.random()
            viewPager?.setCurrentItem(randomPos, true)
            btnShuffle.visibility = View.GONE
        }
    }

    // 同步随机按钮显隐：播放=隐藏，暂停=显示
    private fun syncShuffleButtonVisibility() {
        val adapter = viewPager?.adapter as? VideoAdapter ?: return
        val currentPos = viewPager?.currentItem ?: 0
        val isPlaying = adapter.isPlaying(currentPos)
        btnShuffle.visibility = if (isPlaying) View.GONE else View.VISIBLE
    }

    private fun loadVideos(treeUri: Uri) {
        Executors.newSingleThreadExecutor().execute {
            val videos = mutableListOf<Uri>()
            val readError: String? = try {
                val root = DocumentFile.fromTreeUri(this, treeUri)
                if (root != null) collectVideos(root, videos)
                null
            } catch (e: Throwable) {
                e.message
            }

            runOnUiThread {
                if (readError != null) {
                    Toast.makeText(this@MainActivity, "读取目录出错: $readError", Toast.LENGTH_LONG).show()
                    emptyView.visibility = View.VISIBLE
                    pickBtn.visibility = View.VISIBLE
                    viewPager?.visibility = View.GONE
                    btnShuffle.visibility = View.GONE
                    return@runOnUiThread
                }
                if (videos.isEmpty()) {
                    emptyView.visibility = View.VISIBLE
                    pickBtn.visibility = View.VISIBLE
                    viewPager?.visibility = View.GONE
                    btnShuffle.visibility = View.GONE
                } else {
                    emptyView.visibility = View.GONE
                    pickBtn.visibility = View.GONE
                    viewPager?.visibility = View.VISIBLE
                    videoList = videos
                    // 加载完先同步一次状态
                    syncShuffleButtonVisibility()

                    val adapter = VideoAdapter(this@MainActivity, videoList, historyStore, {
                        syncShuffleButtonVisibility()
                    })
                    viewPager?.adapter = adapter
                    adapter.setCurrent(0)
                }
            }
        }
    }

    private fun showCustomMenu() {
        try {
            val dialog = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar)
            val view = layoutInflater.inflate(R.layout.dialog_menu, null)
            dialog.setContentView(view)
            dialog.window?.let { window ->
                window.setGravity(Gravity.BOTTOM)
                window.setLayout(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                )
                window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                window.attributes = window.attributes.apply { dimAmount = 0.6f }
            }

            view.findViewById<View>(R.id.btn_toggle).setOnClickListener {
                toggleOrientation()
                dialog.dismiss()
            }
            view.findViewById<View>(R.id.btn_folder).setOnClickListener {
                pickFolder.launch(null)
                dialog.dismiss()
            }
            view.findViewById<View>(R.id.btn_cancel).setOnClickListener { dialog.dismiss() }

            dialog.show()
        } catch (e: Throwable) {
            Toast.makeText(this, "菜单打开失败: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun toggleOrientation() {
        viewPager?.let { vp ->
            if (vp.orientation == ViewPager2.ORIENTATION_VERTICAL) {
                vp.orientation = ViewPager2.ORIENTATION_HORIZONTAL
                Toast.makeText(this, "左右滑动", Toast.LENGTH_SHORT).show()
            } else {
                vp.orientation = ViewPager2.ORIENTATION_VERTICAL
                Toast.makeText(this, "上下滑动", Toast.LENGTH_SHORT).show()
            }
            (vp.adapter as? VideoAdapter)?.setCurrent(vp.currentItem)
            syncShuffleButtonVisibility()
        }
    }

    private fun collectVideos(dir: DocumentFile, out: MutableList<Uri>) {
        val exts = listOf(".mp4", ".webm", ".mkv", ".mov", ".m4v")
        for (f in dir.listFiles()) {
            if (f.isDirectory) {
                collectVideos(f, out)
            } else if (f.isFile && exts.any { f.name?.lowercase()?.endsWith(it) == true }) {
                val fileName = f.name ?: ""
                if (!fileName.startsWith(".") && f.length() > 1024) out.add(f.uri)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        (viewPager?.adapter as? VideoAdapter)?.saveCurrentPosition()
    }

    override fun onDestroy() {
        super.onDestroy()
        (viewPager?.adapter as? VideoAdapter)?.releaseAll()
    }
}
