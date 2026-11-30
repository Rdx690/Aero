package com.aero.voice

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Aero Chat: Gemini text chat + Supabase-backed shared community room.
 * Supabase credentials are configured by the user in this screen.
 */
class ChatActivity : AppCompatActivity() {
    private val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS).writeTimeout(30, TimeUnit.SECONDS).build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var root: LinearLayout
    private lateinit var messages: LinearLayout
    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var supabaseUrl: EditText
    private lateinit var supabaseKey: EditText
    private lateinit var email: EditText
    private lateinit var password: EditText
    private lateinit var displayName: EditText
    private lateinit var authRow: LinearLayout
    private var accessToken: String? = null
    private var userId: String? = null
    private var communityMode = false
    private var lastMessageId = ""
    private val history = JSONArray()
    private val poll = object : Runnable {
        override fun run() {
            if (communityMode && accessToken != null) loadCommunity()
            handler.postDelayed(this, 5000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        handler.postDelayed(poll, 5000L)
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(7, 15, 34), Color.rgb(15, 23, 48), Color.rgb(28, 20, 54)))
            setClipToPadding(false)
        }
        val header = TextView(this).apply {
            text = "A E R O"
            textSize = 25f; setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            gravity = Gravity.CENTER; setPadding(0, dp(16), 0, dp(4))
        }
        val subtitle = TextView(this).apply {
            text = "YOUR PERSONAL AI  •  SOURAJITVFX"
            textSize = 10f; letterSpacing = 0.16f; setTextColor(Color.rgb(139, 178, 226))
            gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(16))
        }
        root.addView(header)
        root.addView(subtitle)
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val aiTab = tab("AI CHAT") { showMode(false) }
        val communityTab = tab("COMMUNITY") { showMode(true) }
        tabs.addView(aiTab, LinearLayout.LayoutParams(0, dp(46), 1f))
        tabs.addView(communityTab, LinearLayout.LayoutParams(0, dp(46), 1f))
        root.addView(tabs)
        status = TextView(this).apply {
            text = "Aero ready"; textSize = 12f; setTextColor(Color.LTGRAY)
            setPadding(dp(4), dp(8), dp(4), dp(8))
        }
        root.addView(status)
        val scroll = ScrollView(this)
        messages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(8)) }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val config = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        supabaseUrl = field("Supabase project URL (https://....supabase.co)")
        supabaseKey = field("Supabase anon / publishable key")
        email = field("Email address")
        password = field("Password").apply { inputType = 129 }
        displayName = field("Display name")
        config.addView(supabaseUrl); config.addView(supabaseKey)
        config.addView(email); config.addView(password); config.addView(displayName)
        root.addView(config)
        authRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        authRow.addView(action("SAVE CONFIG") { saveConfig() }, LinearLayout.LayoutParams(0, dp(44), 1f))
        authRow.addView(action("SIGN UP") { auth(true) }, LinearLayout.LayoutParams(0, dp(44), 1f))
        authRow.addView(action("LOG IN") { auth(false) }, LinearLayout.LayoutParams(0, dp(44), 1f))
        root.addView(authRow)
        val sendRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply {
            hint = "Message Aero..."; textSize = 15f; setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY); setPadding(dp(12), 0, dp(12), 0)
            background = rounded(Color.rgb(25, 35, 62), dp(18), Color.rgb(54, 76, 120))
        }
        sendRow.addView(input, LinearLayout.LayoutParams(0, dp(52), 1f))
        sendRow.addView(action("SEND") { sendMessage() }, LinearLayout.LayoutParams(dp(82), dp(52)))
        root.addView(sendRow)
        setContentView(root)
        val savedHistory = getSharedPreferences("aero_chat", MODE_PRIVATE).getString("ai_history", null)
        if (!savedHistory.isNullOrBlank()) try { val saved = JSONArray(savedHistory); for (i in 0 until saved.length()) history.put(saved.getJSONObject(i)) } catch (_: Exception) { }
        loadConfig()
        showMode(false)
    }

    private fun tab(label: String, click: () -> Unit) = action(label, click)
    private fun field(hintText: String) = EditText(this).apply {
        hint = hintText; textSize = 13f; setSingleLine(true); setTextColor(Color.WHITE)
        setHintTextColor(Color.GRAY); setPadding(dp(10), 0, dp(10), 0)
        setBackgroundColor(Color.rgb(24, 31, 52))
        layoutParams = LinearLayout.LayoutParams(-1, dp(44)).also { it.bottomMargin = dp(5) }
    }
    private fun action(label: String, click: () -> Unit) = Button(this).apply {
        text = label; textSize = 11f; setTextColor(Color.WHITE)
        backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(77, 111, 255))
        elevation = dp(3).toFloat()
        setOnClickListener { click() }
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(fill: Int, radius: Int, stroke: Int = Color.TRANSPARENT) =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radius.toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }

    private fun showMode(community: Boolean) {
        communityMode = community
        messages.removeAllViews()
        if (community) {
            status.text = if (accessToken == null) "Community chat: configure Supabase and sign in." else "Community room • polling for new messages"
            input.hint = "Message the Aero community..."
        } else {
            status.text = "AI chat • Gemini text model"
            input.hint = "Ask Aero anything..."
            if (history.length() == 0) {
                addBubble("Aero", "Hey ${Prefs.userName(this).ifBlank { "there" }}! Main Aero hoon. Kya help karun?", false)
            } else {
                for (i in 0 until history.length()) {
                    val item = history.optJSONObject(i) ?: continue
                    val role = item.optString("role")
                    val text = item.optJSONArray("parts")?.optJSONObject(0)?.optString("text").orEmpty()
                    if (text.isNotBlank()) addBubble(if (role == "user") Prefs.userName(this).ifBlank { "You" } else "Aero", text, role == "user")
                }
            }
        }
        val show = if (community) View.VISIBLE else View.GONE
        authRow.visibility = show
        supabaseUrl.visibility = show; supabaseKey.visibility = show
        email.visibility = show; password.visibility = show; displayName.visibility = show
    }

    private fun saveConfig() {
        getSharedPreferences("aero_chat", MODE_PRIVATE).edit()
            .putString("sb_url", supabaseUrl.text.toString().trim().trimEnd('/'))
            .putString("sb_key", supabaseKey.text.toString().trim()).apply()
        status.text = "Supabase config saved on this phone."
    }
    private fun loadConfig() {
        val p = getSharedPreferences("aero_chat", MODE_PRIVATE)
        supabaseUrl.setText(p.getString("sb_url", ""))
        supabaseKey.setText(p.getString("sb_key", ""))
    }
    private fun base() = supabaseUrl.text.toString().trim().trimEnd('/')
    private fun anon() = supabaseKey.text.toString().trim()

    private fun auth(signUp: Boolean) {
        saveConfig()
        val url = base(); val key = anon()
        val mail = email.text.toString().trim(); val pass = password.text.toString()
        if (url.isBlank() || key.isBlank() || mail.isBlank() || pass.length < 6) {
            status.text = "Project URL, anon key, email aur 6+ character password daalo."; return
        }
        status.text = "Connecting to Supabase..."
        Thread {
            try {
                val endpoint = if (signUp) "/auth/v1/signup" else "/auth/v1/token?grant_type=password"
                val body = JSONObject().put("email", mail).put("password", pass)
                val req = Request.Builder().url(url + endpoint)
                    .addHeader("apikey", key).addHeader("Content-Type", "application/json")
                    .post(body.toString().toRequestBody(jsonType)).build()
                http.newCall(req).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) throw IllegalStateException(raw.take(240))
                    val obj = JSONObject(raw)
                    val token = obj.optString("access_token")
                    val uid = obj.optJSONObject("user")?.optString("id").orEmpty()
                    if (token.isBlank() || uid.isBlank()) throw IllegalStateException("Sign-up may require email confirmation. Confirm email, then log in.")
                    accessToken = token; userId = uid
                }
                runOnUiThread {
                    status.text = "Signed in. Community chat connected."
                    loadCommunity()
                }
            } catch (e: Exception) { runOnUiThread { status.text = "Auth error: ${e.message}" } }
        }.start()
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isBlank()) return
        input.setText("")
        if (communityMode) sendCommunity(text) else sendAi(text)
    }

    private fun sendAi(text: String) {
        addBubble(Prefs.userName(this).ifBlank { "You" }, text, true)
        val key = Prefs.apiKey(this)
        if (key.isNullOrBlank()) { addBubble("Aero", "Settings mein Gemini API key add karo.", false); return }
        status.text = "Aero is thinking..."
        Thread {
            try {
                val contents = JSONArray()
                for (i in 0 until history.length()) contents.put(history.getJSONObject(i))
                contents.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", text))))
                val prompt = AeroIdentity.TEXT + "\nReply naturally in the user's language. User name: " + Prefs.userName(this)
                val payload = JSONObject().put("system_instruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt))))
                    .put("contents", contents)
                    .put("generationConfig", JSONObject().put("temperature", 0.7).put("maxOutputTokens", 1200))
                val req = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent")
                    .addHeader("x-goog-api-key", key)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(jsonType)).build()
                http.newCall(req).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val detail = try { JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty() } catch (_: Exception) { raw.take(240) }
                        throw IllegalStateException("Gemini ${response.code}: ${detail.ifBlank { "Request failed" }}")
                    }
                    val result = JSONObject(raw)
                    val candidates = result.optJSONArray("candidates")
                        ?: throw IllegalStateException(result.optJSONObject("promptFeedback")?.toString() ?: "Gemini returned no answer. Check API key and model access.")
                    if (candidates.length() == 0) throw IllegalStateException("Gemini returned an empty answer.")
                    val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                        ?: throw IllegalStateException("Gemini returned no text. Try again.")
                    val answer = buildString {
                        for (i in 0 until parts.length()) {
                            val chunk = parts.optJSONObject(i)?.optString("text").orEmpty()
                            if (chunk.isNotBlank()) { if (isNotEmpty()) append("\n"); append(chunk) }
                        }
                    }.trim()
                    if (answer.isBlank()) throw IllegalStateException("Gemini returned no text. Check API key access.")
                    history.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", text))))
                    history.put(JSONObject().put("role", "model").put("parts", JSONArray().put(JSONObject().put("text", answer))))
                    while (history.length() > 20) history.remove(0)
                    getSharedPreferences("aero_chat", MODE_PRIVATE).edit().putString("ai_history", history.toString()).apply()
                    runOnUiThread { addBubble("Aero", answer, false); status.text = "Ready" }
                }
            } catch (e: Exception) { runOnUiThread { addBubble("Aero", "Error: ${e.message}", false); status.text = "Request failed" } }
        }.start()
    }

    private fun sendCommunity(text: String) {
        val token = accessToken
        if (token == null) { status.text = "Pehle community account sign up / login karo."; return }
        val body = JSONObject().put("sender_id", userId)
            .put("sender_name", displayName.text.toString().trim().ifBlank { Prefs.userName(this).ifBlank { "Aero User" } })
            .put("content", text)
        Thread {
            try {
                val req = Request.Builder().url(base() + "/rest/v1/messages")
                    .addHeader("apikey", anon()).addHeader("Authorization", "Bearer $token")
                    .addHeader("Content-Type", "application/json").addHeader("Prefer", "return=minimal")
                    .post(body.toString().toRequestBody(jsonType)).build()
                http.newCall(req).execute().use { if (!it.isSuccessful) throw IllegalStateException(it.body?.string().orEmpty().take(250)) }
                runOnUiThread { status.text = "Message sent • syncing..."; loadCommunity() }
            } catch (e: Exception) { runOnUiThread { status.text = "Send failed: ${e.message}" } }
        }.start()
    }

    private fun loadCommunity() {
        val token = accessToken ?: return
        Thread {
            try {
                val req = Request.Builder().url(base() + "/rest/v1/messages?select=id,sender_id,sender_name,content,created_at&order=created_at.asc&limit=60")
                    .addHeader("apikey", anon()).addHeader("Authorization", "Bearer $token").build()
                http.newCall(req).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) throw IllegalStateException(raw.take(220))
                    val rows = JSONArray(raw)
                    runOnUiThread {
                        val existing = HashSet<String>()
                        for (i in 0 until messages.childCount) messages.getChildAt(i).tag?.toString()?.let { existing.add(it) }
                        for (i in 0 until rows.length()) {
                            val row = rows.getJSONObject(i); val id = row.optString("id")
                            if (id.isNotBlank() && !existing.contains(id)) {
                                addBubble(row.optString("sender_name", "Aero User"), row.optString("content"), row.optString("sender_id") == userId, id)
                            }
                        }
                        status.text = "Community room • ${rows.length()} messages"
                    }
                }
            } catch (e: Exception) { runOnUiThread { status.text = "Community error: ${e.message}" } }
        }.start()
    }

    private fun addBubble(who: String, text: String, mine: Boolean, tag: String? = null) {
        val bubble = TextView(this).apply {
            this.text = "$who\n$text"; textSize = 14f; setTextColor(Color.WHITE)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(if (mine) Color.rgb(57, 91, 190) else Color.rgb(28, 39, 66), dp(20), if (mine) Color.rgb(104, 139, 255) else Color.rgb(65, 82, 125))
            gravity = if (mine) Gravity.END else Gravity.START
        }
        val row = LinearLayout(this).apply { gravity = if (mine) Gravity.END else Gravity.START; setPadding(0, dp(4), 0, dp(4)); this.tag = tag }
        row.addView(bubble, LinearLayout.LayoutParams(-2, -2).apply { width = (resources.displayMetrics.widthPixels * .78f).toInt() })
        messages.addView(row)
    }

    override fun onDestroy() {
        handler.removeCallbacks(poll)
        super.onDestroy()
    }
}
