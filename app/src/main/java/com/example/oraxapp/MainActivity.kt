package com.example.oraxapp

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.database.FirebaseDatabase
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var etUrl: EditText
    private lateinit var btnGo: Button
    private lateinit var btnNewTab: Button
    private lateinit var btnToggleAuto: Button
    private lateinit var tabBar: LinearLayout
    private lateinit var webContainer: FrameLayout
    private lateinit var tvStats: TextView

    private val webViews = mutableListOf<WebView>()
    private var activeTabIndex = 0
    private var isAutomationRunning = false

    private var pageViewsCount = 0
    private var scrollCount = 0
    private val handler = Handler(Looper.getMainLooper())

    private val userAgents = listOf(
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36",
        "Mozilla/5.0 (Linux; Android 13; SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/123.0.0.0 Mobile Safari/537.36",
        "Mozilla/5.0 (Linux; Android 12; Redmi Note 11) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36",
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etUrl = findViewById(R.id.etUrl)
        btnGo = findViewById(R.id.btnGo)
        btnNewTab = findViewById(R.id.btnNewTab)
        btnToggleAuto = findViewById(R.id.btnToggleAuto)
        tabBar = findViewById(R.id.tabBar)
        webContainer = findViewById(R.id.webContainer)
        tvStats = findViewById(R.id.tvStats)

        createNewTab("https://www.google.com")

        btnGo.setOnClickListener {
            var url = etUrl.text.toString().trim()
            if (url.isNotEmpty()) {
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    url = "https://$url"
                }
                getCurrentWebView()?.loadUrl(url)
            }
        }

        btnNewTab.setOnClickListener {
            createNewTab("https://www.google.com")
        }

        btnToggleAuto.setOnClickListener {
            isAutomationRunning = !isAutomationRunning
            if (isAutomationRunning) {
                btnToggleAuto.text = "Stop Auto"
                btnToggleAuto.setBackgroundColor(Color.RED)
                startHumanAutomation()
                Toast.makeText(this, "Automation शुरू हो गया", Toast.LENGTH_SHORT).show()
            } else {
                btnToggleAuto.text = "Start Auto"
                btnToggleAuto.setBackgroundColor(Color.DKGRAY)
                handler.removeCallbacksAndMessages(null)
                Toast.makeText(this, "Automation बंद", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createNewTab(initialUrl: String) {
        val webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.setSupportMultipleWindows(false)
            settings.userAgentString = userAgents.random()

            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (view == getCurrentWebView()) {
                        etUrl.setText(url)
                    }
                    pageViewsCount++
                    updateStatsAndSync()
                    injectStealthAndPopupBlocker(view)
                }
            }
        }

        webViews.add(webView)
        webContainer.addView(webView)
        switchToTab(webViews.size - 1)
        webView.loadUrl(initialUrl)
    }

    private fun switchToTab(index: Int) {
        if (index !in webViews.indices) return
        activeTabIndex = index

        for (i in webViews.indices) {
            webViews[i].visibility = if (i == index) View.VISIBLE else View.GONE
        }
        etUrl.setText(webViews[index].url ?: "")
        refreshTabBar()
        updateStatsAndSync()
    }

    private fun refreshTabBar() {
        tabBar.removeAllViews()
        for (i in webViews.indices) {
            val tabBtn = Button(this).apply {
                text = "Tab ${i + 1}"
                textSize = 11f
                setTextColor(Color.WHITE)
                setBackgroundColor(if (i == activeTabIndex) Color.parseColor("#00796B") else Color.parseColor("#333333"))
                setOnClickListener { switchToTab(i) }
            }
            tabBar.addView(tabBtn)
        }
    }

    private fun getCurrentWebView(): WebView? {
        return webViews.getOrNull(activeTabIndex)
    }

    private fun injectStealthAndPopupBlocker(webView: WebView?) {
        val js = """
            (function() {
                Object.defineProperty(navigator, 'webdriver', { get: () => undefined });
                let popups = document.querySelectorAll('[class*="popup"], [class*="modal"], [id*="cookie"], [class*="banner"]');
                popups.forEach(p => p.style.display = 'none');
            })();
        """.trimIndent()
        webView?.evaluateJavascript(js, null)
    }

    private fun startHumanAutomation() {
        if (!isAutomationRunning) return

        val humanDelay = Random.nextLong(3000, 8000)
        handler.postDelayed({
            if (!isAutomationRunning) return@postDelayed

            val currentWeb = getCurrentWebView()
            val action = Random.nextInt(1, 10)

            when {
                action <= 6 -> {
                    val scrollY = Random.nextInt(250, 700)
                    currentWeb?.evaluateJavascript("window.scrollBy({top: $scrollY, behavior: 'smooth'});", null)
                    scrollCount++
                    updateStatsAndSync()
                }
                action <= 8 -> {
                    if (webViews.size > 1) {
                        val nextTab = (activeTabIndex + 1) % webViews.size
                        switchToTab(nextTab)
                    }
                }
                else -> {
                    currentWeb?.reload()
                }
            }

            startHumanAutomation()
        }, humanDelay)
    }

    private fun updateStatsAndSync() {
        tvStats.text = "Tabs: ${webViews.size} | Views: $pageViewsCount | Scrolls: $scrollCount"

        val dbRef = FirebaseDatabase.getInstance().getReference("session_stats")
        val data = mapOf(
            "active_tabs" to webViews.size,
            "total_views" to pageViewsCount,
            "total_scrolls" to scrollCount,
            "last_updated" to System.currentTimeMillis()
        )
        dbRef.setValue(data)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
