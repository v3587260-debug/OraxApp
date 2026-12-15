package com.example.oraxapp

import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.net.InetSocketAddress
import java.net.Proxy
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private val proxyHost = "p.webshare.io"
    private val proxyPort = 80
    private val proxyUser = "venqtryg-rotate"
    private val proxyPass = "n88ng6e4fkvx"

    private lateinit var etUrl: EditText
    private lateinit var etTabCount: EditText
    private lateinit var btnCreateTabs: Button
    private lateinit var btnToggleAuto: Button
    private lateinit var btnVpnSettings: Button
    private lateinit var tvVpnStatus: TextView
    private lateinit var tvStats: TextView
    private lateinit var tabBar: LinearLayout
    private lateinit var webViewContainer: LinearLayout

    private val webViews = mutableListOf<WebView>()
    private val tabButtons = mutableListOf<Button>()
    private var activeTabIndex = 0
    private var isAutoRunning = false
    private var totalViews = 0
    private var totalScrolls = 0

    private val handler = Handler(Looper.getMainLooper())

    private val autoRunnable = object : Runnable {
        override fun run() {
            if (!isAutoRunning) return

            if (webViews.isNotEmpty()) {
                val action = Random.nextInt(1, 10)
                val currentWv = webViews[activeTabIndex]

                when {
                    action <= 6 -> {
                        val scrollByY = Random.nextInt(250, 750)
                        currentWv.scrollBy(0, scrollByY)
                        totalScrolls++
                        updateStatsText()
                    }
                    action <= 8 -> {
                        if (webViews.size > 1) {
                            val nextIndex = (activeTabIndex + 1) % webViews.size
                            switchToTab(nextIndex)
                        } else {
                            currentWv.reload()
                            totalViews++
                            updateStatsText()
                        }
                    }
                    else -> {
                        currentWv.reload()
                        totalViews++
                        updateStatsText()
                    }
                }
            }

            val delayMs = Random.nextLong(3000, 7000)
            handler.postDelayed(this, delayMs)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val configManager = NetworkConfigManager()

        val testProxy = ProxyProfile(
            label = "Webshare-Proxy",
            host = proxyHost,
            port = proxyPort,
            type = Proxy.Type.HTTP
        )

        // नेटवर्क कॉल को बैकग्राउंड थ्रेड में चलाएँ, UI थ्रेड पर नहीं
        Thread {
            val directResult = configManager.checkPublicIp(profile = null)
            val proxyResult = configManager.checkPublicIp(profile = testProxy)
            // यहाँ UI/Log में directResult और proxyResult दिखाएँ
        }.start()

        val outerScroll = ScrollView(this).apply {
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 40)
        }

        // VPN Status + Settings Button
        tvVpnStatus = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, 8)
        }
        root.addView(tvVpnStatus)

        btnVpnSettings = Button(this).apply {
            text = "VPN Connect / Settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
            }
        }
        root.addView(btnVpnSettings)

        // URL Input (एक बार डालें)
        etUrl = EditText(this).apply {
            hint = "यहाँ एक लिंक पेस्ट करें (https://...)"
            setText("https://")
            setSelection(text.length)
            setPadding(16, 16, 16, 16)
        }
        root.addView(etUrl)

        // Custom Tab Count Input (खुद से नंबर लिखें)
        etTabCount = EditText(this).apply {
            hint = "कितने टैब चाहिए? (उदा. 3 या 5)"
            setText("3")
            inputType = InputType.TYPE_CLASS_NUMBER
            setPadding(16, 16, 16, 16)
        }
        root.addView(etTabCount)

        // Create Tabs Button
        btnCreateTabs = Button(this).apply {
            text = "Open in Tabs"
            setOnClickListener { setupTabsFromInputs() }
        }
        root.addView(btnCreateTabs)

        // Auto Toggle Button
        btnToggleAuto = Button(this).apply {
            text = "START AUTO"
            setOnClickListener { toggleAuto() }
        }
        root.addView(btnToggleAuto)

        // Stats
        tvStats = TextView(this).apply {
            textSize = 14f
            setPadding(0, 12, 0, 12)
        }
        root.addView(tvStats)

        // Tab Bar (HorizontalScrollView ताकि ज़्यादा टैब भी आसानी से दिखें)
        val hScroll = HorizontalScrollView(this)
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        hScroll.addView(tabBar)
        root.addView(hScroll)

        // WebView Area (स्क्रॉल करने लायक ऊँचाई के साथ)
        webViewContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
        }
        root.addView(webViewContainer)

        outerScroll.addView(root)
        setContentView(outerScroll)

        updateVpnStatus()
        updateStatsText()
        setupTabsFromInputs(showToast = false)
    }

    override fun onResume() {
        super.onResume()
        updateVpnStatus()
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun buildProxyHttpClient(
        host: String = proxyHost,
        port: Int = proxyPort,
        username: String = proxyUser,
        password: String = proxyPass
    ): OkHttpClient {
        val proxyAuthenticator = object : Authenticator {
            override fun authenticate(route: Route?, response: Response): Request? {
                if (response.request.header("Proxy-Authorization") != null) {
                    return null
                }
                val credential = Credentials.basic(username, password)
                return response.request.newBuilder()
                    .header("Proxy-Authorization", credential)
                    .build()
            }
        }

        return OkHttpClient.Builder()
            .proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port)))
            .proxyAuthenticator(proxyAuthenticator)
            .build()
    }

    private fun attachProxyToWebView(
        webView: WebView,
        host: String = proxyHost,
        port: Int = proxyPort,
        username: String = proxyUser,
        password: String = proxyPass
    ) {
        val proxyHttpClient: OkHttpClient = buildProxyHttpClient(host, port, username, password)

        webView.webViewClient = object : ProxyInterceptWebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                if (!request.url.scheme.equals("http", ignoreCase = true) &&
                    !request.url.scheme.equals("https", ignoreCase = true)
                ) {
                    return super.shouldInterceptRequest(view, request)
                }

                // Only intercept GET requests safely without losing POST bodies
                if (!request.method.equals("GET", ignoreCase = true)) {
                    return super.shouldInterceptRequest(view, request)
                }

                return try {
                    val requestBuilder = Request.Builder().url(request.url.toString())
                    request.requestHeaders?.forEach { (key, value) ->
                        requestBuilder.addHeader(key, value)
                    }

                    val response = proxyHttpClient.newCall(requestBuilder.build()).execute()
                    val body = response.body ?: return null

                    val contentTypeHeader = response.header("Content-Type") ?: "text/html; charset=utf-8"
                    val mimeType = contentTypeHeader.substringBefore(";").trim()
                    val charset = contentTypeHeader
                        .substringAfter("charset=", missingDelimiterValue = "UTF-8")
                        .substringBefore(";")
                        .trim()

                    val responseHeaders = mutableMapOf<String, String>()
                    for (name in response.headers.names()) {
                        response.header(name)?.let { responseHeaders[name] = it }
                    }

                    WebResourceResponse(
                        mimeType,
                        charset,
                        response.code,
                        response.message.ifEmpty { "OK" },
                        responseHeaders,
                        body.byteStream()
                    )
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    private open class ProxyInterceptWebViewClient : WebViewClient()

    private fun setupTabsFromInputs(showToast: Boolean = true) {
        val url = normalizeUrl(etUrl.text.toString())
        if (url.isEmpty() || url == "https://") {
            if (showToast) {
                Toast.makeText(this, "कृपया सही लिंक डालें", Toast.LENGTH_SHORT).show()
            }
            return
        }

        val count = etTabCount.text.toString().toIntOrNull()?.coerceIn(1, 30) ?: 3
        etTabCount.setText(count.toString())

        stopAuto()
        webViews.clear()
        tabButtons.clear()
        tabBar.removeAllViews()
        webViewContainer.removeAllViews()

        val wvHeight = (520 * resources.displayMetrics.density).toInt()

        for (i in 0 until count) {
            val btn = Button(this).apply {
                text = "TAB ${i + 1}"
                textSize = 12f
                setOnClickListener { switchToTab(i) }
            }
            tabButtons.add(btn)
            tabBar.addView(btn)

            val wv = WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                attachProxyToWebView(this)
                webChromeClient = WebChromeClient()
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    wvHeight
                )
                visibility = if (i == 0) View.VISIBLE else View.GONE
                loadUrl(url)
            }
            webViews.add(wv)
            webViewContainer.addView(wv)
        }

        activeTabIndex = 0
        highlightActiveTab()
        totalViews += count
        updateStatsText()

        if (showToast) {
            Toast.makeText(this, "$count टैब तैयार हैं", Toast.LENGTH_SHORT).show()
        }
    }

    private fun switchToTab(index: Int) {
        if (index !in webViews.indices) return
        activeTabIndex = index
        for (i in webViews.indices) {
            webViews[i].visibility = if (i == index) View.VISIBLE else View.GONE
        }
        highlightActiveTab()
    }

    private fun highlightActiveTab() {
        for (i in tabButtons.indices) {
            if (i == activeTabIndex) {
                tabButtons[i].setBackgroundColor(Color.parseColor("#1E88E5"))
                tabButtons[i].setTextColor(Color.WHITE)
            } else {
                tabButtons[i].setBackgroundColor(Color.LTGRAY)
                tabButtons[i].setTextColor(Color.BLACK)
            }
        }
    }

    private fun toggleAuto() {
        if (isAutoRunning) {
            stopAuto()
        } else {
            if (webViews.isEmpty()) {
                setupTabsFromInputs(showToast = false)
            }
            if (webViews.isEmpty()) return
            isAutoRunning = true
            btnToggleAuto.text = "STOP AUTO"
            handler.postDelayed(autoRunnable, 2000)
            Toast.makeText(this, "Auto चालू हो गया", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopAuto() {
        isAutoRunning = false
        btnToggleAuto.text = "START AUTO"
        handler.removeCallbacks(autoRunnable)
    }

    private fun updateStatsText() {
        tvStats.text = "Tabs: ${webViews.size} | Views: $totalViews | Scrolls: $totalScrolls"
    }

    private fun updateVpnStatus() {
        val cm = getSystemService(ConnectivityManager::class.java)
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        tvVpnStatus.text = if (isVpn) {
            "VPN Status: Connected"
        } else {
            "VPN Status: Disconnected (नीचे बटन से VPN खोलें)"
        }
    }

    override fun onDestroy() {
        stopAuto()
        super.onDestroy()
    }
}
