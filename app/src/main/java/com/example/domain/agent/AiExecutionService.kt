package com.example.domain.agent

import android.util.Log
import com.example.BuildConfig
import com.example.domain.models.AgentSettings
import com.example.domain.models.ChatMessage
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AiExecutionService {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateNextStep(
        history: List<ChatMessage>,
        settings: AgentSettings
    ): String = withContext(Dispatchers.IO) {
        val client = OkHttpClient.Builder()
            .connectTimeout(settings.timeout.toLong(), TimeUnit.SECONDS)
            .readTimeout(settings.timeout.toLong(), TimeUnit.SECONDS)
            .writeTimeout(settings.timeout.toLong(), TimeUnit.SECONDS)
            .build()

        if (settings.provider.equals("Gemini", ignoreCase = true)) {
            executeGeminiRequest(client, history, settings)
        } else {
            executeOpenAiRequest(client, history, settings)
        }
    }

    private fun executeGeminiRequest(
        client: OkHttpClient,
        history: List<ChatMessage>,
        settings: AgentSettings
    ): String {
        // Fallback to BuildConfig if key not provided in settings
        val apiKey = settings.apiKey.ifBlank { BuildConfig.GEMINI_API_KEY }
        val model = settings.modelName.ifBlank { "gemini-3.5-flash" }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val rootJson = JSONObject()

        // System Instruction
        val systemInstructionJson = JSONObject()
        val systemPartsArray = JSONArray().apply {
            put(JSONObject().apply { put("text", settings.systemPromptSetting) })
        }
        systemInstructionJson.put("parts", systemPartsArray)
        rootJson.put("systemInstruction", systemInstructionJson)

        // Contents
        val contentsArray = JSONArray()
        history.forEach { item ->
            // Skip system role because it's set in systemInstruction
            if (item.role.equals("system", ignoreCase = true)) return@forEach

            val contentJson = JSONObject()
            // Gemini roles: "user" or "model" (assistant -> model)
            val geminiRole = if (item.role.equals("assistant", ignoreCase = true)) "model" else "user"
            contentJson.put("role", geminiRole)

            val partsArray = JSONArray().apply {
                put(JSONObject().apply { put("text", item.content) })
            }
            contentJson.put("parts", partsArray)
            contentsArray.put(contentJson)
        }
        rootJson.put("contents", contentsArray)

        // Config
        val configJson = JSONObject().apply {
            put("temperature", settings.temperature)
            put("maxOutputTokens", settings.maxTokens)
        }
        rootJson.put("generationConfig", configJson)

        val requestBodyString = rootJson.toString()
        Log.d("AiExecutionService", "Gemini Req: $requestBodyString")

        val requestBody = requestBodyString.toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string() ?: throw IOException("Empty response body")
            Log.d("AiExecutionService", "Gemini Code: ${response.code}, Resp: $responseBody")

            if (!response.isSuccessful) {
                // Parse error details if possible
                val errorMsg = try {
                    JSONObject(responseBody).getJSONObject("error").getString("message")
                } catch (e: Exception) {
                    "HTTP ${response.code}: $responseBody"
                }
                throw IOException(errorMsg)
            }

            try {
                val candidate = JSONObject(responseBody)
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                val text = candidate
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                return text
            } catch (e: Exception) {
                throw IOException("Failed to parse Gemini response: ${e.localizedMessage}. Raw response: $responseBody")
            }
        }
    }

    private fun executeOpenAiRequest(
        client: OkHttpClient,
        history: List<ChatMessage>,
        settings: AgentSettings
    ): String {
        val apiKey = settings.apiKey
        val model = settings.modelName.ifBlank { "gpt-4o" }
        // Clean URL to make sure it ends with /v1/chat/completions or /chat/completions correctly
        var baseUrl = settings.baseUrl.trim()
        if (!baseUrl.contains("/chat/completions")) {
            if (!baseUrl.endsWith("/")) {
                baseUrl += "/"
            }
            baseUrl += "chat/completions"
        }

        val rootJson = JSONObject()
        rootJson.put("model", model)
        rootJson.put("temperature", settings.temperature)
        rootJson.put("max_tokens", settings.maxTokens)

        val messagesArray = JSONArray()

        // Inject the system prompt first
        messagesArray.put(JSONObject().apply {
            put("role", "system")
            put("content", settings.systemPromptSetting)
        })

        // Add history
        history.forEach { item ->
            if (item.role.equals("system", ignoreCase = true)) return@forEach // skip custom system role as it is set above
            messagesArray.put(JSONObject().apply {
                put("role", item.role)
                put("content", item.content)
            })
        }
        rootJson.put("messages", messagesArray)

        val requestBodyString = rootJson.toString()
        Log.d("AiExecutionService", "OpenAI Req to $baseUrl: $requestBodyString")

        val requestBody = requestBodyString.toRequestBody(jsonMediaType)
        val requestBuilder = Request.Builder()
            .url(baseUrl)
            .post(requestBody)

        if (apiKey.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $apiKey")
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val responseBody = response.body?.string() ?: throw IOException("Empty response body")
            Log.d("AiExecutionService", "OpenAI Code: ${response.code}, Resp: $responseBody")

            if (!response.isSuccessful) {
                val errorMsg = try {
                    JSONObject(responseBody).getJSONObject("error").getString("message")
                } catch (e: Exception) {
                    "HTTP ${response.code}: $responseBody"
                }
                throw IOException(errorMsg)
            }

            try {
                val text = JSONObject(responseBody)
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                return text
            } catch (e: Exception) {
                throw IOException("Failed to parse OpenAI response: ${e.localizedMessage}. Raw response: $responseBody")
            }
        }
    }
}
