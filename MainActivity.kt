/**
 * ============================================================================
 * SHIVANI — 24/7 BACKGROUND ANDROID COMPANION (₹0 FREE NATIVE APK)
 * ============================================================================
 * Yeh app YouTube chalte waqt aur phone lock hone par bhi background mein
 * chalta rahega (Android Foreground Microphone Service + Partial WakeLock).
 *
 * ZERO EXTRA LIBRARIES NEEDED! (Standard Android Studio Empty Views Activity)
 *
 * ----------------------------------------------------------------------------
 * STEP-BY-STEP SETUP GUIDE (ANDROID STUDIO — 10 MINUTES):
 * ----------------------------------------------------------------------------
 * 1. Android Studio kholein -> "New Project" -> "Empty Views Activity" (Kotlin).
 *    Package name rakhein: com.shivani.companion (Min SDK: API 26 / Android 8.0)
 *
 * 2. Is poori file ka code `MainActivity.kt` mein paste kar dein.
 *
 * 3. `AndroidManifest.xml` mein `<manifest>` ke andar yeh permissions add karein:
 *
 *    <uses-permission android:name="android.permission.INTERNET" />
 *    <uses-permission android:name="android.permission.RECORD_AUDIO" />
 *    <uses-permission android:name="android.permission.WAKE_LOCK" />
 *    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
 *    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
 *    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
 *    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
 *
 * 4. `AndroidManifest.xml` mein `<application> ... </application>` ke andar
 *    yeh service register karein:
 *
 *    <service
 *        android:name=".ShivaniForegroundService"
 *        android:enabled="true"
 *        android:exported="false"
 *        android:foregroundServiceType="microphone" />
 *
 * 5. Phone ko USB se connect karein (USB Debugging ON) -> "Run ▶" dabayein
 *    (ya Build -> Build APK(s) karke apne phone mein install karein).
 *
 * 6. App kholne ke baad:
 *    - Mic + Notification permission Allow karein
 *    - "Battery Unrestricted" button dabakar Battery Saver off kar dein
 *      (taaki phone lock hone par Redmi/Samsung/Vivo ise kill na kare)
 *    - Free Gemini API Key (aistudio.google.com) save karein
 *    - "Start 24/7 Background Service" ON kar dein!
 * ============================================================================
 */

package com.shivani.companion

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

// ============================================================================
// 1. SHARED STORAGE & SMART MEMORY MANAGER (WITH 10 PM REVIEW QUEUE)
// ============================================================================
data class MemoryItem(
    val id: String,
    val text: String,
    val dateTag: String,
    val kept: Boolean = false // false = 10 PM review pending, true = permanently kept
)

data class EvidenceRecord(
    val id: String,
    val fileName: String,
    val filePath: String,
    val dateTag: String,
    val triggerText: String,
    val durationSec: Int
)

object ShivaniStore {
    private const val PREFS_NAME = "shivani_native_prefs"
    private const val KEY_API_KEY = "gemini_api_key"
    private const val KEY_WAKE_WORD_ONLY = "wake_word_only"
    private const val KEY_SILENT_NOTE = "silent_note_mode"
    private const val KEY_NIGHT_REVIEW_ENABLED = "night_review_10pm_enabled"
    private const val KEY_LAST_NIGHT_REVIEW_DATE = "last_night_review_date"
    private const val KEY_AUTO_SMART_NOTE = "auto_smart_note_enabled"
    private const val KEY_THREAT_RECORD_ENABLED = "threat_auto_record_enabled"
    private const val KEY_LIVE_WEB_SEARCH = "live_web_search_enabled"
    private const val KEY_GENIUS_PRO_BRAIN = "genius_pro_brain_enabled"
    private const val KEY_CHAT_HISTORY = "chat_history_json"
    private const val KEY_EVIDENCE_RECORDS = "safety_evidence_records_json"
    private const val KEY_IS_RECORDING_EVIDENCE = "is_recording_evidence"
    private const val KEY_MEMORIES = "important_memories_json"
    private const val KEY_LAST_LOG = "last_activity_log"
    private const val KEY_RUNNING = "service_running"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getApiKey(ctx: Context): String = prefs(ctx).getString(KEY_API_KEY, "") ?: ""
    fun setApiKey(ctx: Context, key: String) = prefs(ctx).edit().putString(KEY_API_KEY, key.trim()).apply()

    fun isWakeWordOnly(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_WAKE_WORD_ONLY, true)
    fun setWakeWordOnly(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_WAKE_WORD_ONLY, enabled).apply()

    fun isSilentNoteMode(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SILENT_NOTE, false)
    fun setSilentNoteMode(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_SILENT_NOTE, enabled).apply()

    fun isNightReviewEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_NIGHT_REVIEW_ENABLED, true)
    fun setNightReviewEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_NIGHT_REVIEW_ENABLED, enabled).apply()

    fun getLastNightReviewDate(ctx: Context): String = prefs(ctx).getString(KEY_LAST_NIGHT_REVIEW_DATE, "") ?: ""
    fun setLastNightReviewDate(ctx: Context, dateKey: String) = prefs(ctx).edit().putString(KEY_LAST_NIGHT_REVIEW_DATE, dateKey).apply()

    fun isAutoSmartNoteEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_SMART_NOTE, true)
    fun setAutoSmartNoteEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_AUTO_SMART_NOTE, enabled).apply()

    fun isThreatRecordEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_THREAT_RECORD_ENABLED, true)
    fun setThreatRecordEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_THREAT_RECORD_ENABLED, enabled).apply()

    fun isLiveWebSearchEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LIVE_WEB_SEARCH, true)
    fun setLiveWebSearchEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_LIVE_WEB_SEARCH, enabled).apply()

    fun isGeniusProBrainEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_GENIUS_PRO_BRAIN, false)
    fun setGeniusProBrainEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_GENIUS_PRO_BRAIN, enabled).apply()

    fun isRecordingEvidence(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_IS_RECORDING_EVIDENCE, false)
    fun setRecordingEvidence(ctx: Context, active: Boolean) = prefs(ctx).edit().putBoolean(KEY_IS_RECORDING_EVIDENCE, active).apply()

    fun isServiceRunning(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_RUNNING, false)
    fun setServiceRunning(ctx: Context, running: Boolean) = prefs(ctx).edit().putBoolean(KEY_RUNNING, running).apply()

    fun getLastLog(ctx: Context): String = prefs(ctx).getString(KEY_LAST_LOG, "Service abhi band hai.") ?: ""
    fun setLastLog(ctx: Context, log: String) = prefs(ctx).edit().putString(KEY_LAST_LOG, log).apply()

    /**
     * Structured important yaadein (Pending 10 PM Review + Permanent Kept) read karta hai.
     * Purane plain-string format ke saath bhi backward-compatible hai.
     */
    fun getMemoryItems(ctx: Context): MutableList<MemoryItem> {
        val list = mutableListOf<MemoryItem>()
        try {
            val raw = prefs(ctx).getString(KEY_MEMORIES, "[]") ?: "[]"
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i)
                if (obj != null) {
                    list.add(
                        MemoryItem(
                            id = obj.optString("id", "mem_$i"),
                            text = obj.optString("text", ""),
                            dateTag = obj.optString("dateTag", ""),
                            kept = obj.optBoolean("kept", false)
                        )
                    )
                } else {
                    val legacyText = arr.optString(i, "").trim()
                    if (legacyText.isNotEmpty()) {
                        list.add(MemoryItem(id = "legacy_$i", text = legacyText, dateTag = "", kept = false))
                    }
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun saveMemoryItems(ctx: Context, items: List<MemoryItem>) {
        val arr = JSONArray()
        items.take(500).forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("text", item.text)
                put("dateTag", item.dateTag)
                put("kept", item.kept)
            })
        }
        prefs(ctx).edit().putString(KEY_MEMORIES, arr.toString()).apply()
    }

    /**
     * Deep Knowledge Search: Aapne jo bhi duniya bhar ki jankari ya personal baatein
     * Shivani ko batayi hain (500 tak), unme se current sawal se sabse relevant points
     * aur latest facts smartly nikaal kar AI brain ko deti hai.
     */
    fun getRelevantMemoriesForQuery(ctx: Context, query: String, limit: Int = 25): List<MemoryItem> {
        val all = getMemoryItems(ctx)
        if (all.size <= limit) return all

        val stopWords = setOf(
            "kya", "hai", "hain", "mera", "meri", "mere", "kab", "kahan", "kaun", "kaise",
            "batao", "bata", "yaad", "the", "is", "are", "what", "who", "when", "where", "how",
            "mein", "par", "aur", "ko", "ka", "ki", "ke", "se", "क्या", "है", "हैं", "बताओ"
        )
        val tokens = query.lowercase(Locale.getDefault())
            .replace(Regex("[?!.,।\"']"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords }
            .distinct()

        val ranked = if (tokens.isEmpty()) {
            all.take(limit)
        } else {
            val scored = all.map { item ->
                val lower = item.text.lowercase(Locale.getDefault())
                var score = 0
                for (t in tokens) {
                    if (lower.contains(t)) score += 3
                }
                if (item.kept) score += 1
                Pair(item, score)
            }
            val topMatched = scored.filter { it.second > 1 }.sortedByDescending { it.second }.map { it.first }.take(15)
            val recent = all.filterNot { m -> topMatched.any { it.id == m.id } }.take(limit - topMatched.size)
            topMatched + recent
        }
        return ranked
    }

    /**
     * Multi-turn conversation memory (last 14 messages) taaki Shivani
     * follow-up sawalon ka bhi context samajh sake!
     */
    fun getChatHistory(ctx: Context): MutableList<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        try {
            val raw = prefs(ctx).getString(KEY_CHAT_HISTORY, "[]") ?: "[]"
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val role = obj.optString("role", "user")
                val text = obj.optString("text", "")
                if (text.isNotBlank()) list.add(Pair(role, text))
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun appendChatTurn(ctx: Context, role: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val history = getChatHistory(ctx)
        history.add(Pair(role, clean.take(600)))
        val trimmed = history.takeLast(14)
        val arr = JSONArray()
        trimmed.forEach { (r, t) ->
            arr.put(JSONObject().apply {
                put("role", r)
                put("text", t)
            })
        }
        prefs(ctx).edit().putString(KEY_CHAT_HISTORY, arr.toString()).apply()
    }

    fun clearChatHistory(ctx: Context) {
        prefs(ctx).edit().putString(KEY_CHAT_HISTORY, "[]").apply()
    }

    fun getMemories(ctx: Context): MutableList<String> {
        return getMemoryItems(ctx).map { item ->
            val badge = if (item.kept) "📌 Yaad Rakha" else "⏳ 10 PM Review"
            val timePart = if (item.dateTag.isNotEmpty()) " (${item.dateTag})" else ""
            "[$badge] ${item.text}$timePart"
        }.toMutableList()
    }

    fun getPendingMemories(ctx: Context): List<MemoryItem> {
        return getMemoryItems(ctx).filter { !it.kept }
    }

    fun addMemory(ctx: Context, fact: String, markPermanent: Boolean = false): Boolean {
        val clean = fact.trim()
        if (clean.length < 4) return false
        val list = getMemoryItems(ctx)
        if (list.any { it.text.equals(clean, ignoreCase = true) }) return false
        val dateTag = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
        list.add(
            0,
            MemoryItem(
                id = "m_${System.currentTimeMillis()}_${list.size}",
                text = clean,
                dateTag = dateTag,
                kept = markPermanent
            )
        )
        saveMemoryItems(ctx, list)
        return true
    }

    fun markMemoryKept(ctx: Context, id: String) {
        val updated = getMemoryItems(ctx).map { if (it.id == id) it.copy(kept = true) else it }
        saveMemoryItems(ctx, updated)
    }

    fun deleteMemory(ctx: Context, id: String) {
        val updated = getMemoryItems(ctx).filterNot { it.id == id }
        saveMemoryItems(ctx, updated)
    }

    fun keepAllPendingMemories(ctx: Context): Int {
        val list = getMemoryItems(ctx)
        val count = list.count { !it.kept }
        saveMemoryItems(ctx, list.map { it.copy(kept = true) })
        return count
    }

    fun deleteAllPendingMemories(ctx: Context): Int {
        val list = getMemoryItems(ctx)
        val count = list.count { !it.kept }
        saveMemoryItems(ctx, list.filter { it.kept })
        return count
    }

    fun clearMemories(ctx: Context) {
        prefs(ctx).edit().putString(KEY_MEMORIES, "[]").apply()
    }

    /**
     * Safety Evidence (.m4a audio saboot) ke liye dedicated folder deta hai.
     * File Manager path: Android/data/com.shivani.companion/files/Documents/ShivaniEvidence/
     */
    fun getEvidenceDir(ctx: Context): File {
        val baseDir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: ctx.filesDir
        val dir = File(baseDir, "ShivaniEvidence")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getEvidenceRecords(ctx: Context): MutableList<EvidenceRecord> {
        val list = mutableListOf<EvidenceRecord>()
        try {
            val raw = prefs(ctx).getString(KEY_EVIDENCE_RECORDS, "[]") ?: "[]"
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val path = obj.optString("filePath", "")
                if (path.isNotEmpty() && File(path).exists()) {
                    list.add(
                        EvidenceRecord(
                            id = obj.optString("id", "ev_$i"),
                            fileName = obj.optString("fileName", "Evidence.m4a"),
                            filePath = path,
                            dateTag = obj.optString("dateTag", ""),
                            triggerText = obj.optString("triggerText", ""),
                            durationSec = obj.optInt("durationSec", 0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun saveEvidenceRecords(ctx: Context, records: List<EvidenceRecord>) {
        val arr = JSONArray()
        records.take(50).forEach { rec ->
            arr.put(JSONObject().apply {
                put("id", rec.id)
                put("fileName", rec.fileName)
                put("filePath", rec.filePath)
                put("dateTag", rec.dateTag)
                put("triggerText", rec.triggerText)
                put("durationSec", rec.durationSec)
            })
        }
        prefs(ctx).edit().putString(KEY_EVIDENCE_RECORDS, arr.toString()).apply()
    }

    fun addEvidenceRecord(ctx: Context, record: EvidenceRecord) {
        val list = getEvidenceRecords(ctx)
        list.add(0, record)
        saveEvidenceRecords(ctx, list)
    }

    fun deleteEvidenceRecord(ctx: Context, id: String) {
        val list = getEvidenceRecords(ctx)
        val target = list.find { it.id == id }
        try {
            if (target != null) File(target.filePath).delete()
        } catch (_: Exception) {
        }
        saveEvidenceRecords(ctx, list.filterNot { it.id == id })
    }
}

// ============================================================================
// 2. MAIN ACTIVITY (DARK-MODE CONTROL PANEL — NO XML NEEDED)
// ============================================================================
class MainActivity : AppCompatActivity() {

    private val PERM_REQUEST_CODE = 1001
    private val uiRefreshHandler = Handler(Looper.getMainLooper())

    private lateinit var statusText: TextView
    private lateinit var memoriesBox: TextView
    private lateinit var apiKeyInput: EditText
    private lateinit var wakeWordSwitch: Switch
    private lateinit var silentNoteSwitch: Switch
    private lateinit var nightReviewSwitch: Switch
    private lateinit var autoSmartNoteSwitch: Switch
    private lateinit var threatRecordSwitch: Switch
    private lateinit var liveSearchSwitch: Switch
    private lateinit var geniusBrainSwitch: Switch
    private lateinit var startStopBtn: Button
    private lateinit var manualRecordBtn: Button
    private lateinit var evidenceSummaryText: TextView
    private lateinit var evidenceListContainer: LinearLayout

    private var mediaPlayer: MediaPlayer? = null
    private var playingFilePath: String? = null
    private var lastEvidenceSignature: String = ""

    private val uiPoller = object : Runnable {
        override fun run() {
            refreshDashboard()
            uiRefreshHandler.postDelayed(this, 1500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        buildUI()
        requestNeededPermissions()
    }

    override fun onResume() {
        super.onResume()
        refreshDashboard()
        uiRefreshHandler.post(uiPoller)
    }

    override fun onPause() {
        super.onPause()
        uiRefreshHandler.removeCallbacks(uiPoller)
    }

    override fun onDestroy() {
        stopPlayback()
        super.onDestroy()
    }

    /**
     * Programmatic sleek dark UI banata hai taaki koi separate XML file na banani pade.
     */
    private fun buildUI() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#080814"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 60, 44, 80)
        }
        scroll.addView(root)

        // Header Title
        root.addView(TextView(this).apply {
            text = "✨ Shivani — 24/7 Background AI"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        })

        root.addView(TextView(this).apply {
            text = "YouTube chalte waqt aur phone lock hone par bhi background mein sunegi."
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 8, 0, 28)
        })

        // Status Card
        val statusCard = makeCard()
        statusText = TextView(this).apply {
            text = "Status: Taiyaar"
            textSize = 14f
            setTextColor(Color.parseColor("#F472B6"))
        }
        statusCard.addView(statusText)
        root.addView(statusCard)

        // Start / Stop 24/7 Service Button
        startStopBtn = makeButton("▶ Start 24/7 Background Service", "#EC4899") {
            if (ShivaniStore.isServiceRunning(this)) {
                stopShivaniService()
            } else {
                if (hasMicPermission()) {
                    startShivaniService()
                } else {
                    requestNeededPermissions()
                    Toast.makeText(this, "Pehle Microphone permission Allow karein!", Toast.LENGTH_SHORT).show()
                }
            }
        }
        root.addView(startStopBtn)

        // Battery Optimization Exempt Button (Critical for Lock Screen)
        root.addView(makeButton("🔋 Lock-Screen Fix: Battery Unrestricted Karo", "#334155") {
            openBatteryOptimizationSettings()
        })

        // Mode Switches Card
        val modeCard = makeCard()
        wakeWordSwitch = Switch(this).apply {
            text = "Sirf \"Shivani\" bolne par reply kare"
            setTextColor(Color.WHITE)
            isChecked = ShivaniStore.isWakeWordOnly(this@MainActivity)
            setPadding(0, 8, 0, 18)
            setOnCheckedChangeListener { _, isChecked ->
                ShivaniStore.setWakeWordOnly(this@MainActivity, isChecked)
            }
        }
        silentNoteSwitch = Switch(this).apply {
            text = "🤫 Silent Note Mode (Chup-chaap important baatein yaad rakhe)"
            setTextColor(Color.WHITE)
            isChecked = ShivaniStore.isSilentNoteMode(this@MainActivity)
            setPadding(0, 8, 0, 18)
            setOnCheckedChangeListener { _, isChecked ->
                ShivaniStore.setSilentNoteMode(this@MainActivity, isChecked)
            }
        }
        nightReviewSwitch = Switch(this).apply {
            text = "🌙 Raat 10:00 PM Auto-Remind (Yaad rakho ya hata do)"
            setTextColor(Color.WHITE)
            isChecked = ShivaniStore.isNightReviewEnabled(this@MainActivity)
            setPadding(0, 8, 0, 18)
            setOnCheckedChangeListener { _, isChecked ->
                ShivaniStore.setNightReviewEnabled(this@MainActivity, isChecked)
            }
        }
        autoSmartNoteSwitch = Switch(this).apply {
            text = "🧠 Auto-Brain Note (Bina 'yaad rakho' bole bhi important points khud note kare)"
            setTextColor(Color.WHITE)
            isChecked = ShivaniStore.isAutoSmartNoteEnabled(this@MainActivity)
            setPadding(0, 8, 0, 18)
            setOnCheckedChangeListener { _, isChecked ->
                ShivaniStore.setAutoSmartNoteEnabled(this@MainActivity, isChecked)
            }
        }
        threatRecordSwitch = Switch(this).apply {
            text = "🛡️ Threat Auto-Record (Dhamki sunte hi audio saboot record kare)"
            setTextColor(Color.WHITE)
            isChecked = ShivaniStore.isThreatRecordEnabled(this@MainActivity)
            setPadding(0, 8, 0, 18)
            setOnCheckedChangeListener { _, isChecked ->
                ShivaniStore.setThreatRecordEnabled(this@MainActivity, isChecked)
            }
        }
        liveSearchSwitch = Switch(this).apply {
            text = "🌐 Live Google Search Brain (Duniya ki taaza news, cricket, weather, har sawal)"
            setTextColor(Color.WHITE)
            isChecked = ShivaniStore.isLiveWebSearchEnabled(this@MainActivity)
            setPadding(0, 8, 0, 18)
            setOnCheckedChangeListener { _, isChecked ->
                ShivaniStore.setLiveWebSearchEnabled(this@MainActivity, isChecked)
            }
        }
        geniusBrainSwitch = Switch(this).apply {
            text = "🚀 Deep Genius Mode (OFF = Ultra-Fast Gemini 2.5 Flash | ON = Gemini 2.5 Pro)"
            setTextColor(Color.WHITE)
            isChecked = ShivaniStore.isGeniusProBrainEnabled(this@MainActivity)
            setPadding(0, 8, 0, 8)
            setOnCheckedChangeListener { _, isChecked ->
                ShivaniStore.setGeniusProBrainEnabled(this@MainActivity, isChecked)
            }
        }
        modeCard.addView(wakeWordSwitch)
        modeCard.addView(silentNoteSwitch)
        modeCard.addView(nightReviewSwitch)
        modeCard.addView(autoSmartNoteSwitch)
        modeCard.addView(threatRecordSwitch)
        modeCard.addView(liveSearchSwitch)
        modeCard.addView(geniusBrainSwitch)
        root.addView(modeCard)

        // Safety Evidence Recordings Card
        val evidenceCard = makeCard()
        evidenceCard.addView(TextView(this).apply {
            text = "🛡️ Safety Evidence (Saboot Recordings)"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 8)
        })

        evidenceSummaryText = TextView(this).apply {
            text = "Dhamki ya 'saboot record karo' sunte hi chup-chaap 3 minute ka audio record ho jayega."
            textSize = 12f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 0, 0, 14)
        }
        evidenceCard.addView(evidenceSummaryText)

        manualRecordBtn = makeButton("🔴 Abhi Saboot Record Shuru Karo", "#DC2626") {
            if (hasMicPermission()) {
                toggleManualEvidenceRecording()
            } else {
                requestNeededPermissions()
                Toast.makeText(this, "Pehle Microphone permission Allow karein!", Toast.LENGTH_SHORT).show()
            }
        }
        evidenceCard.addView(manualRecordBtn)

        evidenceListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 8, 0, 0)
        }
        evidenceCard.addView(evidenceListContainer)
        root.addView(evidenceCard)

        // Free Gemini API Key Card
        val apiCard = makeCard()
        apiCard.addView(TextView(this).apply {
            text = "🧠 Super-Brain API Key (Gemini 2.5 + Live World Search)"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 12)
        })

        apiKeyInput = EditText(this).apply {
            hint = "AIza... (aistudio.google.com se ₹0 key)"
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            setText(ShivaniStore.getApiKey(this@MainActivity))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setBackgroundColor(Color.parseColor("#0F172A"))
            setPadding(24, 24, 24, 24)
        }
        apiCard.addView(apiKeyInput)

        apiCard.addView(makeButton("💾 API Key Save Karo", "#4F46E5") {
            ShivaniStore.setApiKey(this, apiKeyInput.text.toString())
            Toast.makeText(this, "Super-Brain Gemini API Key save ho gayi!", Toast.LENGTH_SHORT).show()
        })
        apiCard.addView(makeButton("🧹 Chat Context Reset Karo", "#334155") {
            ShivaniStore.clearChatHistory(this)
            Toast.makeText(this, "Purani chat memory clear ho gayi (Saved Yaadein safe hain).", Toast.LENGTH_SHORT).show()
        })
        root.addView(apiCard)

        // Saved Important Memories Card
        val memCard = makeCard()
        memCard.addView(TextView(this).apply {
            text = "📌 Important Yaadein (Auto-Filtered)"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 12)
        })

        memoriesBox = TextView(this).apply {
            text = "Abhi koi important baat save nahi hai."
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            setLineSpacing(6f, 1.15f)
        }
        memCard.addView(memoriesBox)

        memCard.addView(makeButton("🔔 Abhi 10 PM Review Shuru Karo (Voice)", "#0D9488") {
            if (hasMicPermission()) {
                triggerNightReviewNow()
            } else {
                requestNeededPermissions()
                Toast.makeText(this, "Pehle Microphone permission Allow karein!", Toast.LENGTH_SHORT).show()
            }
        })

        memCard.addView(makeButton("🗑️ Yaadein Saaf Karo", "#7F1D1D") {
            ShivaniStore.clearMemories(this)
            refreshDashboard()
            Toast.makeText(this, "Yaadein saaf kar di gayi.", Toast.LENGTH_SHORT).show()
        })
        root.addView(memCard)

        setContentView(scroll)
    }

    private fun makeCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 32, 36, 32)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#131326"))
                cornerRadius = 32f
                setStroke(2, Color.parseColor("#26264A"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 26)
            }
        }
    }

    private fun makeButton(label: String, hexColor: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            isAllCaps = false
            textSize = 14f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor(hexColor))
                cornerRadius = 26f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 12, 0, 18)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun refreshDashboard() {
        val running = ShivaniStore.isServiceRunning(this)
        val recordingNow = ShivaniStore.isRecordingEvidence(this)
        statusText.text = when {
            recordingNow -> "🔴 SAFETY RECORDING CHALU HAI (Audio Saboot Save Ho Raha Hai)\n${ShivaniStore.getLastLog(this)}"
            running -> "🟢 24/7 ACTIVE (YouTube & Lock-Screen Ready)\n${ShivaniStore.getLastLog(this)}"
            else -> "⚪ Band hai\n${ShivaniStore.getLastLog(this)}"
        }
        startStopBtn.text = if (running) "⏹ Background Service Band Karo" else "▶ Start 24/7 Background Service"
        manualRecordBtn.text = if (recordingNow) "⏹ Saboot Recording Roko & Save Karo" else "🔴 Abhi Saboot Record Shuru Karo"

        val memories = ShivaniStore.getMemories(this)
        val pendingCount = ShivaniStore.getPendingMemories(this).size
        val keptCount = memories.size - pendingCount
        memoriesBox.text = if (memories.isEmpty()) {
            "Abhi koi important baat save nahi hai.\nBolo: \"Ise yaad rakho Shivani\" ya \"Shivani yaad rakhna...\"\nRaat 10 baje ke baad Shivani sab remind karegi!"
        } else {
            "⏳ 10 PM Review Pending: $pendingCount  |  📌 Permanent: $keptCount\n\n" +
                memories.joinToString("\n\n") { "• $it" }
        }

        refreshEvidenceList()
    }

    private fun refreshEvidenceList() {
        val records = ShivaniStore.getEvidenceRecords(this)
        val signature = "${records.joinToString("|") { it.id }}_${playingFilePath ?: ""}"
        if (signature == lastEvidenceSignature) return
        lastEvidenceSignature = signature

        evidenceListContainer.removeAllViews()
        if (records.isEmpty()) {
            evidenceSummaryText.text = "Abhi koi recording nahi hai. Dhamki sunte hi audio auto-record hoga.\nFolder: Android/data/com.shivani.companion/files/Documents/ShivaniEvidence"
            return
        }

        evidenceSummaryText.text = "Total ${records.size} audio saboot safe hain (.m4a files).\nFolder: Documents/ShivaniEvidence"

        records.forEach { rec ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(24, 20, 24, 20)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#1B1A33"))
                    cornerRadius = 22f
                    setStroke(1, Color.parseColor("#334155"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 14) }
            }

            row.addView(TextView(this).apply {
                text = "🎙️ ${rec.fileName}  (${rec.durationSec}s)"
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
            })
            row.addView(TextView(this).apply {
                text = "${rec.dateTag} • Trigger: \"${rec.triggerText.take(65)}\""
                textSize = 11f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, 4, 0, 10)
            })

            val btnRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            val isPlayingThis = playingFilePath == rec.filePath
            val playBtn = Button(this).apply {
                text = if (isPlayingThis) "⏹ Stop" else "▶ Suno (Play)"
                textSize = 12f
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (isPlayingThis) "#F59E0B" else "#059669"))
                    cornerRadius = 18f
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(0, 0, 12, 0)
                }
                setOnClickListener { playOrStopEvidence(rec.filePath) }
            }
            val delBtn = Button(this).apply {
                text = "🗑️ Delete"
                textSize = 12f
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#7F1D1D"))
                    cornerRadius = 18f
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (playingFilePath == rec.filePath) stopPlayback()
                    ShivaniStore.deleteEvidenceRecord(this@MainActivity, rec.id)
                    lastEvidenceSignature = ""
                    refreshEvidenceList()
                    Toast.makeText(this@MainActivity, "Recording delete kar di gayi.", Toast.LENGTH_SHORT).show()
                }
            }
            btnRow.addView(playBtn)
            btnRow.addView(delBtn)
            row.addView(btnRow)
            evidenceListContainer.addView(row)
        }
    }

    private fun playOrStopEvidence(filePath: String) {
        if (playingFilePath == filePath) {
            stopPlayback()
            return
        }
        stopPlayback()
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                start()
                setOnCompletionListener {
                    stopPlayback()
                }
            }
            playingFilePath = filePath
            lastEvidenceSignature = ""
            refreshEvidenceList()
        } catch (e: Exception) {
            stopPlayback()
            Toast.makeText(this, "Audio play nahi ho paya.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopPlayback() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        playingFilePath = null
        lastEvidenceSignature = ""
        if (::evidenceListContainer.isInitialized) refreshEvidenceList()
    }

    private fun toggleManualEvidenceRecording() {
        val action = if (ShivaniStore.isRecordingEvidence(this)) {
            ShivaniForegroundService.ACTION_STOP_EVIDENCE_RECORD
        } else {
            ShivaniForegroundService.ACTION_START_EVIDENCE_RECORD
        }
        val intent = Intent(this, ShivaniForegroundService::class.java).apply {
            this.action = action
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        ShivaniStore.setServiceRunning(this, true)
        refreshDashboard()
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun requestNeededPermissions() {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), PERM_REQUEST_CODE)
        }
    }

    private fun openBatteryOptimizationSettings() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Battery pehle se Unrestricted hai! ✅", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun startShivaniService() {
        val intent = Intent(this, ShivaniForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        ShivaniStore.setServiceRunning(this, true)
        refreshDashboard()
        Toast.makeText(this, "Shivani ab YouTube aur Lock Screen par bhi sunegi!", Toast.LENGTH_LONG).show()
    }

    private fun stopShivaniService() {
        stopService(Intent(this, ShivaniForegroundService::class.java))
        ShivaniStore.setServiceRunning(this, false)
        refreshDashboard()
    }

    private fun triggerNightReviewNow() {
        val intent = Intent(this, ShivaniForegroundService::class.java).apply {
            action = ShivaniForegroundService.ACTION_START_NIGHT_REVIEW
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        ShivaniStore.setServiceRunning(this, true)
        refreshDashboard()
        Toast.makeText(this, "Shivani ab important baatein sunayegi — 'Yaad rakho' ya 'Hata do' bolo!", Toast.LENGTH_LONG).show()
    }
}

// ============================================================================
// 3. 24/7 FOREGROUND MICROPHONE SERVICE (YOUTUBE + LOCK-SCREEN READY)
// ============================================================================
class ShivaniForegroundService : Service(), TextToSpeech.OnInitListener {

    companion object {
        private const val CHANNEL_ID = "shivani_247_listener_channel"
        private const val NOTIF_ID = 4001
        const val ACTION_STOP_SERVICE = "com.shivani.companion.STOP_SERVICE"
        const val ACTION_TOGGLE_SILENT = "com.shivani.companion.TOGGLE_SILENT"
        const val ACTION_START_NIGHT_REVIEW = "com.shivani.companion.START_NIGHT_REVIEW"
        const val ACTION_START_EVIDENCE_RECORD = "com.shivani.companion.START_EVIDENCE_RECORD"
        const val ACTION_STOP_EVIDENCE_RECORD = "com.shivani.companion.STOP_EVIDENCE_RECORD"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val aiExecutor = Executors.newSingleThreadExecutor()
    private val smartNoteExecutor = Executors.newSingleThreadExecutor()

    private var wakeLock: PowerManager.WakeLock? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var isSpeaking = false
    private var isServiceDestroyed = false

    // Auto Threat / Safety Evidence Audio Recorder State
    private var mediaRecorder: MediaRecorder? = null
    private var isRecordingEvidence = false
    private var currentEvidenceFile: File? = null
    private var currentEvidenceTrigger: String = ""
    private var evidenceStartTimeMs: Long = 0L
    private val evidenceAutoStopMs = 180_000L // 3 minutes per safety clip
    private val evidenceAutoStopRunnable = Runnable { stopEvidenceRecording(autoStopped = true) }

    // Audio Ducking: Jab Shivani bole toh YouTube ki awaaz thodi kam ho aur baad mein wapas normal ho
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    // Full-Sentence Buffer (Taaki Shivani baat ke beech mein na toke)
    private var sentenceBuffer = StringBuilder()
    private val commitDelayMs = 2400L
    private val commitRunnable = Runnable { commitBufferedSpeech() }

    // Raat 10:00 PM Interactive Voice Review State (Keep vs Delete)
    private var isNightReviewActive = false
    private val reviewQueue = mutableListOf<MemoryItem>()
    private var currentReviewItem: MemoryItem? = null
    private var reviewKeptCount = 0
    private var reviewDeletedCount = 0
    private var pendingManualReviewStart = false

    // Rolling Short-Term Memory Buffer (RAM only, last 90 seconds)
    // Taaki jab aap kisi baat ke baad sirf "Ise yaad rakho Shivani" bolein, toh use pichli baat yaad rahe!
    private data class RecentSpeechChunk(val text: String, val timestampMs: Long)
    private val recentHeardBuffer = mutableListOf<RecentSpeechChunk>()
    private val recentBufferWindowMs = 90_000L

    private val wakeWordRegex = Regex("(shivani|shiwani|siwani|shibani|शिवानी|शिवांनी|सीवानी)", RegexOption.IGNORE_CASE)
    private val explicitRememberRegex = Regex(
        "(yaad rakh lena|yaad rakhna|yaad rakho|yaad rakh|yad rakh lena|yad rakhna|yad rakho|yad rakh|note kar lena|note kar lo|note karo|note kar|save kar lena|save kar lo|save karo|save kar|bhoolna mat|bhulna mat|याद रख लेना|याद रखना|याद रखो|याद रख|नोट कर लो|नोट करो|नोट कर|सेव कर लो|सेव करो|सेव कर|भूलना मत)",
        RegexOption.IGNORE_CASE
    )
    private val rememberFillerRegex = Regex(
        "(\\b(ise|isse|isko|yeh|ye|is baat ko|woh baat|wo baat|this|that|please|plz|zara|jara|toh|bhi)\\b|(?:^|\\s)(इसे|इसको|यह|ये|इस बात को|वो बात|जरा|तो|भी)(?=\\s|$))",
        RegexOption.IGNORE_CASE
    )
    private val importantFactRegex = Regex(
        "(mera naam|birthday|number|meeting|gym|doctor|medicine|dawai|office|paisa|paise|rupaye|udhaar|bill|rent|emi|payment|transfer|ticket|flight|train|address|pin|password|deadline|project|interview|exam|appointment|hospital|bank|document|passport|license|booking|deliver|parcel|kal |parso |baje|karna hai|jana hai|jaana hai|milna hai|bhejna hai|dena hai|lena hai|call karna|laana hai|मेरा नाम|मीटिंग|जिम|डॉक्टर|दवाई|पैसे|रुपये|उधार|बिल|किराया|टिकट|ऑफिस|इंटरव्यू|एग्जाम|अस्पताल|बैंक|कल |परसों |बजे|करना है|जाना है|मिलना है|भेजना है|देना है|लेना है)",
        RegexOption.IGNORE_CASE
    )
    private val casualNoiseRegex = Regex(
        "^(hi+|hello+|hey+|haan|han|hm+|hmm+|ok+|okay|theek|thik|achha|accha|acha|bye|thanks|thank you|shukriya|haha|nice|cool|good|suno|sun|kya|kyun|nahi|nahin|हाँ|हां|हम्म|ठीक है|अच्छा|हैलो|हाय|बाय|शुक्रिया|क्या|नहीं)[\\s!?.।]*$",
        RegexOption.IGNORE_CASE
    )
    private var lastAutoBrainApiCallMs = 0L

    // Voice commands for 10 PM review: "yaad rakho" vs "hata do"
    private val keepCommandRegex = Regex("(yaad rakh|rakho|rakh lo|rakh le|save|keep|haan|han|yes|theek|thik|pakka|याद रख|रखो|रख लो|रख ले|हाँ|हां|सेव|पक्का)", RegexOption.IGNORE_CASE)
    private val deleteCommandRegex = Regex("(hata do|hata de|hatao|delete|remove|bhool ja|bhul ja|mat rakh|nahi|nahin|no|chhod|हटा दो|हटा दे|हटाओ|डिलीट|भूल जा|मत रख|नहीं)", RegexOption.IGNORE_CASE)
    private val keepAllCommandRegex = Regex("(sab yaad rakh|sab rakho|saari rakho|sab save|keep all|सब याद रख|सब रखो|सारी रखो)", RegexOption.IGNORE_CASE)
    private val deleteAllCommandRegex = Regex("(sab hata|sab delete|saari hata|delete all|baki sab hata|baaki hata|सब हटा|सब डिलीट|सारी हटा|बाकी हटा)", RegexOption.IGNORE_CASE)
    private val stopReviewRegex = Regex("(baad mein|bad me|ruk jao|band karo|stop review|abhi nahi|बाद में|रुक जाओ|बंद करो|अभी नहीं)", RegexOption.IGNORE_CASE)
    private val triggerReviewVoiceRegex = Regex("(10 baje|das baje|review shuru|important baatein sunao|aaj ki baatein|दस बजे|10 बजे|रिव्यू शुरू|इंपॉर्टेंट बातें)", RegexOption.IGNORE_CASE)

    // Threat, intimidation, distress & manual safety evidence triggers (Hindi + Hinglish + English)
    private val threatTriggerRegex = Regex(
        "(jaan se maar|maar dunga|maar dalunga|maar denge|dekh lunga|dekh lenge|chhodunga nahi|chhodenge nahi|dhamki|blackmail|barbaad kar|barbad kar|haddi tod|pata nahi main kaun|paise de warna|bachao|help me|kill you|hurt you|destroy you|saboot record|evidence record|record kar lo|जान से मार|मार दूंगा|मार डालूंगा|देख लूंगा|छोडूंगा नहीं|धमकी|बर्बाद कर|बचाओ|सबूत रिकॉर्ड|रिकॉर्ड कर लो)",
        RegexOption.IGNORE_CASE
    )

    /**
     * Har 1 minute check karta hai: kya raat ke 10:00 PM (22:00) baj gaye hain?
     * Raat 10 baje ke baad roz 1 baar apne aap saari pending important baatein remind karegi!
     */
    private val nightReviewCheckRunnable = object : Runnable {
        override fun run() {
            if (isServiceDestroyed) return
            try {
                if (ShivaniStore.isNightReviewEnabled(this@ShivaniForegroundService) &&
                    !isNightReviewActive && !isSpeaking && ttsReady
                ) {
                    val cal = Calendar.getInstance()
                    val hour = cal.get(Calendar.HOUR_OF_DAY)
                    val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.time)
                    val lastDone = ShivaniStore.getLastNightReviewDate(this@ShivaniForegroundService)

                    if (hour >= 22 && todayKey != lastDone) {
                        val pending = ShivaniStore.getPendingMemories(this@ShivaniForegroundService)
                        if (pending.isNotEmpty()) {
                            ShivaniStore.setLastNightReviewDate(this@ShivaniForegroundService, todayKey)
                            startNightReviewSession(autoTriggered = true)
                        }
                    }
                }
            } catch (_: Exception) {
            }
            mainHandler.postDelayed(this, 60_000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceDestroyed = false
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createNotificationChannel()

        // Step 1: Start Foreground Service with MICROPHONE type (Android 14+ mandatory)
        val notif = buildNotification("Shivani background mein sun rahi hai...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        // Step 2: Acquire Partial WakeLock so CPU & Mic keep working when screen is locked
        acquirePartialWakeLock()

        // Step 3: Initialize Indian Female TTS Engine
        tts = TextToSpeech(this, this)

        // Step 4: Start continuous speech recognition & 10:00 PM daily review scheduler
        ShivaniStore.setServiceRunning(this, true)
        ShivaniStore.setRecordingEvidence(this, false)
        ShivaniStore.setLastLog(this, "🎤 Background mein sun rahi hoon (Threat Guard & 10 PM Review ON)")
        mainHandler.postDelayed({ startListeningSafely() }, 400)
        mainHandler.postDelayed(nightReviewCheckRunnable, 15_000L)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                if (isRecordingEvidence) stopEvidenceRecording(autoStopped = false)
                ShivaniStore.setServiceRunning(this, false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_SILENT -> {
                val next = !ShivaniStore.isSilentNoteMode(this)
                ShivaniStore.setSilentNoteMode(this, next)
                updateNotification(
                    if (next) "🤫 Silent Note ON — chup-chaap important baatein save hongi"
                    else "🎤 Wake Word ON — \"Shivani\" bolne par reply karegi"
                )
            }
            ACTION_START_NIGHT_REVIEW -> {
                if (ttsReady) {
                    startNightReviewSession(autoTriggered = false)
                } else {
                    pendingManualReviewStart = true
                }
            }
            ACTION_START_EVIDENCE_RECORD -> {
                startEvidenceRecording("Manual Safety Record")
            }
            ACTION_STOP_EVIDENCE_RECORD -> {
                stopEvidenceRecording(autoStopped = false)
            }
        }
        // START_STICKY ensures Android restarts the service if memory gets low
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isServiceDestroyed = true
        mainHandler.removeCallbacksAndMessages(null)
        if (isRecordingEvidence) {
            stopEvidenceRecording(autoStopped = false)
        }
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        abandonYouTubeDucking()
        releasePartialWakeLock()
        ShivaniStore.setServiceRunning(this, false)
        aiExecutor.shutdownNow()
        smartNoteExecutor.shutdownNow()
        super.onDestroy()
    }

    // ------------------------------------------------------------------------
    // WAKE LOCK (KEEPS SERVICE ALIVE WHEN PHONE IS LOCKED)
    // ------------------------------------------------------------------------
    private fun acquirePartialWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Shivani::BackgroundMicLock").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {
        }
    }

    private fun releasePartialWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    // ------------------------------------------------------------------------
    // FOREGROUND NOTIFICATION WITH QUICK CONTROLS
    // ------------------------------------------------------------------------
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Shivani 24/7 Listener",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Shivani listening while YouTube is open or screen is locked"
                setSound(null, null)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusLine: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleSilentIntent = PendingIntent.getService(
            this, 1,
            Intent(this, ShivaniForegroundService::class.java).apply { action = ACTION_TOGGLE_SILENT },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, ShivaniForegroundService::class.java).apply { action = ACTION_STOP_SERVICE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val reviewIntent = PendingIntent.getService(
            this, 3,
            Intent(this, ShivaniForegroundService::class.java).apply { action = ACTION_START_NIGHT_REVIEW },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopRecordIntent = PendingIntent.getService(
            this, 4,
            Intent(this, ShivaniForegroundService::class.java).apply { action = ACTION_STOP_EVIDENCE_RECORD },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val silentLabel = if (ShivaniStore.isSilentNoteMode(this)) "Silent: ON" else "Silent: OFF"

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(if (isRecordingEvidence) "🛡️ Shivani Safety Recording Active" else "✨ Shivani Active (Background)")
            .setContentText(statusLine)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (isRecordingEvidence) {
            builder.addAction(0, "⏹ Stop Record", stopRecordIntent)
        } else {
            builder.addAction(0, silentLabel, toggleSilentIntent)
            builder.addAction(0, "10PM Review", reviewIntent)
        }
        builder.addAction(0, "Stop", stopIntent)
        return builder.build()
    }

    private fun updateNotification(statusLine: String) {
        ShivaniStore.setLastLog(this, statusLine)
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(statusLine))
    }

    // ------------------------------------------------------------------------
    // CONTINUOUS SPEECH RECOGNITION + FULL-SENTENCE WAIT BUFFER
    // ------------------------------------------------------------------------
    private fun startListeningSafely() {
        if (isServiceDestroyed || isSpeaking || isRecordingEvidence) return

        mainHandler.post {
            try {
                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                        setRecognitionListener(recognitionListener)
                    }
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    // Longer silence tolerance so Android doesn't cut you off mid-sentence
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                }
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                restartListeningWithDelay(1500L)
            }
        }
    }

    private fun restartListeningWithDelay(delayMs: Long) {
        if (isServiceDestroyed || isSpeaking || isRecordingEvidence) return
        mainHandler.removeCallbacks { startListeningSafely() }
        mainHandler.postDelayed({ startListeningSafely() }, delayMs)
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull()?.trim() ?: return
            if (partial.isNotEmpty()) {
                // Instant Safety Check: Dhamki sunte hi bina wait kiye chup-chaap audio record shuru karo!
                if (ShivaniStore.isThreatRecordEnabled(this@ShivaniForegroundService) &&
                    !isRecordingEvidence &&
                    threatTriggerRegex.containsMatchIn(partial)
                ) {
                    mainHandler.removeCallbacks(commitRunnable)
                    sentenceBuffer.setLength(0)
                    startEvidenceRecording(partial)
                    return
                }
                // Reset commit timer while user is still talking
                mainHandler.removeCallbacks(commitRunnable)
                mainHandler.postDelayed(commitRunnable, commitDelayMs)
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = matches?.firstOrNull()?.trim()
            if (!text.isNullOrEmpty()) {
                if (sentenceBuffer.isNotEmpty()) sentenceBuffer.append(" ")
                sentenceBuffer.append(text)
                // Wait 2.4s to make sure the user finished their full sentence
                mainHandler.removeCallbacks(commitRunnable)
                mainHandler.postDelayed(commitRunnable, commitDelayMs)
            }
            restartListeningWithDelay(250L)
        }

        override fun onError(error: Int) {
            // Recreate recognizer cleanly if stuck; never stop background listening
            val delay = when (error) {
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1200L
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 350L
                else -> 1500L
            }
            if (error == SpeechRecognizer.ERROR_CLIENT || error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                try {
                    speechRecognizer?.destroy()
                    speechRecognizer = null
                } catch (_: Exception) {
                }
            }
            restartListeningWithDelay(delay)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    // ------------------------------------------------------------------------
    // WAKE WORD CHECK, SILENT NOTE FILTER & AI RESPONSE
    // ------------------------------------------------------------------------
    private fun commitBufferedSpeech() {
        val fullUtterance = sentenceBuffer.toString().trim()
        sentenceBuffer.setLength(0)
        if (fullUtterance.isEmpty() || isRecordingEvidence) return

        // 0A. Highest Priority Safety Guard: Threat / Dhamki sunte hi silent audio saboot record!
        if (ShivaniStore.isThreatRecordEnabled(this) && threatTriggerRegex.containsMatchIn(fullUtterance)) {
            startEvidenceRecording(fullUtterance)
            return
        }

        // 0B. Raat 10 PM Review Mode active hai toh bina "Shivani" bole seedha "yaad rakho" / "hata do" sunegi!
        if (isNightReviewActive) {
            handleNightReviewVoiceAnswer(fullUtterance)
            return
        }

        val silentMode = ShivaniStore.isSilentNoteMode(this)
        val wakeOnly = ShivaniStore.isWakeWordOnly(this)
        val hasWakeWord = wakeWordRegex.containsMatchIn(fullUtterance)

        // 1. Silent Note Mode: never interrupt unless explicitly called "Shivani"
        if (silentMode && !hasWakeWord) {
            recordInRecentBuffer(fullUtterance)
            if (explicitRememberRegex.containsMatchIn(fullUtterance)) {
                val cleanFact = cleanRememberText(fullUtterance)
                val toSave = if (cleanFact.length >= 4) cleanFact else getRecentHeardContext(excludeLast = true)
                if (toSave.isNotEmpty() && ShivaniStore.addMemory(this, toSave, markPermanent = false)) {
                    updateNotification("🤫 Saved (10 PM remind): ${toSave.take(40)}")
                }
            } else if (ShivaniStore.isAutoSmartNoteEnabled(this)) {
                analyzeAndAutoNoteInBackground(fullUtterance)
            }
            return
        }

        // 2. Strict Wake Word Mode: reply sirf "Shivani" bolne par karegi,
        // lekin agar user "yaad rakho" bolna bhool jaye toh bhi Auto-Brain chup-chaap important points note karega!
        if (wakeOnly && !hasWakeWord) {
            recordInRecentBuffer(fullUtterance)
            if (ShivaniStore.isAutoSmartNoteEnabled(this)) {
                analyzeAndAutoNoteInBackground(fullUtterance)
            }
            return
        }

        val cleanedQuery = fullUtterance.replace(wakeWordRegex, " ").replace(Regex("\\s+"), " ").trim()
        if (cleanedQuery.isEmpty()) {
            speakReply("Haan bolo, main sun rahi hoon!")
            return
        }

        // Voice command se kabhi bhi 10 PM review shuru kar sakte hain
        if (triggerReviewVoiceRegex.containsMatchIn(cleanedQuery)) {
            startNightReviewSession(autoTriggered = false)
            return
        }

        // Explicit "Ise yaad rakho Shivani" / "Shivani yaad rakhna..." -> Direct 10:00 PM Reminder Queue!
        if (explicitRememberRegex.containsMatchIn(cleanedQuery)) {
            handleExplicitRememberCommand(cleanedQuery)
            return
        }

        // Normal baat-cheet ko bhi temporary buffer mein rakho aur Auto-Brain se important points filter karo
        recordInRecentBuffer(cleanedQuery)
        if (ShivaniStore.isAutoSmartNoteEnabled(this)) {
            analyzeAndAutoNoteInBackground(cleanedQuery)
        }

        updateNotification("💭 Soch rahi hoon: ${cleanedQuery.take(35)}...")
        fetchAiReplyAsync(cleanedQuery)
    }

    /**
     * AUTO-BRAIN PASSIVE IMPORTANT POINT DETECTOR:
     * Agar user "Shivani yaad rakho" bolna bhool bhi jaye, toh bhi background mein
     * bina beech mein bole (zero interruption) zaroori baat filter karke 10:00 PM review list mein save karta hai.
     * - Gemini API key hone par: Real AI brain casual/YouTube noise chhaan kar sirf 1 crisp important point nikaalta hai.
     * - Bina API key ke: Smart local Hinglish/Hindi commitment, money, date/time & fact detector kaam karta hai.
     */
    private fun analyzeAndAutoNoteInBackground(rawUtterance: String) {
        val text = rawUtterance.trim()
        if (text.length < 10 || casualNoiseRegex.matches(text)) return

        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val hasNumberOrTime = Regex("\\d+").containsMatchIn(text)
        val hasLocalSignal = importantFactRegex.containsMatchIn(text)

        // Chhote random words (bina number ya keyword ke) ignore karo taaki battery aur quota bache
        if (words.size < 4 && !hasLocalSignal && !hasNumberOrTime) return

        smartNoteExecutor.execute {
            if (isServiceDestroyed) return@execute

            val apiKey = ShivaniStore.getApiKey(this)
            val now = System.currentTimeMillis()
            var extractedNote: String? = null

            // Step 1: Gemini AI Brain se smart filter (cooldown 6s taaki API spam na ho)
            if (apiKey.isNotEmpty() && (now - lastAutoBrainApiCallMs >= 6_000L)) {
                lastAutoBrainApiCallMs = now
                val aiVerdict = callGeminiSmartNoteFilter(apiKey, text)
                if (aiVerdict != null) {
                    if (aiVerdict.equals("IGNORE", ignoreCase = true) || aiVerdict.startsWith("IGNORE", ignoreCase = true)) {
                        return@execute // AI brain ne confirm kiya ki casual/faltu baat hai — skip!
                    }
                    extractedNote = aiVerdict
                }
            }

            // Step 2: Offline / Fallback Local Smart Heuristic (jab API key na ho ya internet slow ho)
            if (extractedNote == null) {
                val isStrongLocalFact = hasLocalSignal && (words.size >= 4 || hasNumberOrTime)
                if (!isStrongLocalFact) return@execute
                extractedNote = cleanRememberText(text).ifEmpty { text }
            }

            val finalNote = extractedNote.trim().take(140)
            if (finalNote.length >= 6 && ShivaniStore.addMemory(this, finalNote, markPermanent = false)) {
                mainHandler.post {
                    if (!isSpeaking && !isRecordingEvidence) {
                        updateNotification("🧠 Auto-Noted (10 PM): ${finalNote.take(40)}")
                    }
                }
            }
        }
    }

    /**
     * Gemini ko passive overheard speech bhej kar poochta hai: kya yeh sach mein
     * raat 10 baje remind karne layak important point hai, ya casual baat / YouTube noise hai?
     */
    private fun callGeminiSmartNoteFilter(apiKey: String, utterance: String): String? {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7000
                readTimeout = 9000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            val filterPrompt = """
                You are Shivani's strict silent background memory filter for an Indian user.
                Analyze the overheard Hindi/Hinglish/English speech below.
                Save ONLY genuinely important personal, practical, or custom knowledge points the user would want remembered or reminded about at 10 PM:
                - Tasks, commitments, meetings, appointments, travel/tickets, deadlines
                - Money, udhaar, bills, rent, payments, business rates/prices, numbers to remember
                - Important personal facts, names, phone/addresses, health/medicine, promises
                - Any custom knowledge, study facts, notes, or information the user wants Shivani to retain
                IGNORE casual chitchat, jokes, greetings, generic opinions, YouTube/TV video dialogue, or incomplete fragments.
                Rules:
                - If important: reply with ONLY ONE crisp summary sentence in Hinglish (max 18 words, no bullets/markdown).
                - If NOT important: reply with ONLY the exact word: IGNORE
            """.trimIndent()

            val body = JSONObject().apply {
                put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", filterPrompt))))
                put("contents", JSONArray().put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", "Speech: \"$utterance\"")))
                }))
                put("generationConfig", JSONObject().put("maxOutputTokens", 45).put("temperature", 0.1))
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }

            if (conn.responseCode in 200..299) {
                val responseStr = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val json = JSONObject(responseStr)
                json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.replace(Regex("[\"*•\\n\\r]"), " ")
                    ?.replace(Regex("\\s+"), " ")
                    ?.trim()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    // ------------------------------------------------------------------------
    // GEMINI SUPER-BRAIN (WORLD KNOWLEDGE + LIVE GOOGLE SEARCH + 500 FACT VAULT)
    // ------------------------------------------------------------------------
    private fun fetchAiReplyAsync(query: String) {
        aiExecutor.execute {
            if (isServiceDestroyed) return@execute
            val apiKey = ShivaniStore.getApiKey(this)
            val reply = if (apiKey.isNotEmpty()) {
                callGeminiWorldBrain(apiKey, query) ?: buildLocalReply(query)
            } else {
                buildLocalReply(query)
            }

            // Conversation context save karo taaki follow-up sawalon mein poora dhyan rahe
            ShivaniStore.appendChatTurn(this, "user", query)
            ShivaniStore.appendChatTurn(this, "model", reply)

            mainHandler.post {
                if (!isServiceDestroyed && !isRecordingEvidence) {
                    updateNotification("🗣️ Shivani: ${reply.take(45)}")
                    speakReply(reply)
                }
            }
        }
    }

    /**
     * Shivani ka Super-Brain:
     * 1. Gemini 2.5 Flash (ultra-fast) ya Gemini 2.5 Pro (deep genius) use karta hai.
     * 2. Live Google Search Grounding (`google_search`) ke saath duniya ki har taaza khabar,
     *    GK, science, business, coding, health info, maths, cricket, weather sab ka exact jawab deta hai.
     * 3. User ki save ki hui sabhi jankari/memories aur recent chat history ko context mein jodta hai.
     */
    private fun callGeminiWorldBrain(apiKey: String, userQuery: String): String? {
        val usePro = ShivaniStore.isGeniusProBrainEnabled(this)
        val modelName = if (usePro) "gemini-2.5-pro" else "gemini-2.5-flash"
        val useLiveSearch = ShivaniStore.isLiveWebSearchEnabled(this)

        // First try with Live Google Search Grounding if enabled; fallback smoothly without tool if quota/error occurs
        if (useLiveSearch) {
            val groundedReply = executeGeminiRequest(apiKey, modelName, userQuery, includeGoogleSearch = true)
            if (!groundedReply.isNullOrBlank()) return groundedReply
        }
        return executeGeminiRequest(apiKey, modelName, userQuery, includeGoogleSearch = false)
    }

    private fun executeGeminiRequest(
        apiKey: String,
        modelName: String,
        userQuery: String,
        includeGoogleSearch: Boolean
    ): String? {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 9000
                readTimeout = 16000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            val nowStr = SimpleDateFormat("EEEE, dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
            val relevantMemories = ShivaniStore.getRelevantMemoriesForQuery(this, userQuery, limit = 25)
            val memoryBlock = if (relevantMemories.isEmpty()) {
                "No saved personal knowledge yet."
            } else {
                relevantMemories.joinToString("\n") { m ->
                    val status = if (m.kept) "Permanent" else "Today's Note"
                    "- [$status | ${m.dateTag}] ${m.text}"
                }
            }

            val systemPrompt = """
                You are Shivani, an ultra-intelligent, super-fast personal AI companion for an Indian user (as smart and knowledgeable as Gemini).
                Current local date & time: $nowStr (India).
                Capabilities:
                - You can accurately answer ANY question in the world: science, history, tech, coding, business, finance, sports, news, daily life, study, recipes, travel, general knowledge, and personal advice.
                - You have full access to the user's saved personal facts & custom knowledge vault below. Always prioritize the user's saved facts when they ask about anything they told you earlier!
                - Reply in natural, clear, friendly spoken Hinglish (or match the user's Hindi/English language).
                - Voice-first style: Give direct, accurate, crisp answers (usually 2 to 4 short sentences, or slightly more only if the user asks for a detailed explanation).
                - NEVER use markdown symbols like **, *, #, or bullet points because your answer is spoken aloud via Text-to-Speech.

                User's Saved Knowledge & Important Memories:
                $memoryBlock
            """.trimIndent()

            val contentsArr = JSONArray()
            val recentTurns = ShivaniStore.getChatHistory(this).takeLast(10)
            for ((role, msg) in recentTurns) {
                contentsArr.put(JSONObject().apply {
                    put("role", if (role == "model") "model" else "user")
                    put("parts", JSONArray().put(JSONObject().put("text", msg)))
                })
            }
            contentsArr.put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userQuery)))
            })

            val body = JSONObject().apply {
                put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                put("contents", contentsArr)
                if (includeGoogleSearch) {
                    put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
                }
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.55)
                    put("maxOutputTokens", 380)
                })
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }

            if (conn.responseCode in 200..299) {
                val responseStr = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val json = JSONObject(responseStr)
                val parts = json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")

                if (parts != null) {
                    val sb = StringBuilder()
                    for (i in 0 until parts.length()) {
                        val txt = parts.optJSONObject(i)?.optString("text", "") ?: ""
                        if (txt.isNotEmpty()) sb.append(txt).append(" ")
                    }
                    sb.toString()
                        .replace(Regex("[*_#`•]"), "")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                } else null
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    // ------------------------------------------------------------------------
    // ROLLING 90-SEC CONTEXT BUFFER & "ISE YAAD RAKHO SHIVANI" HANDLER
    // ------------------------------------------------------------------------
    private fun recordInRecentBuffer(text: String) {
        val clean = text.trim()
        if (clean.length < 3) return
        val now = System.currentTimeMillis()
        recentHeardBuffer.removeAll { (now - it.timestampMs) > recentBufferWindowMs }
        recentHeardBuffer.add(RecentSpeechChunk(clean, now))
        if (recentHeardBuffer.size > 12) recentHeardBuffer.removeAt(0)
    }

    private fun getRecentHeardContext(excludeLast: Boolean): String {
        val now = System.currentTimeMillis()
        recentHeardBuffer.removeAll { (now - it.timestampMs) > recentBufferWindowMs }
        val usable = if (excludeLast && recentHeardBuffer.size > 1) {
            recentHeardBuffer.dropLast(1)
        } else {
            recentHeardBuffer
        }
        return usable.takeLast(2).joinToString(". ") { it.text }.trim()
    }

    private fun cleanRememberText(raw: String): String {
        return raw
            .replace(wakeWordRegex, " ")
            .replace(explicitRememberRegex, " ")
            .replace(rememberFillerRegex, " ")
            .replace(Regex("^[,.:;!\\-\\s]+|[,.:;!\\-\\s]+$"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun handleExplicitRememberCommand(cleanedQuery: String) {
        val extracted = cleanRememberText(cleanedQuery)
        val factToSave = if (extracted.length >= 5) {
            extracted
        } else {
            getRecentHeardContext(excludeLast = false)
        }

        if (factToSave.length < 4) {
            speakReply("Kya yaad rakhna hai? Poori baat bolo, main turant save karke raat 10 baje ke baad bata dungi!")
            return
        }

        val added = ShivaniStore.addMemory(this, factToSave, markPermanent = false)
        if (added) {
            updateNotification("📌 Saved (10 PM remind): ${factToSave.take(40)}")
            speakReply("Pakka! Maine yaad rakh liya: $factToSave. Raat 10 baje ke baad aapko bata dungi!")
        } else {
            speakReply("Yeh baat pehle se meri memory mein save hai! Raat 10 baje ke baad remind kar dungi.")
        }
    }

    // ------------------------------------------------------------------------
    // RAAT 10:00 PM AUTO-REMINDER & VOICE KEEP/DELETE REVIEW
    // ------------------------------------------------------------------------
    private fun startNightReviewSession(autoTriggered: Boolean) {
        val pending = ShivaniStore.getPendingMemories(this)
        if (pending.isEmpty()) {
            if (!autoTriggered) {
                speakReply("Abhi review ke liye koi nayi pending baat nahi hai. Sab kuch pehle se organize hai!")
            }
            return
        }

        isNightReviewActive = true
        reviewQueue.clear()
        reviewQueue.addAll(pending)
        currentReviewItem = null
        reviewKeptCount = 0
        reviewDeletedCount = 0

        val intro = if (autoTriggered) {
            "Raat ke 10 baj gaye hain! Aaj ki ${pending.size} important baatein hain. Har baat ke baad bolo yaad rakho ya hata do."
        } else {
            "Chaliye aaj ki ${pending.size} important baatein review karte hain. Har baat ke baad bolo yaad rakho ya hata do."
        }
        updateNotification("🌙 10 PM Review shuru (${pending.size} baatein)")
        askNextNightReviewItem(introPrefix = intro)
    }

    private fun askNextNightReviewItem(introPrefix: String = "") {
        if (reviewQueue.isEmpty()) {
            isNightReviewActive = false
            currentReviewItem = null
            val summary = "Review poora ho gaya! Maine $reviewKeptCount baatein permanent yaad rakhi hain aur $reviewDeletedCount hata di hain."
            updateNotification("✅ 10 PM Review done ($reviewKeptCount kept, $reviewDeletedCount deleted)")
            speakReply(summary)
            return
        }

        val next = reviewQueue.removeAt(0)
        currentReviewItem = next
        val prefix = if (introPrefix.isNotEmpty()) "$introPrefix " else ""
        updateNotification("🌙 Review: ${next.text.take(42)}")
        speakReply("${prefix}Agli baat hai: ${next.text}. Ise yaad rakhoon ya hata doon?")
    }

    private fun handleNightReviewVoiceAnswer(spoken: String) {
        val item = currentReviewItem
        if (item == null) {
            isNightReviewActive = false
            return
        }

        when {
            stopReviewRegex.containsMatchIn(spoken) -> {
                isNightReviewActive = false
                currentReviewItem = null
                reviewQueue.clear()
                updateNotification("🎤 Review roka gaya — background sun rahi hoon")
                speakReply("Theek hai, baaki baatein baad mein review kar lenge!")
            }
            keepAllCommandRegex.containsMatchIn(spoken) -> {
                ShivaniStore.markMemoryKept(this, item.id)
                val extra = ShivaniStore.keepAllPendingMemories(this)
                reviewKeptCount += 1 + extra
                isNightReviewActive = false
                currentReviewItem = null
                reviewQueue.clear()
                updateNotification("📌 Sabhi baatein permanent save ho gayi")
                speakReply("Done! Maine baaki saari important baatein permanent yaad rakh li hain.")
            }
            deleteAllCommandRegex.containsMatchIn(spoken) -> {
                ShivaniStore.deleteMemory(this, item.id)
                val extra = ShivaniStore.deleteAllPendingMemories(this)
                reviewDeletedCount += 1 + extra
                isNightReviewActive = false
                currentReviewItem = null
                reviewQueue.clear()
                updateNotification("🗑️ Baaki saari pending baatein hata di gayi")
                speakReply("Done! Baaki saari pending baatein hata di gayi hain.")
            }
            deleteCommandRegex.containsMatchIn(spoken) -> {
                ShivaniStore.deleteMemory(this, item.id)
                reviewDeletedCount++
                askNextNightReviewItem(introPrefix = "Hata diya.")
            }
            keepCommandRegex.containsMatchIn(spoken) -> {
                ShivaniStore.markMemoryKept(this, item.id)
                reviewKeptCount++
                askNextNightReviewItem(introPrefix = "Permanent yaad rakh liya.")
            }
            else -> {
                speakReply("Samjhi nahi — kya ise yaad rakhoon ya hata doon?")
            }
        }
    }

    // ------------------------------------------------------------------------
    // 🛡️ SILENT AUTO THREAT / SAFETY EVIDENCE RECORDER (.m4a)
    // ------------------------------------------------------------------------
    private fun startEvidenceRecording(triggerSpeech: String) {
        if (isRecordingEvidence || isServiceDestroyed) return
        isRecordingEvidence = true
        ShivaniStore.setRecordingEvidence(this, true)
        currentEvidenceTrigger = triggerSpeech.take(120)
        evidenceStartTimeMs = System.currentTimeMillis()

        // Release mic from SpeechRecognizer immediately so MediaRecorder gets clean audio
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (_: Exception) {
            }
            try {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val outFile = File(ShivaniStore.getEvidenceDir(this), "Shivani_Saboot_$stamp.m4a")
                currentEvidenceFile = outFile

                val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(this)
                } else {
                    @Suppress("DEPRECATION")
                    MediaRecorder()
                }
                recorder.apply {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioEncodingBitRate(96000)
                    setAudioSamplingRate(44100)
                    setOutputFile(outFile.absolutePath)
                    prepare()
                    start()
                }
                mediaRecorder = recorder
                updateNotification("🔴 Chup-chaap audio saboot record ho raha hai...")
                mainHandler.removeCallbacks(evidenceAutoStopRunnable)
                mainHandler.postDelayed(evidenceAutoStopRunnable, evidenceAutoStopMs)
            } catch (e: Exception) {
                isRecordingEvidence = false
                ShivaniStore.setRecordingEvidence(this, false)
                currentEvidenceFile = null
                updateNotification("⚠️ Safety recorder busy tha — listening wapas ON")
                restartListeningWithDelay(800L)
            }
        }
    }

    private fun stopEvidenceRecording(autoStopped: Boolean) {
        if (!isRecordingEvidence) return
        mainHandler.removeCallbacks(evidenceAutoStopRunnable)
        isRecordingEvidence = false
        ShivaniStore.setRecordingEvidence(this, false)

        val savedFile = currentEvidenceFile
        val durationSec = ((System.currentTimeMillis() - evidenceStartTimeMs) / 1000L).toInt().coerceAtLeast(1)
        val trigger = currentEvidenceTrigger
        currentEvidenceFile = null

        try {
            mediaRecorder?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null

        if (savedFile != null && savedFile.exists() && savedFile.length() > 1000L) {
            val dateTag = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
            ShivaniStore.addEvidenceRecord(
                this,
                EvidenceRecord(
                    id = "ev_${System.currentTimeMillis()}",
                    fileName = savedFile.name,
                    filePath = savedFile.absolutePath,
                    dateTag = dateTag,
                    triggerText = trigger,
                    durationSec = durationSec
                )
            )
            ShivaniStore.addMemory(
                this,
                "🛡️ Safety Audio Saboot save hua (${savedFile.name}): $trigger",
                markPermanent = true
            )
            updateNotification("🛡️ Saboot save hua (${durationSec}s) — background sun rahi hoon")
        } else {
            updateNotification("🎤 Background mein sun rahi hoon")
        }

        if (!isServiceDestroyed) {
            restartListeningWithDelay(if (autoStopped) 700L else 500L)
        }
    }

    private fun buildLocalReply(query: String): String {
        val lower = query.lowercase(Locale.getDefault())
        val matchedMemories = ShivaniStore.getRelevantMemoriesForQuery(this, query, limit = 2)
        return when {
            explicitRememberRegex.containsMatchIn(lower) ->
                "Pakka! Maine yeh important baat yaad rakh li hai."
            Regex("(time|kitne baje|समय|कितने बजे)").containsMatchIn(lower) -> {
                val now = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                "Abhi $now baj rahe hain."
            }
            Regex("(date|tarikh|tareekh|aaj kaun sa din|तारीख)").containsMatchIn(lower) -> {
                val today = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
                "Aaj $today hai."
            }
            Regex("(kya yaad|yaadein|क्या याद)").containsMatchIn(lower) -> {
                val top = ShivaniStore.getMemories(this).take(3).joinToString(", ")
                if (top.isEmpty()) "Abhi koi important baat save nahi hai." else "Mujhe yeh yaad hai: $top"
            }
            matchedMemories.isNotEmpty() && query.split(Regex("\\s+")).size >= 2 ->
                "Meri saved jankari ke hisaab se mujhe yeh yaad hai: ${matchedMemories.first().text}. Duniya ke kisi bhi aur sawal ke liye app mein apni free Gemini API key save kar dein!"
            else ->
                "Duniya ke har sawal ka Super-Brain jawab paane ke liye app mein apni free Gemini API key (aistudio.google.com) save kar dein!"
        }
    }

    // ------------------------------------------------------------------------
    // INDIAN FEMALE VOICE TTS + YOUTUBE AUDIO DUCKING
    // ------------------------------------------------------------------------
    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val hindiLocale = Locale("hi", "IN")
            val res = tts?.setLanguage(hindiLocale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale("en", "IN")
            }
            tts?.setPitch(1.1f)
            tts?.setSpeechRate(1.1f)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    isSpeaking = true
                }
                override fun onDone(utteranceId: String?) {
                    isSpeaking = false
                    abandonYouTubeDucking()
                    restartListeningWithDelay(350L)
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    isSpeaking = false
                    abandonYouTubeDucking()
                    restartListeningWithDelay(500L)
                }
            })
            ttsReady = true
            if (pendingManualReviewStart) {
                pendingManualReviewStart = false
                mainHandler.postDelayed({ startNightReviewSession(autoTriggered = false) }, 300L)
            }
        }
    }

    private fun speakReply(text: String) {
        if (!ttsReady || text.isBlank()) {
            restartListeningWithDelay(300L)
            return
        }
        isSpeaking = true
        mainHandler.post {
            try { speechRecognizer?.stopListening() } catch (_: Exception) {}
        }
        requestYouTubeDucking()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "shivani_${System.currentTimeMillis()}")
    }

    /**
     * YouTube chalte waqt uski awaaz band nahi karega — sirf 2-3 second ke liye
     * halka (duck) karega taaki Shivani ki awaaz saaf sunayi de, fir YouTube normal ho jayega!
     */
    private fun requestYouTubeDucking() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .build()
            audioFocusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        }
    }

    private fun abandonYouTubeDucking() {
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
        }
    }
}
