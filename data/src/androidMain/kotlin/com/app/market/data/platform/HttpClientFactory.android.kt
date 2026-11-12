package com.app.market.data.platform

import com.app.market.domain.repository.ProxyMode
import com.app.market.domain.repository.ProxySettingsRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

/**
 * 动态代理选择器：每次请求按「目标 host → 来源」反查，再按白/黑名单决定是否走代理。
 * 改设置立即生效，无需重建客户端；未启用/地址非法/未命中来源一律直连。
 *
 * API 请求与 APK 下载共用同一套规则 —— 下载链路（[com.app.market.data.install.network.InstallHttpClient）
 * 曾经漏配，开了代理搜索/检查更新都正常，唯独下载直连失败。
 */
fun marketProxySelector(proxy: ProxySettingsRepository): ProxySelector = object : ProxySelector() {
    override fun select(uri: URI): List<Proxy> {
        if (!proxy.enabled.value) return listOf(Proxy.NO_PROXY)
        val host = proxy.host.value.trim()
        val port = proxy.port.value.trim().toIntOrNull()
        if (host.isBlank() || port == null || port !in 1..65535) return listOf(Proxy.NO_PROXY)
        val source = ProxyHosts.sourceOf(uri.host) ?: return listOf(Proxy.NO_PROXY)
        // 白/黑名单各存一份：白名单命中才走代理，黑名单命中才直连
        val shouldProxy = when (proxy.mode.value) {
            ProxyMode.WHITELIST -> source in proxy.whitelist.value
            ProxyMode.BLACKLIST -> source !in proxy.blacklist.value
        }
        if (!shouldProxy) return listOf(Proxy.NO_PROXY)
        val type = when (proxy.type.value.lowercase()) {
            "socks" -> Proxy.Type.SOCKS
            else -> Proxy.Type.HTTP
        }
        return listOf(Proxy(type, InetSocketAddress.createUnresolved(host, port)))
    }

    override fun connectFailed(uri: URI, sa: SocketAddress, ioe: java.io.IOException) = Unit
}

/** Android uses the platform TLS stack required by vendor risk control. */
fun createAndroidHttpClient(proxy: ProxySettingsRepository): HttpClient = HttpClient(OkHttp) {
    installSharedHttp()
    engine {
        config {
            proxySelector(marketProxySelector(proxy))
        }
    }
}