package com.example.oraxapp

import java.net.Authenticator
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.random.Random

data class ProxyProfile(
    val label: String,
    val host: String,
    val port: Int,
    val type: Proxy.Type = Proxy.Type.HTTP,
    val username: String? = null,
    val password: String? = null
)

class NetworkConfigManager {

    private val authLock = Any()

    private val sampleUserAgents = listOf(
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
        "Mozilla/5.0 (Linux; Android 13; SM-G991B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36",
        "Mozilla/5.0 (Linux; Android 14; OnePlus 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    )

    fun pickRandomUserAgent(): String {
        val index = Random.nextInt(sampleUserAgents.size)
        return sampleUserAgents[index]
    }

    fun buildProxy(profile: ProxyProfile): Proxy {
        val address = InetSocketAddress(profile.host, profile.port)
        return Proxy(profile.type, address)
    }

    fun applyProxyAuthIfNeeded(profile: ProxyProfile) {
        synchronized(authLock) {
            if (!profile.username.isNullOrBlank() && !profile.password.isNullOrBlank()) {
                Authenticator.setDefault(object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication {
                        return PasswordAuthentication(
                            profile.username,
                            profile.password.toCharArray()
                        )
                    }
                })
            }
        }
    }

    fun checkPublicIp(profile: ProxyProfile? = null): String {
        val targetUrl = URL("https://api.ipify.org?format=text")
        val connection = if (profile != null) {
            applyProxyAuthIfNeeded(profile)
            targetUrl.openConnection(buildProxy(profile)) as HttpsURLConnection
        } else {
            targetUrl.openConnection() as HttpsURLConnection
        }

        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("User-Agent", pickRandomUserAgent())

            val code = connection.responseCode
            if (code == HttpsURLConnection.HTTP_OK) {
                val ipText = connection.inputStream.bufferedReader().use { it.readText().trim() }
                "Success ($code) | Detected IP: $ipText"
            } else {
                "Failed with HTTP code: $code"
            }
        } catch (ex: Exception) {
            "Error: ${ex.message ?: "Connection failed"}"
        } finally {
            connection.disconnect()
        }
    }
}
