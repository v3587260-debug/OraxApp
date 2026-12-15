package com.example.oraxapp

import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.provider.Settings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var etUrl: EditText
    private lateinit var spTabCount: Spinner
    private lateinit var btnOpenTabs: Button
    private lateinit var btnVpnSettings: Button
    private lateinit var tvVpnStatus: TextView
    private lateinit var tabsContainer: LinearLayout
    private val webViews = mutableListOf<WebView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }

        // 1. लिंक डालने का बॉक्स (एक बार डालें)
        etUrl = EditText(this).apply {
            hint = "https://example.com"
            setText("https://")
            setSelection(text.length)
        }
        rootLayout.addView(etUrl)

        // 2. कितने टैब खोलने हैं (1 से 8)
        val tabCounts = (1..8).map { "$it Tabs" }
        spTabCount = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                tabCounts
            )
            setSelection(2) // डिफ़ॉल्ट 3 Tabs
        }
        rootLayout.addView(spTabCount)

        // 3. लिंक से उतने टैब खोलने का बटन
        btnOpenTabs = Button(this).apply {
            text = "Open in Selected Tabs"
            setOnClickListener { openUrlInSelectedTabs() }
        }
        rootLayout.addView(btnOpenTabs)

        // 4. VPN सेक्शन (Android VPN स्थिति + सिस्टम VPN सेटिंग शॉर्टकट)
        tvVpnStatus = TextView(this).apply {
            setPadding(0, 16, 0, 8)
        }
        rootLayout.addView(tvVpnStatus)

        btnVpnSettings = Button(this).apply {
            text = "Open VPN Settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
            }
        }
        rootLayout.addView(btnVpnSettings)

        // 5. टैब्स दिखने का एरिया
        tabsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 16, 0, 0)
        }
        rootLayout.addView(tabsContainer)

        setContentView(rootLayout)
        updateVpnStatus()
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

    private fun openUrlInSelectedTabs() {
        val targetUrl = normalizeUrl(etUrl.text.toString())
        if (targetUrl.isEmpty() || targetUrl == "https://") {
            Toast.makeText(this, "सही लिंक डालें", Toast.LENGTH_SHORT).show()
            return
        }

        val selectedCount = spTabCount.selectedItemPosition + 1
        tabsContainer.removeAllViews()
        webViews.clear()

        val tabHeightPx = (220 * resources.displayMetrics.density).toInt()

        for (i in 1..selectedCount) {
            val label = TextView(this).apply {
                text = "Tab $i: $targetUrl"
                setPadding(0, 12, 0, 4)
            }
            val webView = WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = WebViewClient()
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    tabHeightPx
                )
                loadUrl(targetUrl)
            }
            tabsContainer.addView(label)
            tabsContainer.addView(webView)
            webViews.add(webView)
        }

        Toast.makeText(this, "$selectedCount टैब में लिंक खुल रहा है", Toast.LENGTH_SHORT).show()
    }

    private fun updateVpnStatus() {
        val cm = getSystemService(ConnectivityManager::class.java)
        val activeNetwork = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(activeNetwork)
        val isVpnActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

        tvVpnStatus.text = if (isVpnActive) {
            "VPN Status: Connected (Active)"
        } else {
            "VPN Status: Not Connected — नीचे बटन से VPN चालू करें"
        }
    }
}
