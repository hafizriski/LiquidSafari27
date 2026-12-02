package com.liquid.safari27

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView

class MainActivity : AppCompatActivity() {
    private data class BrowserTab(val id: Int, val view: WebView, var title: String = "Tab baru")

    private lateinit var root: View
    private lateinit var target: BlurTarget
    private lateinit var webContainer: FrameLayout
    private lateinit var topGlass: BlurView
    private lateinit var bottomGlass: BlurView
    private lateinit var address: EditText
    private lateinit var progress: ProgressBar
    private lateinit var backTop: ImageButton
    private lateinit var backBottom: ImageButton
    private lateinit var forward: ImageButton

    private val tabs = mutableListOf<BrowserTab>()
    private var nextTabId = 1
    private var activeTab: BrowserTab? = null
    private val homeUrl = "https://www.google.com/"
    private var addressWasEdited = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = 0
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.root)
        target = findViewById(R.id.blurTarget)
        webContainer = findViewById(R.id.webContainer)
        topGlass = findViewById(R.id.topGlass)
        bottomGlass = findViewById(R.id.bottomGlass)
        address = findViewById(R.id.etUrl)
        progress = findViewById(R.id.progressBar)
        backTop = findViewById(R.id.btnBack)
        backBottom = findViewById(R.id.btnBackBottom)
        forward = findViewById(R.id.btnForward)

        setupInsets()
        setupGlass()
        setupControls()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val current = activeTab?.view
                if (current?.canGoBack() == true) current.goBack() else if (tabs.size > 1) closeActiveTab() else finish()
            }
        })

        createTab(homeUrl)
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, windowInsets ->
            val bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
            val topParams = topGlass.layoutParams as FrameLayout.LayoutParams
            topParams.topMargin = bars.top + dp(9)
            topGlass.layoutParams = topParams
            val bottomParams = bottomGlass.layoutParams as FrameLayout.LayoutParams
            bottomParams.bottomMargin = maxOf(bars.bottom, ime.bottom) + dp(12)
            bottomGlass.layoutParams = bottomParams
            val progressParams = progress.layoutParams as FrameLayout.LayoutParams
            progressParams.topMargin = bars.top + dp(72)
            progress.layoutParams = progressParams
            windowInsets
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun setupGlass() {
        val radius = dp(22).toFloat()
        topGlass.setupWith(target).setBlurRadius(radius).setOverlayColor(Color.argb(82, 18, 25, 39))
        bottomGlass.setupWith(target).setBlurRadius(radius).setOverlayColor(Color.argb(92, 15, 22, 36))
        val outline = object : ViewOutlineProviderCompat() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(30).toFloat())
            }
        }
        topGlass.outlineProvider = outline
        bottomGlass.outlineProvider = outline
        topGlass.clipToOutline = true
        bottomGlass.clipToOutline = true
    }

    private abstract class ViewOutlineProviderCompat : android.view.ViewOutlineProvider()

    private fun setupControls() {
        backTop.setOnClickListener { goBack() }
        backBottom = findViewById(R.id.btnBackBottom)
        backBottom.setOnClickListener { goBack() }
        forward.setOnClickListener { activeTab?.view?.let { if (it.canGoForward()) it.goForward() } }
        findViewById<ImageButton>(R.id.btnReload).setOnClickListener { activeTab?.view?.reload() }
        findViewById<ImageButton>(R.id.btnTabs).setOnClickListener { showTabs() }
        findViewById<ImageButton>(R.id.btnMore).setOnClickListener { showMoreMenu(it) }
        findViewById<ImageButton>(R.id.btnNewTab).setOnClickListener { createTab(homeUrl) }

        address.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                addressWasEdited = true
                address.post { address.selectAll() }
            } else addressWasEdited = false
        }
        address.setOnEditorActionListener { _, actionId, event ->
            val enter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event?.action == KeyEvent.ACTION_UP
            if (actionId == EditorInfo.IME_ACTION_GO || enter) {
                navigate(address.text.toString())
                address.clearFocus()
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(address.windowToken, 0)
                true
            } else false
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createTab(initialUrl: String) {
        val web = WebView(this)
        web.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        web.setBackgroundColor(Color.rgb(8, 11, 18))
        web.isVerticalScrollBarEnabled = false
        web.isHorizontalScrollBarEnabled = false
        web.overScrollMode = View.OVER_SCROLL_NEVER
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            allowFileAccess = false
            allowContentAccess = false
            if (android.os.Build.VERSION.SDK_INT >= 26) safeBrowsingEnabled = true
        }
        CookieManager.getInstance().setAcceptCookie(true)
        val tab = BrowserTab(nextTabId++, web)
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                progress.visibility = View.VISIBLE
                progress.progress = 0
                if (activeTab === tab && !address.hasFocus()) address.setText(url.orEmpty())
                updateNavigation()
            }
            override fun onPageFinished(view: WebView?, url: String?) {
                if (activeTab === tab && !address.hasFocus()) address.setText(url.orEmpty())
                progress.visibility = View.GONE
                updateNavigation()
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (activeTab === tab) {
                    progress.progress = newProgress
                    progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                }
            }
            override fun onReceivedTitle(view: WebView?, title: String?) {
                tab.title = title?.takeIf { it.isNotBlank() } ?: "Tab ${tab.id}"
            }
        }
        tabs.add(tab)
        webContainer.addView(web)
        activateTab(tab)
        web.loadUrl(initialUrl)
    }

    private fun activateTab(tab: BrowserTab) {
        activeTab = tab
        tabs.forEach { it.view.visibility = if (it === tab) View.VISIBLE else View.GONE }
        address.setText(tab.view.url.orEmpty())
        progress.visibility = View.GONE
        updateNavigation()
    }

    private fun showTabs() {
        if (tabs.isEmpty()) return
        val labels = tabs.mapIndexed { index, tab ->
            val current = if (tab === activeTab) " ✓" else ""
            "${index + 1}. ${tab.title.ifBlank { "Tab ${tab.id}" }}$current\n${tab.view.url.orEmpty()}"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Tab terbuka (${tabs.size})")
            .setItems(labels) { _, which -> activateTab(tabs[which]) }
            .setPositiveButton("Tab baru") { _, _ -> createTab(homeUrl) }
            .setNegativeButton("Tutup tab aktif") { _, _ -> closeActiveTab() }
            .show()
    }

    private fun closeActiveTab() {
        val tab = activeTab ?: return
        if (tabs.size <= 1) {
            tab.view.loadUrl(homeUrl)
            return
        }
        val index = tabs.indexOf(tab)
        tabs.remove(tab)
        webContainer.removeView(tab.view)
        tab.view.stopLoading()
        tab.view.loadUrl("about:blank")
        tab.view.clearHistory()
        tab.view.removeAllViews()
        tab.view.destroy()
        activateTab(tabs[(index - 1).coerceAtLeast(0)])
    }

    private fun showMoreMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add("Beranda").setOnMenuItemClickListener { activeTab?.view?.loadUrl(homeUrl); true }
        popup.menu.add("Bagikan halaman").setOnMenuItemClickListener {
            val url = activeTab?.view?.url.orEmpty()
            if (url.isNotBlank()) {
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, url) }
                startActivity(Intent.createChooser(send, "Bagikan halaman"))
            }
            true
        }
        popup.menu.add("Salin alamat").setOnMenuItemClickListener {
            val url = activeTab?.view?.url.orEmpty()
            if (url.isNotBlank()) {
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("URL", url))
                Toast.makeText(this, "Alamat disalin", Toast.LENGTH_SHORT).show()
            }
            true
        }
        popup.menu.add("Tutup tab aktif").setOnMenuItemClickListener { closeActiveTab(); true }
        popup.show()
    }

    private fun navigate(raw: String) {
        val input = raw.trim()
        if (input.isEmpty()) return
        val destination = when {
            input.startsWith("https://", true) || input.startsWith("http://", true) -> input
            input.contains(' ') || !input.contains('.') -> "https://www.google.com/search?q=${Uri.encode(input)}"
            else -> "https://$input"
        }
        activeTab?.view?.loadUrl(destination)
    }

    private fun goBack() {
        activeTab?.view?.let { if (it.canGoBack()) it.goBack() }
    }

    private fun updateNavigation() {
        val current = activeTab?.view
        backTop.alpha = if (current?.canGoBack() == true) 1f else 0.35f
        backBottom.alpha = backTop.alpha
        forward.alpha = if (current?.canGoForward() == true) 1f else 0.35f
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onDestroy() {
        tabs.forEach { tab ->
            (tab.view.parent as? ViewGroup)?.removeView(tab.view)
            tab.view.stopLoading()
            tab.view.destroy()
        }
        tabs.clear()
        super.onDestroy()
    }
}
