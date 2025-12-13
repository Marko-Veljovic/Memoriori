package com.github.markoveljovic.jetbrainshackaton.services

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class MemoryAIService {

    private val apiKey = System.getenv("OPENAI_API_KEY") ?: ""

    // FIX: force HTTP/1.1 and longer timeouts
    private val client = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(40, TimeUnit.SECONDS)
        .build()

    fun askOpenAI(prompt: String): String {

        if (apiKey.isBlank()) {
            return "ERROR: OPENAI_API_KEY not set."
        }

        println("DEBUG KEY = '$apiKey'")
        println("SENDING REQUEST...")

        val jsonBody = JSONObject()
            .put("model", "gpt-4o-mini")
            .put("messages", listOf(
                JSONObject().put("role", "user").put("content", prompt)
            ))

        val body = RequestBody.Companion.create(
            "application/json".toMediaType(),
            jsonBody.toString()
        )

        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(body)
            .build()

        val response = client.newCall(request).execute()

        val raw = response.body?.string() ?: ""
        println("RAW AI RESPONSE: $raw")

        val json = JSONObject(raw)

        if (!json.has("choices")) {
            return "OpenAI Error:\n$raw"
        }

        return json.getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
    }
}