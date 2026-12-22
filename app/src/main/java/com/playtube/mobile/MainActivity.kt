package com.playtube.mobile

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.*
import android.webkit.*
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

class MainActivity : androidx.activity.ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("playtube", MODE_PRIVATE) }
    private var baseUrl: String
        get() = prefs.getString("url", "") ?: ""
        set(value) { prefs.edit().putString("url", value).apply() }

    private lateinit var root: LinearLayout
    private lateinit var toolbar: LinearLayout
    private lateinit var web: WebView
    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var progress: ProgressBar
    private var upload: ValueCallback<Array<Uri>>? = null
    private var customView: View? = null
    private var customCallback: WebChromeClient.CustomViewCallback? = null

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val callback = upload ?: return@registerForActivityResult
        val data = result.data
        val uris = if (result.resultCode == RESULT_OK && data != null) {
            data.clipData?.let { clip -> Array(clip.itemCount) { clip.getItemAt(it).uri } }
                ?: data.data?.let { arrayOf(it) }
        } else null
        callback.onReceiveValue(uris)
        upload = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(16, 17, 20)
        window.navigationBarColor = Color.rgb(16, 17, 20)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(16, 17, 20))
        }
        toolbar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(6), dp(8), dp(6))
            setBackgroundColor(Color.rgb(27, 28, 32))
        }
        val label = TextView(this).apply {
            text = "PlayTube"; textSize = 20f; setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f)
            gravity = Gravity.CENTER_VERTICAL
        }
        toolbar.addView(label)
        toolbar.addView(toolButton("↻") { if (::web.isInitialized) web.reload() })
        toolbar.addView(toolButton("⚙") { showSetup() })
        root.addView(toolbar)
        setContentView(root)
        if (baseUrl.isBlank()) showSetup() else showSite(savedInstanceState)
    }

    private fun toolButton(text: String, action: () -> Unit) = TextView(this).apply {
        this.text = text; textSize = 23f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setPadding(dp(12), 0, dp(12), 0); setOnClickListener { action() }
    }

    private fun showSetup() {
        if (root.childCount > 1) root.removeViews(1, root.childCount - 1)
        toolbar.visibility = View.VISIBLE
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(36), dp(24), dp(24))
        }
        page.addView(TextView(this).apply {
            text = "▶"; textSize = 46f; setTextColor(Color.rgb(255, 23, 68)); gravity = Gravity.CENTER
        }, match())
        page.addView(TextView(this).apply {
            text = "اربط تطبيقك بمنصة PlayTube"; textSize = 21f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(12))
        }, match())
        page.addView(TextView(this).apply {
            text = "أدخل رابط موقع PlayTube المثبّت على الاستضافة. سيعرض التطبيق منصتك الحالية ويدعم تسجيل الدخول ومشاهدة الفيديو ورفع الملفات."
            textSize = 14f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER
        }, match())
        val input = EditText(this).apply {
            hint = "https://example.com"; setSingleLine()
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            inputType = 17; setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(Color.rgb(38, 39, 44)); setText(baseUrl)
        }
        page.addView(input, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(26) })
        page.addView(Button(this).apply {
            text = "حفظ وفتح المنصة"; isAllCaps = false
            setOnClickListener {
                val raw = input.text.toString().trim().trimEnd('/')
                val uri = runCatching { Uri.parse(raw) }.getOrNull()
                if (uri?.scheme != "https" || uri.host.isNullOrBlank() ||
                    uri.userInfo != null || uri.query != null || uri.fragment != null) {
                    input.error = "أدخل رابط HTTPS صحيحًا"; return@setOnClickListener
                }
                baseUrl = raw
                showSite(null)
            }
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(12) })
        page.addView(TextView(this).apply {
            text = "يتطلب خادم PlayTube يعمل عبر HTTPS. التطبيق واجهة Android للخادم ولا يستضيف قاعدة البيانات أو الفيديوهات."
            textSize = 12f; setTextColor(Color.GRAY); gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, 0)
        }, match())
        root.addView(page, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun showSite(saved: Bundle?) {
        if (root.childCount > 1) root.removeViews(1, root.childCount - 1)
        toolbar.visibility = View.VISIBLE
        swipe = SwipeRefreshLayout(this).apply { setColorSchemeColors(Color.rgb(255, 23, 68)) }
        val frame = FrameLayout(this)
        web = WebView(this).apply { setBackgroundColor(Color.rgb(16, 17, 20)) }
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(255, 23, 68))
        }
        frame.addView(web, FrameLayout.LayoutParams(-1, -1))
        frame.addView(progress, FrameLayout.LayoutParams(-1, dp(3), Gravity.TOP))
        swipe.addView(frame)
        swipe.setOnRefreshListener { web.reload() }
        root.addView(swipe, LinearLayout.LayoutParams(-1, 0, 1f))

        web.settings.apply {
            javaScriptEnabled = true; domStorageEnabled = true; databaseEnabled = true
            loadsImagesAutomatically = true; mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            javaScriptCanOpenWindowsAutomatically = false; setSupportMultipleWindows(false)
            allowFileAccess = false; allowContentAccess = true; safeBrowsingEnabled = true
        }
        CookieManager.getInstance().apply { setAcceptCookie(true); setAcceptThirdPartyCookies(web, true) }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                return when (uri.scheme?.lowercase()) {
                    "https" -> false
                    "mailto", "tel", "sms" -> {
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }; true
                    }
                    else -> true
                }
            }
            override fun onPageFinished(view: WebView, url: String) { swipe.isRefreshing = false }
            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel()
                Toast.makeText(this@MainActivity, "شهادة أمان الموقع غير صالحة", Toast.LENGTH_LONG).show()
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, value: Int) {
                progress.progress = value; progress.visibility = if (value >= 100) View.GONE else View.VISIBLE
            }
            override fun onShowFileChooser(view: WebView?, callback: ValueCallback<Array<Uri>>?, params: FileChooserParams?): Boolean {
                upload?.onReceiveValue(null); upload = callback
                return try {
                    val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                        type = "*/*"; addCategory(Intent.CATEGORY_OPENABLE)
                    }
                    picker.launch(intent); true
                } catch (_: Exception) { upload = null; false }
            }
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null || customView != null) { callback?.onCustomViewHidden(); return }
                customView = view; customCallback = callback
                (window.decorView as FrameLayout).addView(view, FrameLayout.LayoutParams(-1, -1))
                toolbar.visibility = View.GONE
                window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            }
            override fun onHideCustomView() { exitFullscreen() }
        }
        web.setDownloadListener { url, agent, disposition, mime, _ ->
            runCatching {
                val name = URLUtil.guessFileName(url, disposition, mime)
                val request = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mime); addRequestHeader("User-Agent", agent)
                    CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
                    setTitle(name)
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                }
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                Toast.makeText(this, "بدأ التنزيل", Toast.LENGTH_SHORT).show()
            }.onFailure { Toast.makeText(this, "تعذر بدء التنزيل", Toast.LENGTH_SHORT).show() }
        }
        val restored = saved?.let { web.restoreState(it) }
        if (restored == null) web.loadUrl(baseUrl)
    }

    private fun exitFullscreen() {
        val view = customView ?: return
        (window.decorView as FrameLayout).removeView(view)
        customView = null; customCallback?.onCustomViewHidden(); customCallback = null
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
        toolbar.visibility = View.VISIBLE
    }

    override fun onSaveInstanceState(out: Bundle) {
        if (::web.isInitialized) web.saveState(out)
        super.onSaveInstanceState(out)
    }
    @Deprecated("Deprecated")
    override fun onBackPressed() {
        when {
            customView != null -> exitFullscreen()
            ::web.isInitialized && web.canGoBack() -> web.goBack()
            baseUrl.isNotBlank() && ::web.isInitialized -> web.loadUrl(baseUrl)
            else -> super.onBackPressed()
        }
    }
    override fun onDestroy() {
        if (::web.isInitialized) { upload?.onReceiveValue(null); web.stopLoading(); web.destroy() }
        super.onDestroy()
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun match() = LinearLayout.LayoutParams(-1, -2)
}
