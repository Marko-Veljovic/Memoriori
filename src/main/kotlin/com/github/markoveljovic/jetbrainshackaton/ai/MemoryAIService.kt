package com.github.markoveljovic.jetbrainshackaton.ai

import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

class MemoryAIService {

    private val apiKey: String =
        System.getenv("OPENAI_API_KEY")
            ?: error("OPENAI_API_KEY environment variable not set")

    fun ask(prompt: String): String {
        val url = URL("https://api.openai.com/v1/responses")
        val connection = url.openConnection() as HttpURLConnection

        connection.requestMethod = "POST"
        connection.setRequestProperty("Authorization", "Bearer $apiKey")
        connection.setRequestProperty("Content-Type", "application/json")
        connection.doOutput = true

        val body = """
        {
          "model": "gpt-4.1-mini",
          "input": [
            {
              "role": "system",
              "content": "You are a JVM and Kotlin performance expert."
            },
            {
              "role": "user",
              "content": ${jsonEscape(prompt)}
            }
          ]
        }
        """.trimIndent()

        connection.outputStream.use { os ->
            os.write(body.toByteArray(StandardCharsets.UTF_8))
        }

        val stream =
            if (connection.responseCode in 200..299)
                connection.inputStream
            else
                connection.errorStream

        val response = stream.bufferedReader().use { it.readText() }
        return extractContent(response)
    }

    private fun jsonEscape(text: String): String =
        "\"" + text
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "") + "\""

    private fun extractContent(json: String): String {
        // nađi "output_text" bilo gde
        val outputIndex = json.indexOf("output_text")
        if (outputIndex == -1) return json

        // nađi "text": "<AI RESPONSE>"
        val textKey = "\"text\""
        val textKeyIndex = json.indexOf(textKey, outputIndex)
        if (textKeyIndex == -1) return json

        // nađi početak stringa posle :
        val colonIndex = json.indexOf(":", textKeyIndex)
        if (colonIndex == -1) return json

        var i = colonIndex + 1
        while (i < json.length && json[i] != '"') i++
        i++ // preskoči "

        val sb = StringBuilder()
        while (i < json.length) {
            val c = json[i]
            if (c == '"' && json[i - 1] != '\\') break
            sb.append(c)
            i++
        }

        return sb.toString()
            .replace("\\n", "\n")
            .replace("\\\"", "\"")
            .replace("\\t", "\t")
            .replace("**", "")
            .trim()
    }



}
