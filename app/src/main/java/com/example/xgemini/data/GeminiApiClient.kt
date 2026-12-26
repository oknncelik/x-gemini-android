package com.example.xgemini.data

import com.example.xgemini.model.Post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

class GeminiApiClient(
    private val apiKeyProvider: ApiKeyProvider
) : GeminiRepository {

    override fun hasLiveApiKey(): Boolean = apiKeyProvider.hasApiKey()

    override suspend fun askGemini(
        question: String,
        postContext: Post?,
        previousInteractionId: String?
    ): GeminiResult = withContext(Dispatchers.IO) {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty()) {
            return@withContext GeminiResult.Error("Lütfen bir soru yazın.")
        }

        val apiKey = apiKeyProvider.getApiKey().trim()
        if (apiKey.isEmpty()) {
            delay(450L)
            return@withContext GeminiResult.Success(
                text = buildDemoReply(cleanQuestion, postContext),
                interactionId = null,
                isDemoMode = true
            )
        }

        val prompt = buildPromptWithPostContext(cleanQuestion, postContext)
        val systemInstruction = if (postContext != null) {
            POST_CONTEXT_SYSTEM_INSTRUCTION
        } else {
            GENERAL_SYSTEM_INSTRUCTION
        }
        val payload = buildRequestJson(
            input = prompt,
            systemInstruction = systemInstruction,
            previousInteractionId = previousInteractionId
        )

        var connection: HttpURLConnection? = null
        try {
            val url = URL(INTERACTIONS_ENDPOINT)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            connection.outputStream.use { output ->
                output.write(payload.toByteArray(Charsets.UTF_8))
                output.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                val parsed = parseInteractionResponse(responseBody)
                if (parsed.outputText.isBlank()) {
                    return@withContext GeminiResult.Error(
                        "Gemini boş bir yanıt döndürdü. Lütfen tekrar deneyin."
                    )
                }
                return@withContext GeminiResult.Success(
                    text = parsed.outputText,
                    interactionId = parsed.id,
                    isDemoMode = false
                )
            }

            return@withContext GeminiResult.Error(mapHttpError(code, responseBody))
        } catch (_: SocketTimeoutException) {
            GeminiResult.Error("İstek zaman aşımına uğradı. İnternet bağlantınızı kontrol edip tekrar deneyin.")
        } catch (_: UnknownHostException) {
            GeminiResult.Error("Gemini sunucusuna ulaşılamadı. İnternet bağlantınızı kontrol edin.")
        } catch (e: IOException) {
            GeminiResult.Error("Ağ hatası oluştu: ${e.localizedMessage ?: "Bilinmeyen bağlantı hatası"}")
        } catch (e: Exception) {
            GeminiResult.Error("Yanıt işlenirken beklenmeyen bir hata oluştu: ${e.localizedMessage ?: "Hata"}")
        } finally {
            connection?.disconnect()
        }
    }

    override suspend fun verifyApiKey(apiKey: String): GeminiVerificationResult =
        withContext(Dispatchers.IO) {
            val trimmedKey = apiKey.trim()
            if (trimmedKey.isEmpty()) {
                return@withContext GeminiVerificationResult.Error("Lütfen bir Gemini API anahtarı girin.")
            }

            val payload = buildVerificationRequestJson()
            var connection: HttpURLConnection? = null
            try {
                val url = URL(INTERACTIONS_ENDPOINT)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("x-goog-api-key", trimmedKey)
                }

                connection.outputStream.use { output ->
                    output.write(payload.toByteArray(Charsets.UTF_8))
                    output.flush()
                }

                val code = connection.responseCode
                val stream = if (code in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val responseBody =
                    stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

                if (code in 200..299) {
                    val parsed = runCatching { parseInteractionResponse(responseBody) }.getOrNull()
                    if (parsed != null && (!parsed.id.isNullOrBlank() || parsed.outputText.isNotBlank())) {
                        return@withContext GeminiVerificationResult.Success(MODEL_ID)
                    }
                    return@withContext GeminiVerificationResult.Error(
                        "Doğrulama yanıtı beklenmedik biçimde döndü. Lütfen tekrar deneyin."
                    )
                }

                GeminiVerificationResult.Error(mapHttpError(code, responseBody))
            } catch (_: SocketTimeoutException) {
                GeminiVerificationResult.Error("Doğrulama zaman aşımına uğradı. İnternet bağlantınızı kontrol edin.")
            } catch (_: UnknownHostException) {
                GeminiVerificationResult.Error("Gemini sunucusuna ulaşılamadı. İnternet bağlantınızı kontrol edin.")
            } catch (e: IOException) {
                GeminiVerificationResult.Error("Doğrulama bağlantı hatası: ${e.localizedMessage ?: "Ağ hatası"}")
            } catch (e: Exception) {
                GeminiVerificationResult.Error("Doğrulama sırasında hata oluştu: ${e.localizedMessage ?: "Hata"}")
            } finally {
                connection?.disconnect()
            }
        }

    private fun mapHttpError(statusCode: Int, responseBody: String): String {
        val serverMessage = runCatching {
            val obj = JSONObject(responseBody)
            obj.optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")

        return when (statusCode) {
            400 -> "Geçersiz istek (400). ${serverMessage.ifBlank { "Lütfen mesajınızı veya API anahtarınızı kontrol edin." }}"
            401, 403 -> "API anahtarı doğrulanamadı ($statusCode). Lütfen geçerli bir Gemini API anahtarı girin."
            429 -> "İstek sınırı aşıldı (429). Biraz bekleyip tekrar deneyin."
            in 500..599 -> "Gemini servisinde geçici bir sorun var ($statusCode). Daha sonra tekrar deneyin."
            else -> "Gemini isteği başarısız oldu ($statusCode). ${serverMessage.take(160)}"
        }.trim()
    }

    internal data class ParsedInteraction(
        val id: String?,
        val outputText: String
    )

    companion object {
        internal const val MODEL_ID = "gemini-helium"
        internal const val INTERACTIONS_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1/interactions"

        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000

        internal const val GENERAL_SYSTEM_INSTRUCTION =
            "Sen X benzeri bir sosyal medya uygulamasındaki 'Gemini'ye sor' yapay zeka asistanısın. " +
                "Kullanıcılara her zaman doğal, anlaşılır, kısa ve yardımcı Türkçe yanıtlar ver."

        internal const val POST_CONTEXT_SYSTEM_INSTRUCTION =
            "Sen X benzeri bir sosyal medya uygulamasındaki 'Gemini'ye sor' yapay zeka asistanısın. " +
                "Sana verilen gönderi bağlamını dikkate alarak kullanıcının sorusunu doğal, objektif ve öz Türkçe yanıtla. " +
                "İddia kontrolü istenirse doğrulanması gereken noktaları açıkça belirt."

        internal fun buildVerificationRequestJson(): String {
            val body = JSONObject().apply {
                put("model", MODEL_ID)
                put("input", "Sadece OK yaz.")
                put("store", false)
            }
            return body.toString()
        }

        internal fun buildPromptWithPostContext(
            question: String,
            postContext: Post?
        ): String {
            if (postContext == null) return question
            return buildString {
                appendLine("Aşağıdaki X gönderisi bağlamına göre soruyu yanıtla:")
                appendLine("Yazar: ${postContext.authorName} (${postContext.authorHandle})")
                appendLine("Gönderi: \"${postContext.content}\"")
                appendLine()
                append("Kullanıcı sorusu: ")
                append(question)
            }
        }

        internal fun buildRequestJson(
            input: String,
            systemInstruction: String,
            previousInteractionId: String?
        ): String {
            val body = JSONObject().apply {
                put("model", MODEL_ID)
                put("system_instruction", systemInstruction)
                put("input", input)
                if (!previousInteractionId.isNullOrBlank()) {
                    put("previous_interaction_id", previousInteractionId)
                }
            }
            return body.toString()
        }

        internal fun parseInteractionResponse(responseBody: String): ParsedInteraction {
            if (responseBody.isBlank()) {
                return ParsedInteraction(id = null, outputText = "")
            }

            val root = JSONObject(responseBody)
            val id = root.optString("id", "").takeIf { it.isNotBlank() }
            val steps: JSONArray? = root.optJSONArray("steps")
            if (steps == null || steps.length() == 0) {
                return ParsedInteraction(id = id, outputText = "")
            }

            var endIdx = steps.length() - 1
            while (endIdx >= 0 && steps.optJSONObject(endIdx)?.optString("type") != "model_output") {
                endIdx--
            }
            if (endIdx < 0) {
                return ParsedInteraction(id = id, outputText = "")
            }

            var startIdx = endIdx
            while (startIdx > 0 && steps.optJSONObject(startIdx - 1)?.optString("type") == "model_output") {
                startIdx--
            }

            val parts = mutableListOf<String>()
            for (i in startIdx..endIdx) {
                val step = steps.optJSONObject(i) ?: continue
                val contentArray = step.optJSONArray("content") ?: continue
                for (j in 0 until contentArray.length()) {
                    val item = contentArray.optJSONObject(j) ?: continue
                    if (item.optString("type") == "text") {
                        val text = item.optString("text", "")
                        if (text.isNotEmpty()) {
                            parts.add(text)
                        }
                    }
                }
            }

            return ParsedInteraction(
                id = id,
                outputText = parts.joinToString(separator = "").trim()
            )
        }

        internal fun buildDemoReply(question: String, postContext: Post?): String {
            val lower = question.lowercase()
            val body = when {
                postContext != null && (lower.contains("özet") || lower.contains("ozet")) -> {
                    "Özet (Demo): ${postContext.authorName} (${postContext.authorHandle}), bu gönderide \"${postContext.topicTag.ifBlank { "güncel konu" }}\" odağında şu ana fikri paylaşıyor: ${postContext.content.take(110)}${if (postContext.content.length > 110) "..." else ""}"
                }

                postContext != null && (lower.contains("açıkla") || lower.contains("acikla")) -> {
                    "Açıklama (Demo): ${postContext.authorName} bu paylaşımda \"${postContext.topicTag.ifBlank { "ilgili konu" }}\" hakkında kısa bir değerlendirme yaparak takipçilerin dikkatini çekiyor. Paylaşımda öne çıkan mesajı sade şekilde yorumlayıp arka planını detaylandırabilirim."
                }

                postContext != null && lower.contains("kontrol") -> {
                    "İddia Kontrolü (Demo): ${postContext.authorHandle} hesabının gönderisindeki ifadeler genel bir görüş ve gündem değerlendirmesi içeriyor. Kesin doğrulama için birincil kaynaklar, resmi duyurular ve güncel tarihli raporlar karşılaştırılmalıdır."
                }

                postContext != null && (lower.contains("yanıt") || lower.contains("yanit") || lower.contains("cevap")) -> {
                    "Yanıt Önerisi (Demo): \"Güzel bir noktaya değinmişsiniz ${postContext.authorHandle}! Özellikle ${postContext.topicTag.ifBlank { "bu konu" }} tarafındaki gelişmeler bence de yakından takip edilmeli. Sizin bu konuda en çok dikkat ettiğiniz kriter nedir?\""
                }

                postContext != null -> {
                    "Bu gönderi (${postContext.authorHandle}) hakkında sorduğunuz \"$question\" sorusunu aldım. Demo yanıt olarak gönderinin ana temasının ${postContext.topicTag.ifBlank { "paylaşılan konu" }} üzerine olduğunu ve tartışma başlatmayı amaçladığını söyleyebilirim."
                }

                lower.contains("özet") || lower.contains("ozet") -> {
                    "Özet Modu (Demo): İstediğiniz metni veya konuyu buraya yapıştırdığınızda önemli noktaları maddeler halinde kısaca özetleyebilirim."
                }

                lower.contains("merhaba") || lower.contains("selam") -> {
                    "Merhaba! Ben bu X uygulamasındaki 'Gemini'ye sor' asistanıyım. İstersen akıştaki herhangi bir gönderinin sağ üstündeki Gemini düğmesine dokunarak gönderi hakkında soru sorabilir, istersen buradan doğrudan sohbet edebilirsin."
                }

                else -> {
                    "\"$question\" sorunuzu aldım! Bu ekran X'teki 'Grok'a sor' bölümünün yerini alan 'Gemini'ye sor' deneyimidir. Canlı yapay zeka yanıtları için gerçek bir Gemini API anahtarı bağlayabilirsiniz."
                }
            }

            return "$body\n\n—\nDemo Modu: Canlı gemini-helium yanıtları için üst çubuktaki anahtar simgesinden Gemini API anahtarınızı ekleyin."
        }
    }
}
