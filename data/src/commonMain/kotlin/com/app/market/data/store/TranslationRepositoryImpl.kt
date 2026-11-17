package com.app.market.data.store

import com.app.market.data.local.PreferencesDataSource
import com.app.market.data.local.preferences.TranslationPreferenceKeys
import com.app.market.domain.model.translation.TranslationProvider
import com.app.market.domain.repository.TranslationRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * 详情页翻译实现：
 * - Google：translate.googleapis.com 免密钥端点
 * - 微软：edge 免费鉴权换 token 后走 cognitive translator v3
 * - AI：任意 OpenAI 兼容 /chat/completions 端点
 * 长文本按段落切块逐段翻译后再拼回去（接口对单次长度有限制）。
 */
internal class TranslationRepositoryImpl(
    private val preferences: PreferencesDataSource,
    private val scope: CoroutineScope,
    private val json: Json,
    private val http: () -> HttpClient,
) : TranslationRepository {

    private val _provider = MutableStateFlow(TranslationProvider.GOOGLE)
    override val provider: StateFlow<TranslationProvider> = _provider.asStateFlow()
    private val _aiBaseUrl = MutableStateFlow("")
    override val aiBaseUrl: StateFlow<String> = _aiBaseUrl.asStateFlow()
    private val _aiApiKey = MutableStateFlow("")
    override val aiApiKey: StateFlow<String> = _aiApiKey.asStateFlow()
    private val _aiModel = MutableStateFlow("")
    override val aiModel: StateFlow<String> = _aiModel.asStateFlow()

    init {
        scope.launch {
            runCatching { preferences.observe(TranslationPreferenceKeys.Provider).collect { _provider.value = TranslationProvider.parse(it) } }
        }
        scope.launch {
            runCatching { preferences.observe(TranslationPreferenceKeys.AiBaseUrl).collect { _aiBaseUrl.value = it.orEmpty() } }
        }
        scope.launch {
            runCatching { preferences.observe(TranslationPreferenceKeys.AiApiKey).collect { _aiApiKey.value = it.orEmpty() } }
        }
        scope.launch {
            runCatching { preferences.observe(TranslationPreferenceKeys.AiModel).collect { _aiModel.value = it.orEmpty() } }
        }
    }

    override suspend fun setProvider(provider: TranslationProvider) {
        _provider.value = provider
        preferences.put(TranslationPreferenceKeys.Provider, provider.name)
    }

    override suspend fun setAiBaseUrl(value: String) {
        _aiBaseUrl.value = value
        preferences.put(TranslationPreferenceKeys.AiBaseUrl, value)
    }

    override suspend fun setAiApiKey(value: String) {
        _aiApiKey.value = value
        preferences.put(TranslationPreferenceKeys.AiApiKey, value)
    }

    override suspend fun setAiModel(value: String) {
        _aiModel.value = value
        preferences.put(TranslationPreferenceKeys.AiModel, value)
    }

    override suspend fun translate(text: String): String {
        val content = text.trim()
        if (content.isEmpty()) return ""
        val engine = _provider.value
        val chunks = chunk(content, MAX_CHUNK_CHARS)
        val parts = mutableListOf<String>()
        for (chunkText in chunks) {
            parts += when (engine) {
                TranslationProvider.GOOGLE -> google(chunkText)
                TranslationProvider.MICROSOFT -> microsoft(chunkText)
                TranslationProvider.AI -> ai(chunkText)
            }
        }
        return parts.joinToString("\n").trim()
    }

    private suspend fun google(text: String): String {
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$GOOGLE_TARGET&dt=t&q=" +
                text.encodeURLParameter()
        val body = http().get(url) { header(HttpHeaders.UserAgent, USER_AGENT) }.bodyAsText()
        val segments = runCatching { json.parseToJsonElement(body).jsonArray[0].jsonArray }.getOrNull()
            ?: error("Google翻译返回异常：" + body.take(120))
        val out = buildString {
            segments.forEach { seg ->
                runCatching { append(seg.jsonArray[0].jsonPrimitive.content) }
            }
        }
        return out.trim().ifBlank { error("Google翻译没有返回内容") }
    }

    private suspend fun microsoft(text: String): String {
        val token = http().get("https://edge.microsoft.com/translate/auth") {
            header(HttpHeaders.UserAgent, USER_AGENT)
        }.bodyAsText().trim()
        if (token.isBlank()) error("微软翻译鉴权失败")
        val payload = buildJsonArray { add(buildJsonObject { put("Text", text) }) }.toString()
        val body = http().post(
            "https://api-edge.cognitive.microsofttranslator.com/translate?api-version=3.0&to=$MS_TARGET",
        ) {
            header(HttpHeaders.Authorization, "Bearer $token")
            header(HttpHeaders.UserAgent, USER_AGENT)
            contentType(ContentType.Application.Json)
            setBody(payload)
        }.bodyAsText()
        val root = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull()
            ?: error("微软翻译返回异常：" + body.take(120))
        val out = runCatching {
            root.first().jsonObject["translations"]!!.jsonArray.first().jsonObject["text"]!!.jsonPrimitive.content
        }.getOrNull()
        return out?.trim().orEmpty().ifBlank { error("微软翻译没有返回内容：" + body.take(120)) }
    }

    private suspend fun ai(text: String): String {
        val base = _aiBaseUrl.value.trim().trimEnd('/')
        if (base.isEmpty()) error("请先在设置-通用-翻译里填写 AI 接口地址")
        val model = _aiModel.value.trim().ifEmpty { DEFAULT_AI_MODEL }
        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val key = _aiApiKey.value.trim()
        val payload = buildJsonObject {
            put("model", model)
            put("temperature", 0.2)
            put(
                "messages",
                buildJsonArray {
                    add(buildJsonObject {
                        put("role", "system")
                        put("content", "你是专业的软件介绍翻译引擎。把用户给出的内容翻译成简体中文，" +
                                "保留 Markdown 结构、代码块和链接地址，不要解释、不要添加任何前后缀。")
                    })
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", text)
                    })
                },
            )
        }.toString()
        val body = http().post(endpoint) {
            contentType(ContentType.Application.Json)
            if (key.isNotEmpty()) header(HttpHeaders.Authorization, "Bearer $key")
            setBody(payload)
        }.bodyAsText()
        val out = runCatching {
            json.parseToJsonElement(body).jsonObject["choices"]!!.jsonArray
                .first().jsonObject["message"]!!.jsonObject["content"]!!.jsonPrimitive.content
        }.getOrNull()
        return out?.trim().orEmpty().ifBlank { error("AI翻译失败：" + body.take(160)) }
    }

    /** 按段落切块，尽量不把一段话劈开。 */
    private fun chunk(text: String, limit: Int): List<String> {
        if (text.length <= limit) return listOf(text)
        val out = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(start + limit, text.length)
            if (end < text.length) {
                val nl = text.lastIndexOf('\n', end)
                if (nl > start + limit / 2) end = nl
            }
            out += text.substring(start, end)
            start = end
        }
        return out
    }

    private companion object {
        const val GOOGLE_TARGET = "zh-CN"
        const val MS_TARGET = "zh-Hans"
        const val DEFAULT_AI_MODEL = "gpt-4o-mini"
        const val MAX_CHUNK_CHARS = 3000
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 15) AppMarket"
    }
}
