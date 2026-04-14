package com.example.chat_assistant

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
        
    private val chatMessages = mutableListOf<ChatMessage>()

    private lateinit var chatAdapter: ChatAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val rvChat = findViewById<RecyclerView>(R.id.rvChat)
        val etQuestion = findViewById<EditText>(R.id.etQuestion)
        val btnSubmit = findViewById<Button>(R.id.btnSubmit)

        chatMessages.add(ChatMessage("Chat Assistant", "Hi! How can I help you today?"))

        chatAdapter = ChatAdapter(chatMessages)
        rvChat.adapter = chatAdapter
        
        val layoutManager = LinearLayoutManager(this)
        layoutManager.stackFromEnd = false // Start showing items from the bottom
        rvChat.layoutManager = layoutManager

        btnSubmit.setOnClickListener {
            val question = etQuestion.text.toString()
            if (question.isNotBlank()) {
                addMessage("You", question)
                etQuestion.text.clear()
                
                // Scroll to see the question immediately
                rvChat.scrollToPosition(chatMessages.size - 1)
                
                getResponse(question) { response ->
                    runOnUiThread {
                        addMessage("Chat Assistant", response)
                        rvChat.smoothScrollToPosition(chatMessages.size - 1)
                    }
                }
            } else {
                Toast.makeText(this, "Please enter a question", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun addMessage(sender: String, content: String) {
        chatMessages.add(ChatMessage(sender, content))
        chatAdapter.notifyItemInserted(chatMessages.size - 1)
    }

    fun getResponse(question: String, callback: (String) -> Unit) {
        val apiKey = "AIzaSyA1vMRWso0pIm1LMqZfOViap1f7UzdrPG4"
        val url = "https://generativelanguage.googleapis.com/v1/models/gemini-2.5-flash:generateContent?key=$apiKey"

        val jsonBody = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", question)
                        })
                    })
                })
            })
        }

        val requestBody = jsonBody.toString().toRequestBody("application/json".toMediaTypeOrNull())

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.e("error", "API failed", e)
                callback("Error: ${e.message}")
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (!response.isSuccessful) {
                        val errorBody = response.body?.string() ?: "Empty error body"
                        Log.e("error", "API Error: ${response.code} - $errorBody")
                        callback("API Error: ${response.code}")
                        return
                    }

                    val bodyString = response.body?.string()
                    try {
                        val jsonObject = JSONObject(bodyString ?: "")
                        val text = jsonObject
                            .getJSONArray("candidates")
                            .getJSONObject(0)
                            .getJSONObject("content")
                            .getJSONArray("parts")
                            .getJSONObject(0)
                            .getString("text")
                        callback(text.trim())
                    } catch (e: Exception) {
                        Log.e("error", "JSON parsing failed", e)
                        callback("Error parsing response")
                    }
                }
            }
        })
    }
}
