package com.vedant.youtubetogether

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.webkit.CookieManager
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.setPadding
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import java.security.MessageDigest
import android.util.Base64
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class MainActivity : AppCompatActivity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var shakeCount = 0
    private var firstShakeAt = 0L
    private var lastShakeAt = 0L
    private var shakeArmed = true
    private var belowThresholdSince = 0L
    private val gravity = FloatArray(3)
    private var gravityInitialized = false
    private lateinit var root: FrameLayout
    private lateinit var youtube: WebView
    private lateinit var instagram: WebView
    private var instagramExitButton: TextView? = null
    private var instagramOpen = false
    private lateinit var drawer: LinearLayout
    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var messageList: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var messageInput: EditText
    private var chatButton: TextView? = null
    private var drawerOpen = false
    private var unlocked = false
    private var downX = 0f
    private var downY = 0f
    private var messageListener: ListenerRegistration? = null
    private var typingListener: ListenerRegistration? = null
    private var presenceListener: ListenerRegistration? = null
    private var typingText: TextView? = null
    private var presenceText: TextView? = null
    private var replyPreview: TextView? = null
    private var replyToId: String? = null
    private var replyToText: String? = null
    private var messageScroll: ScrollView? = null
    private var isAppInForeground = false
    private var localTyping = false
    private var lastTypingWriteAt = 0L
    private val presenceHeartbeat = object : Runnable {
        override fun run() {
            if (!isAppInForeground) return
            writePresenceOnline(true)
            handler.postDelayed(this, 20_000L)
        }
    }
    private val handler = Handler(Looper.getMainLooper())
    private val stopTyping = Runnable { setTyping(false) }
    private var typingWriteAt = 0L
    private data class ChatMessage(val id: String, val senderUid: String, val senderName: String, val body: String, val replyText: String?, val edited: Boolean, val seenBy: List<String>, val sentAtMillis: Long)
    private val messages = mutableListOf<ChatMessage>()
    private val bg = 0xFF101010.toInt()
    private val panel = 0xFF171717.toInt()
    private val white = 0xFFF5F5F5.toInt()
    private val muted = 0xFF9E9E9E.toInt()
    private val messagesRef get() = FirebaseFirestore.getInstance()
        .collection("conversations").document("together-private").collection("messages")

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = securePrefs()
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        root = FrameLayout(this).apply { setBackgroundColor(bg) }
        youtube = WebView(this).apply {
            setBackgroundColor(bg)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mediaPlaybackRequiresUserGesture = true
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            loadUrl("https://m.youtube.com/")
        }
        root.addView(youtube, FrameLayout.LayoutParams(-1, -1))
        instagram = WebView(this).apply {
            setBackgroundColor(bg)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.databaseEnabled = true
            settings.userAgentString = "Mozilla/5.0 (Linux; Android 12; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            visibility = View.GONE
        }
        root.addView(instagram, FrameLayout.LayoutParams(-1, -1))
        chatButton = TextView(this).apply {
            text = "☰"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(white)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8).toFloat()
                setColor(0xAA292929.toInt())
            }
            elevation = dp(4).toFloat()
            contentDescription = "Open chat"
            setOnClickListener { openDrawer() }
        }
        root.addView(chatButton, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.END or Gravity.BOTTOM).apply {
            rightMargin = dp(8)
            bottomMargin = dp(100)
        })
        instagramExitButton = TextView(this).apply {
            text = "BACK TO YT"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(white)
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(0xFFE53935.toInt())
            }
            elevation = dp(8).toFloat()
            visibility = View.GONE
            setOnClickListener { emergencyBackToYoutube() }
        }
        root.addView(instagramExitButton, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
            topMargin = dp(10)
            rightMargin = dp(10)
        })
        buildDrawer()
        root.addView(drawer, FrameLayout.LayoutParams((resources.displayMetrics.widthPixels * .84f).toInt(), -1, Gravity.END))
        drawer.translationX = (resources.displayMetrics.widthPixels * .84f)
        installSwipe()
        setContentView(root)
        initializeFirebaseIdentity()
    }

    private fun initializeFirebaseIdentity() {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) {
            startChatSync()
            startPresence()
            return
        }
        statusText.text = "Connecting…"
        auth.signInAnonymously().addOnCompleteListener(this) { task ->
            if (task.isSuccessful && auth.currentUser != null) {
                startChatSync()
                startPresence()
            } else {
                statusText.text = "Chat connection unavailable"
                android.util.Log.e("TogetherFirebase", "Anonymous sign-in failed", task.exception)
            }
        }
    }

    private fun startChatSync() {
        statusText.text = "Connecting to shared chat…"
        messageListener?.remove()
        messageListener = messagesRef.orderBy("createdAt", Query.Direction.ASCENDING).limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    statusText.text = if (error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED)
                        "Access is not configured yet"
                    else "Chat connection interrupted"
                    android.util.Log.e("TogetherFirebase", "Message listener failed", error)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                messages.clear()
                snapshot.documents.forEach { doc ->
                    val body = doc.getString("text") ?: return@forEach
                    messages.add(ChatMessage(
                        doc.id,
                        doc.getString("senderUid") ?: "",
                        doc.getString("senderName") ?: "Unknown",
                        body,
                        doc.getString("replyToText"),
                        doc.getBoolean("edited") ?: false,
                        (doc.get("seenBy") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                        doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                    ))
                    val currentUid = FirebaseAuth.getInstance().currentUser?.uid
                    if (currentUid != null && doc.getString("senderUid") != currentUid) {
                        doc.reference.update("seenBy", FieldValue.arrayUnion(currentUid))
                    }
                }
                statusText.text = "Live chat · messages synced"
                renderMessages()
            }
    }

    private fun sendMessage() {
        val body = messageInput.text.toString().trim()
        if (body.isEmpty()) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            statusText.text = "Connecting… try sending again"
            initializeFirebaseIdentity()
            return
        }
        if (body.length > 4000) {
            messageInput.error = "Message is too long (maximum 4000 characters)"
            return
        }
        val name = prefs.getString("display_name", "Vedant")?.take(40)?.ifBlank { "User" } ?: "User"
        val payload = hashMapOf<String, Any>(
            "senderUid" to uid,
            "senderName" to name,
            "text" to body,
            "createdAt" to FieldValue.serverTimestamp(),
            "seenBy" to listOf(uid)
        )
        if (replyToId != null && replyToText != null) {
            payload["replyToId"] = replyToId!!
            payload["replyToText"] = replyToText!!
        }
        statusText.text = "Sending…"
        val messageRef = messagesRef.document()
        messages.add(ChatMessage(messageRef.id, uid, name, body, replyToText, false, listOf(uid), System.currentTimeMillis()))
        renderMessages()
        messageInput.text.clear()
        messageRef.set(payload).addOnSuccessListener {
            replyToId = null
            replyToText = null
            updateReplyPreview()
            statusText.text = "Sent"
        }.addOnFailureListener { error ->
            messages.removeAll { it.id == messageRef.id }
            renderMessages()
            if (messageInput.text.isNullOrEmpty()) messageInput.setText(body)
            statusText.text = if (error is com.google.firebase.firestore.FirebaseFirestoreException &&
                error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED)
                "Chat access not configured"
            else "Send failed · check connection"
            android.util.Log.e("YoutubaChat", "Message send failed", error)
        }
    }

    private fun confirmClearAllChats() {
        AlertDialog.Builder(this)
            .setTitle("Clear all chats?")
            .setMessage("This will permanently delete the entire shared conversation for both phones. This cannot be undone.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear all") { _, _ -> clearAllChats() }
            .show()
    }

    private fun clearAllChats() {
        statusText.text = "Clearing shared chat…"
        val db = FirebaseFirestore.getInstance()
        messagesRef.get()
            .addOnSuccessListener { snapshot ->
                val docs = snapshot.documents
                if (docs.isEmpty()) {
                    messages.clear()
                    renderMessages()
                    statusText.text = "Chat is already empty"
                    toast("No messages to clear")
                    return@addOnSuccessListener
                }

                // Firestore batches are limited to 500 writes; use smaller
                // sequential batches for long conversations.
                fun deleteNextBatch(startIndex: Int) {
                    val endIndex = minOf(startIndex + 450, docs.size)
                    val batch = db.batch()
                    docs.subList(startIndex, endIndex).forEach { doc ->
                        batch.delete(doc.reference)
                    }
                    batch.commit()
                        .addOnSuccessListener {
                            if (endIndex < docs.size) {
                                deleteNextBatch(endIndex)
                            } else {
                                messages.clear()
                                replyToId = null
                                replyToText = null
                                updateReplyPreview()
                                renderMessages()
                                statusText.text = "Live chat · messages synced"
                                toast("All chats cleared for everyone")
                            }
                        }
                        .addOnFailureListener { error ->
                            statusText.text = "Could not clear all chats"
                            android.util.Log.e("YoutubaChat", "Clear all failed", error)
                            toast("Clear failed · check Firebase rules and connection")
                        }
                }

                deleteNextBatch(0)
            }
            .addOnFailureListener { error ->
                statusText.text = "Could not load shared chat"
                android.util.Log.e("YoutubaChat", "Could not load messages to clear", error)
                toast("Clear failed · check connection")
            }
    }

    private fun setTyping(value: Boolean) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val now = System.currentTimeMillis()

        // Avoid a Firestore write for every character, but refresh the typing
        // timestamp every 3 seconds while the user continues typing.
        if (localTyping == value && !(value && now - lastTypingWriteAt >= 3_000L)) return

        localTyping = value
        lastTypingWriteAt = now
        FirebaseFirestore.getInstance().collection("presence").document(uid)
            .set(
                mapOf(
                    "typing" to value,
                    "typingUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
    }

    private fun writePresenceOnline(online: Boolean) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseFirestore.getInstance().collection("presence").document(uid)
            .set(
                mapOf(
                    "online" to online,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "typing" to (if (online) localTyping else false),
                    "typingUpdatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
    }

    override fun onResume() {
        super.onResume()
        isAppInForeground = true
        writePresenceOnline(true)
        handler.removeCallbacks(presenceHeartbeat)
        handler.postDelayed(presenceHeartbeat, 20_000L)
        if (chatButton?.visibility == View.GONE) registerShakeListener()
    }

    private fun chooseReply(message: ChatMessage) {
        replyToId = message.id
        replyToText = message.body.take(160)
        updateReplyPreview()
        messageInput.requestFocus()
    }

    private fun updateReplyPreview() {
        val preview = replyPreview ?: return
        if (replyToId == null || replyToText.isNullOrBlank()) {
            preview.text = ""
            preview.visibility = View.GONE
        } else {
            preview.text = "Replying to: " + replyToText + "   ×"
            preview.visibility = View.VISIBLE
        }
    }

    private fun showMessageActions(message: ChatMessage) {
        val mine = message.senderUid == FirebaseAuth.getInstance().currentUser?.uid
        val actions = if (mine) arrayOf("Reply", "Edit", "Unsend") else arrayOf("Reply")
        AlertDialog.Builder(this).setItems(actions) { _, which ->
            when (actions[which]) {
                "Reply" -> chooseReply(message)
                "Edit" -> editMessage(message)
                "Unsend" -> AlertDialog.Builder(this).setMessage("Unsend this message?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Unsend") { _, _ -> messagesRef.document(message.id).delete() }
                    .show()
            }
        }.show()
    }

    private fun editMessage(message: ChatMessage) {
        val input = EditText(this).apply { setText(message.body); setSelection(text.length) }
        AlertDialog.Builder(this).setTitle("Edit message").setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val updated = input.text.toString().trim()
                if (updated.isNotEmpty() && updated.length <= 4000) {
                    messagesRef.document(message.id).update("text", updated, "edited", true)
                }
            }.show()
    }

    private fun startPresence() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ref = FirebaseFirestore.getInstance().collection("presence")
        presenceListener?.remove()
        presenceListener = ref.addSnapshotListener { snap, error ->
            if (error != null || snap == null) {
                presenceText?.text = "Status unavailable"
                typingText?.text = ""
                return@addSnapshotListener
            }

            // The shared chat is a two-person conversation. Pick the freshest
            // peer record and reject stale records left behind after force-stop.
            val now = System.currentTimeMillis()
            val other = snap.documents
                .filter { it.id != uid }
                .maxByOrNull { it.getTimestamp("lastSeen")?.toDate()?.time ?: 0L }

            val lastSeenAt = other?.getTimestamp("lastSeen")?.toDate()?.time ?: 0L
            val freshPresence = other != null && lastSeenAt > 0L && now - lastSeenAt in 0L..60_000L
            val otherOnline = freshPresence && other?.getBoolean("online") == true

            presenceText?.text = if (otherOnline) "Online" else "Offline"
            presenceText?.setTextColor(if (otherOnline) 0xFF4CAF50.toInt() else muted)

            // Support both current clients and older installs that wrote updatedAt.
            val typingAt = (other?.getTimestamp("typingUpdatedAt")
                ?: other?.getTimestamp("updatedAt"))?.toDate()?.time ?: 0L
            val typingFresh = typingAt > 0L && now - typingAt in 0L..6_000L
            val isPeerTyping = otherOnline && typingFresh && other?.getBoolean("typing") == true
            typingText?.text = if (isPeerTyping) "Typing…" else ""
        }
        if (isAppInForeground) {
            writePresenceOnline(true)
            handler.removeCallbacks(presenceHeartbeat)
            handler.postDelayed(presenceHeartbeat, 20_000L)
        }
    }

    private fun securePrefs(): android.content.SharedPreferences = try {
        val key = MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(this, "together_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    } catch (_: Exception) { getSharedPreferences("together_secure_fallback", MODE_PRIVATE) }

    private fun numericPasswordInput() = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float = 15f, color: Int = white) =
        TextView(this).apply { this.text = value; textSize = size; setTextColor(color) }

    private fun buildDrawer() {
        drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(panel); setPadding(dp(16)); elevation = dp(16).toFloat()
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(text("Messages", 20f), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(this).apply {
            text = "Clear all"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(white)
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(0xFFE53935.toInt())
            }
            setOnClickListener { confirmClearAllChats() }
        })
        header.addView(TextView(this).apply {
            text = "Instagram"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(white)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(0xFFE53935.toInt())
            }
            setOnClickListener { openInstagram() }
        })
        header.addView(TextView(this).apply {
            text = "BACK TO YT"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(white)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(0xFFE53935.toInt())
            }
            setOnClickListener { emergencyBackToYoutube() }
        })
        header.addView(Button(this).apply { text = "Close"; setOnClickListener { closeDrawer() } })
        drawer.addView(header)
        statusText = text("Connecting…", 12f, muted)
        drawer.addView(statusText)
        drawer.addView(View(this).apply { setBackgroundColor(0xFF333333.toInt()) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(12); bottomMargin = dp(12) })
        val toolbar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        toolbar.addView(text("Chat", 19f), LinearLayout.LayoutParams(0, -2, 1f))
        toolbar.addView(Button(this).apply { text = "Settings"; setOnClickListener { settingsDialog() } })
        drawer.addView(toolbar)
        presenceText = text("Offline", 11f, muted)
        drawer.addView(presenceText)
        typingText = text("", 12f, 0xFFFF3B30.toInt()).apply {
            setShadowLayer(dp(7).toFloat(), 0f, 0f, 0xFFFF1744.toInt())
        }
        drawer.addView(typingText)
        val scroll = ScrollView(this)
        messageScroll = scroll
        messageList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(messageList)
        drawer.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        renderMessages()
        replyPreview = text("", 12f, 0xFFFFB4B0.toInt()).apply {
            visibility = View.GONE
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setOnClickListener { replyToId = null; replyToText = null; updateReplyPreview() }
        }
        drawer.addView(replyPreview)
        val composer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        messageInput = EditText(this).apply {
            hint = "Message…"; setTextColor(white); setHintTextColor(muted); setSingleLine(true)
            setPadding(dp(12)); setBackgroundColor(0xFF252525.toInt())
        }
        composer.addView(messageInput, LinearLayout.LayoutParams(0, dp(50), 1f))
        messageInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!s.isNullOrBlank()) {
                    setTyping(true)
                    handler.removeCallbacks(stopTyping)
                    handler.postDelayed(stopTyping, 1600)
                } else {
                    handler.removeCallbacks(stopTyping)
                    setTyping(false)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        composer.addView(Button(this).apply {
            text = "Send"
            setOnClickListener { sendMessage() }
        })
        drawer.addView(composer)
    }

    private fun renderMessages() {
        if (!::messageList.isInitialized) return
        messageList.removeAllViews()
        if (messages.isEmpty()) messageList.addView(text("Messages from your shared conversation will appear here.", 14f, muted).apply {
            setPadding(0, dp(20), 0, dp(20))
        })
        val myUid = FirebaseAuth.getInstance().currentUser?.uid
        messages.forEach { message ->
            val bubble = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12))
                setBackgroundColor(if (message.senderUid == myUid) 0xFF303B4A.toInt() else 0xFF303030.toInt())
                setOnClickListener { chooseReply(message) }
                setOnLongClickListener { showMessageActions(message); true }
            }
            bubble.addView(text(message.senderName, 11f, muted))
            if (!message.replyText.isNullOrBlank()) bubble.addView(text("Reply: " + message.replyText, 12f, muted))
            bubble.addView(text(message.body))
            if (message.edited) bubble.addView(text("Edited", 10f, muted))
            if (message.senderUid == myUid && message.seenBy.any { it != myUid }) {
                bubble.addView(text("Seen", 10f, 0xFFFF3B30.toInt()))
            }
            val timeFormat = SimpleDateFormat("h:mm a", Locale("en", "IN")).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }
            bubble.addView(text(timeFormat.format(Date(message.sentAtMillis)), 10f, muted))
            val lp = LinearLayout.LayoutParams(-2, -2).apply {
                topMargin = dp(5); bottomMargin = dp(5)
                gravity = if (message.senderUid == myUid) Gravity.END else Gravity.START
            }
            messageList.addView(bubble, lp)
        }
        // Snap to the newest message after the view hierarchy has measured.
        messageScroll?.post {
            messageScroll?.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun installSwipe() {
        youtube.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { downX = event.x; downY = event.y; false }
                MotionEvent.ACTION_UP -> {
                    val dx = event.x - downX
                    val dy = kotlin.math.abs(event.y - downY)
                    if (dy < dp(80) && dx > dp(90) && !drawerOpen) { openDrawer(); true }
                    else if (dy < dp(80) && dx < -dp(90) && drawerOpen) { closeDrawer(); true }
                    else false
                }
                else -> false
            }
        }
    }

    private fun openDrawer() {
        if (drawerOpen) return
        drawerOpen = true
        if (!unlocked) passwordDialog() else showDrawer()
    }
    private fun showDrawer() {
        drawer.animate().translationX(0f).setDuration(220).start()
        if (unlocked) {
            resetShakeCounter()
            registerShakeListener()
        }
    }

    private fun registerShakeListener() {
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    private fun resetShakeCounter() {
        shakeCount = 0
        firstShakeAt = 0L
        lastShakeAt = 0L
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        val hiddenAndLocked = !drawerOpen && !unlocked &&
            chatButton?.visibility == View.GONE && !instagramOpen
        if (!hiddenAndLocked && (!drawerOpen || !unlocked)) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val magnitude = kotlin.math.sqrt(x * x + y * y + z * z)
        val now = System.currentTimeMillis()

        // Exact Build #53 gesture: three acceleration peaks over 15 m/s²,
        // at least 350 ms apart, within a 2.2-second counting window.
        if (magnitude > 15.0f && now - lastShakeAt > 350L) {
            if (firstShakeAt == 0L || now - firstShakeAt > 2200L) {
                resetShakeCounter()
                firstShakeAt = now
            }
            shakeCount++
            lastShakeAt = now

            if (shakeCount >= 3) {
                resetShakeCounter()
                if (drawerOpen && unlocked) {
                    chatButton?.visibility = View.GONE
                    closeDrawer()
                    toast("Locked")
                } else if (hiddenAndLocked) {
                    chatButton?.visibility = View.VISIBLE
                    sensorManager.unregisterListener(this)
                    toast("Unlocked")
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) { }
    private fun openInstagram() {
        if (!unlocked) return
        instagramOpen = true
        youtube.visibility = View.GONE
        instagram.visibility = View.VISIBLE
        chatButton?.visibility = View.GONE
        instagramExitButton?.visibility = View.VISIBLE
        if (instagram.url.isNullOrBlank()) {
            instagram.loadUrl("https://www.instagram.com/")
        }
        closeDrawer(keepUnlock = true)
    }

    private fun emergencyBackToYoutube() {
        instagramOpen = false
        instagram.stopLoading()
        instagram.visibility = View.GONE
        youtube.visibility = View.VISIBLE
        chatButton?.visibility = View.VISIBLE
        instagramExitButton?.visibility = View.GONE
        if (drawerOpen) closeDrawer() else unlocked = false
        toast("Back to YouTube")
    }

    private fun closeDrawer(keepUnlock: Boolean = false) {
        sensorManager.unregisterListener(this)
        drawer.animate().translationX(drawer.width.toFloat()).setDuration(180).withEndAction {
            drawerOpen = false
            if (!keepUnlock) unlocked = false
            if (chatButton?.visibility == View.GONE && !instagramOpen) registerShakeListener()
        }.start()
    }

    private fun passwordDialog() {
        val field = EditText(this).apply { hint = "PIN"; inputType = numericPasswordInput() }
        val dialog = AlertDialog.Builder(this).setTitle("Enter").setView(field).setCancelable(false)
            .setPositiveButton("Enter", null).setNegativeButton("Cancel") { _, _ -> drawerOpen = false }.create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val saved = prefs.getString("panel_hash", null) ?: hash("6767")
                if (MessageDigest.isEqual(hash(field.text.toString()).toByteArray(), saved.toByteArray())) {
                    prefs.edit().putString("panel_hash", saved).apply()
                    unlocked = true; dialog.dismiss(); showDrawer()
                } else field.error = "Incorrect password"
            }
        }
        dialog.show()
    }

    private fun settingsDialog() {
        AlertDialog.Builder(this).setTitle("Settings")
            .setItems(arrayOf("Change PIN", "Change display name")) { _, which ->
                if (which == 0) changePasswordDialog() else changeNameDialog()
            }.show()
    }
    private fun changePasswordDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20)) }
        val old = EditText(this).apply { hint = "Current PIN"; inputType = numericPasswordInput() }
        val new = EditText(this).apply { hint = "New PIN (4+ digits)"; inputType = numericPasswordInput() }
        box.addView(old); box.addView(new)
        AlertDialog.Builder(this).setTitle("Change PIN").setView(box)
            .setPositiveButton("Save") { _, _ ->
                val saved = prefs.getString("panel_hash", null) ?: hash("6767")
                if (!MessageDigest.isEqual(hash(old.text.toString()).toByteArray(), saved.toByteArray())) toast("Current password is incorrect")
                else if (new.text.toString().length < 4) toast("Use at least 4 characters")
                else { prefs.edit().putString("panel_hash", hash(new.text.toString())).apply(); toast("PIN changed") }
            }.setNegativeButton("Cancel", null).show()
    }
    private fun changeNameDialog() {
        val field = EditText(this).apply { hint = "Display name"; setText(prefs.getString("display_name", "Vedant")) }
        AlertDialog.Builder(this).setTitle("Display name").setView(field)
            .setPositiveButton("Save") { _, _ ->
                prefs.edit().putString("display_name", field.text.toString().trim()).apply()
                toast("Name saved on this device")
            }.setNegativeButton("Cancel", null).show()
    }
    private fun hash(value: String): String {
        val salt = "TogetherPanelLockV1".toByteArray()
        return Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(salt + value.toByteArray()), Base64.NO_WRAP)
    }
    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_SHORT).show()

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (instagramOpen) emergencyBackToYoutube()
        else if (drawerOpen) closeDrawer()
        else if (youtube.canGoBack()) youtube.goBack()
        else super.onBackPressed()
    }
    override fun onPause() {
        super.onPause()
        isAppInForeground = false
        handler.removeCallbacks(presenceHeartbeat)
        handler.removeCallbacks(stopTyping)
        setTyping(false)
        writePresenceOnline(false)
        sensorManager.unregisterListener(this)
        if (drawerOpen) {
            drawer.animate().cancel()
            drawer.translationX = drawer.width.toFloat()
            drawerOpen = false
        }
        unlocked = false
    }

    override fun onDestroy() {
        messageListener?.remove()
        presenceListener?.remove()
        youtube.destroy()
        instagram.destroy()
        super.onDestroy()
    }
}
