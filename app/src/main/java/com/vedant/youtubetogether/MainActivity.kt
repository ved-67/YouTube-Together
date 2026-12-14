package com.vedant.youtubetogether

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.os.Bundle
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
import java.security.MessageDigest
import android.util.Base64

class MainActivity : AppCompatActivity() {
    private lateinit var root: FrameLayout
    private lateinit var youtube: WebView
    private lateinit var drawer: LinearLayout
    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var messageList: LinearLayout
    private lateinit var statusText: TextView
    private var drawerOpen = false
    private var unlocked = false
    private var downX = 0f
    private var downY = 0f
    private val messages = mutableListOf<String>()
    private val bg = 0xFF101010.toInt()
    private val panel = 0xFF171717.toInt()
    private val accent = 0xFFE53935.toInt()
    private val white = 0xFFF5F5F5.toInt()
    private val muted = 0xFF9E9E9E.toInt()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = securePrefs()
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
        val chatButton = TextView(this).apply {
            text = "☰"; textSize = 23f; gravity = Gravity.CENTER
            setTextColor(white); setBackgroundColor(accent); elevation = dp(8).toFloat()
            setOnClickListener { openDrawer() }
        }
        root.addView(chatButton, FrameLayout.LayoutParams(dp(52), dp(52), Gravity.END or Gravity.CENTER_VERTICAL).apply { rightMargin = dp(12) })
        buildDrawer()
        root.addView(drawer, FrameLayout.LayoutParams((resources.displayMetrics.widthPixels * .84f).toInt(), -1, Gravity.END))
        drawer.translationX = (resources.displayMetrics.widthPixels * .84f)
        installSwipe()
        setContentView(root)
        initializeFirebaseIdentity()
    }

    // Creates a background Firebase identity. There is no login screen or user action.
    private fun initializeFirebaseIdentity() {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) {
            statusText.text = "Private space · device identity ready"
            return
        }
        statusText.text = "Connecting securely…"
        auth.signInAnonymously().addOnCompleteListener(this) { task ->
            if (task.isSuccessful && auth.currentUser != null) {
                statusText.text = "Private space · device connected"
            } else {
                statusText.text = "Offline · Firebase setup needed"
                android.util.Log.e("TogetherFirebase", "Anonymous sign-in failed", task.exception)
            }
        }
    }

    private fun securePrefs(): android.content.SharedPreferences = try {
        val key = MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(this, "together_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    } catch (_: Exception) { getSharedPreferences("together_secure_fallback", MODE_PRIVATE) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float = 15f, color: Int = white) =
        TextView(this).apply { this.text = value; textSize = size; setTextColor(color) }

    private fun buildDrawer() {
        drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(panel); setPadding(dp(16)); elevation = dp(16).toFloat()
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(text("Together", 22f), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(Button(this).apply { text = "Close"; setOnClickListener { closeDrawer() } })
        drawer.addView(header)
        statusText = text("Private space", 12f, muted)
        drawer.addView(statusText)
        drawer.addView(View(this).apply { setBackgroundColor(0xFF333333.toInt()) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(12); bottomMargin = dp(12) })
        val toolbar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        toolbar.addView(text("Chat", 19f), LinearLayout.LayoutParams(0, -2, 1f))
        toolbar.addView(Button(this).apply { text = "Settings"; setOnClickListener { settingsDialog() } })
        drawer.addView(toolbar)
        val scroll = ScrollView(this)
        messageList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(messageList)
        drawer.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        renderMessages()
        val composer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val input = EditText(this).apply {
            hint = "Message…"; setTextColor(white); setHintTextColor(muted); setSingleLine(true)
            setPadding(dp(12)); setBackgroundColor(0xFF252525.toInt())
        }
        composer.addView(input, LinearLayout.LayoutParams(0, dp(50), 1f))
        composer.addView(Button(this).apply {
            text = "Send"
            setOnClickListener {
                val value = input.text.toString().trim()
                if (value.isNotEmpty()) {
                    messages.add(value); input.text.clear(); renderMessages()
                    statusText.text = "Local preview · chat sync not connected yet"
                }
            }
        })
        drawer.addView(composer)
    }

    private fun renderMessages() {
        if (!::messageList.isInitialized) return
        messageList.removeAllViews()
        if (messages.isEmpty()) messageList.addView(text("Your private conversation will appear here.", 14f, muted).apply {
            setPadding(0, dp(20), 0, dp(20))
        })
        messages.forEach { body ->
            messageList.addView(text(body).apply {
                setPadding(dp(12)); setBackgroundColor(0xFF303030.toInt())
                val lp = LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(5); bottomMargin = dp(5) }
                layoutParams = lp
            })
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
        statusText.text = "Private space"
    }
    private fun closeDrawer() {
        drawer.animate().translationX(drawer.width.toFloat()).setDuration(180).withEndAction { drawerOpen = false }.start()
    }

    private fun passwordDialog() {
        val field = EditText(this).apply { hint = "Enter password"; inputType = 129 }
        val dialog = AlertDialog.Builder(this).setTitle("Unlock Together")
            .setMessage("Enter your private chat password").setView(field).setCancelable(false)
            .setPositiveButton("Unlock", null).setNegativeButton("Cancel") { _, _ -> drawerOpen = false }.create()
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
            .setItems(arrayOf("Change chat password", "Change display name")) { _, which ->
                if (which == 0) changePasswordDialog() else changeNameDialog()
            }.show()
    }
    private fun changePasswordDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20)) }
        val old = EditText(this).apply { hint = "Current password"; inputType = 129 }
        val new = EditText(this).apply { hint = "New password (4+ characters)"; inputType = 129 }
        box.addView(old); box.addView(new)
        AlertDialog.Builder(this).setTitle("Change password").setView(box)
            .setPositiveButton("Save") { _, _ ->
                val saved = prefs.getString("panel_hash", null) ?: hash("6767")
                if (!MessageDigest.isEqual(hash(old.text.toString()).toByteArray(), saved.toByteArray())) toast("Current password is incorrect")
                else if (new.text.toString().length < 4) toast("Use at least 4 characters")
                else { prefs.edit().putString("panel_hash", hash(new.text.toString())).apply(); toast("Password changed") }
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
        if (drawerOpen) closeDrawer() else if (youtube.canGoBack()) youtube.goBack() else super.onBackPressed()
    }
    override fun onDestroy() {
        youtube.destroy()
        super.onDestroy()
    }
}
