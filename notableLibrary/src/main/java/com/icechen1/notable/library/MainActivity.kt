package com.icechen1.notable.library

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.TypedArray
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.preference.PreferenceManager
import android.provider.Settings
import android.speech.RecognizerIntent
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.MenuItem
import android.view.View
import android.view.View.OnClickListener
import android.view.View.OnLongClickListener
import android.view.WindowManager.LayoutParams
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.core.app.RemoteInput
import androidx.fragment.app.FragmentActivity
import com.icechen1.notable.library.utils.DynamicColorsHelper
import com.icechen1.notable.library.utils.MenuHandler
import com.icechen1.notable.library.utils.NotificationBuilder
import com.icechen1.notable.library.utils.NotificationDataSource
import com.icechen1.notable.library.utils.NotificationItem
import java.util.ArrayList

open class MainActivity : FragmentActivity(), OnClickListener {

    companion object {
        private const val TAG = "NOTABLE"
        private const val VOICE_RECOGNITION_REQUEST_CODE = 1234
        private const val NOTIFICATION_PERMISSION_REQUEST_CODE = 1235
    }

    private var icon: String? = null
    private var savedId = 0
    private var shareInfo: String? = null
    private var mToolbar: Toolbar? = null

    private lateinit var checkmarkGray: ImageButton
    private lateinit var checkmarkGreen: ImageButton
    private lateinit var checkmarkOrange: ImageButton
    private lateinit var checkmarkRed: ImageButton

    override fun onResume() {
        super.onResume()
        // Only refresh the quick add shortcut. Do not rebuild all notifications on every resume.
        NotificationService.refreshQuickAddAsync(this)

        val historyItem = mToolbar?.menu?.findItem(R.id.menu_history)
        if (historyItem != null) {
            historyItem.isVisible = PreferenceManager.getDefaultSharedPreferences(this)
                .getBoolean("enable_history", true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(this)
        val darkTheme = prefs.getBoolean("dark_theme", false)
        if (darkTheme) {
            setTheme(R.style.TransDarkAppTheme)
        }
        DynamicColorsHelper.apply(this, darkTheme)

        setContentView(R.layout.activity_main)
        // Check if we are editing...
        val saved = intent.extras

        // EDIT NOTIF
        savedId = try {
            saved?.getInt("id", -1) ?: -1
        } catch (e: Exception) {
            -1
        }

        // RECEIVER INTENT
        val action = intent.action
        val type = intent.type

        val remoteInput = RemoteInput.getResultsFromIntent(intent)

        if (Intent.ACTION_SEND == action && type != null) {
            if ("text/plain" == type) {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (sharedText != null) {
                    shareInfo = sharedText
                }
            }
        } else if ("com.google.android.gm.action.AUTO_SEND" == action && type != null) {
            // automatically save the note then close
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (sharedText != null) {
                autoSaveNote(sharedText)
            }
        } else if (remoteInput != null) {
            val remoteText = remoteInput.getString(NotificationBuilder.KEY_NEW_NOTIFICATION)
            if (remoteText != null) {
                autoSaveNote(remoteText)
            }
        }

        // Handle other intents, such as being started from the home screen
        afterViews()
        val voiceBtn = findViewById<ImageView>(R.id.voiceBtn)
        if (!checkVoiceRecognition()) {
            voiceBtn.visibility = View.GONE
        }

        if (savedId == -1 && prefs.getBoolean("save_on_long_click", false)) {
            findViewById<ImageView>(R.id.addBtn).setOnLongClickListener(object : OnLongClickListener {
                override fun onLongClick(v: View): Boolean {
                    addAndStayBtn(v)
                    return true
                }
            })
        }

        super.onCreate(savedInstanceState)

        // Android 13+ needs runtime permission to show notifications
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                NOTIFICATION_PERMISSION_REQUEST_CODE
            )
        }
    }

    private fun autoSaveNote(sharedText: String) {
        shareInfo = sharedText
        shareFields(shareInfo!!)
        icon = NotificationItem.CHECKMARK_GRAY
        addBtn(null)
    }

    private fun shareFields(share_info: String) {
        val editText = findViewById<EditText>(R.id.entryText)
        editText.setText(share_info)
    }

    private fun updateFields() {
        val datasource = NotificationDataSource(this)
        val item: NotificationItem? = try {
            datasource.open()
            datasource.getItem(savedId.toLong())
        } finally {
            datasource.close()
        }
        if (item == null) {
            return
        }
        val editText = findViewById<EditText>(R.id.entryText)
        val newLine = System.getProperty("line.separator")

        var final_text = item.getTitle() ?: ""
        if (item.getLongText() != null && item.getLongText() !== "") {
            final_text += newLine + item.getLongText()
        }

        editText.setText(final_text)

        resetBkg()
        icon = item.getIcon()
        if (icon == null) {
            icon = NotificationItem.CHECKMARK_GRAY
        }

        if (NotificationItem.CHECKMARK_GRAY == icon) {
            checkmarkGray.isSelected = true
        }
        if (NotificationItem.CHECKMARK_ORANGE == icon) {
            checkmarkOrange.isSelected = true
        }
        if (NotificationItem.CHECKMARK_RED == icon) {
            checkmarkRed.isSelected = true
        }
        if (NotificationItem.CHECKMARK_GREEN == icon) {
            checkmarkGreen.isSelected = true
        }
    }

    private fun saveNotification() {
        // Prepare intent which is triggered if the notification is selected
        val editText = findViewById<EditText>(R.id.entryText)

        val inputText = editText.text.toString()
        val lineBreakPos = inputText.indexOf('\n')
        // break the title away from the description
        val firstLine = if (lineBreakPos != -1) inputText.substring(0, lineBreakPos) else inputText

        Log.d(TAG, firstLine)

        val longText: String
        if (shareInfo != null) {
            longText = shareInfo!!
        } else if (lineBreakPos != -1) {
            longText = inputText.substring(lineBreakPos + 1)
        } else {
            longText = ""
        }

        val mBundle = Bundle()
        mBundle.putString("action", "add")
        mBundle.putString("title", firstLine)
        mBundle.putString("icon", icon ?: NotificationItem.CHECKMARK_GRAY)
        mBundle.putString("longtext", longText)
        // Delete old notif if editing
        if (savedId != -1) {
            mBundle.putInt("old_noif_id", savedId)
        }

        NotificationService.addAsync(this, mBundle)
    }

    fun addBtn(v: View?) {
        saveNotification()
        finish()
    }

    fun addAndStayBtn(v: View?) {
        saveNotification()
        findViewById<EditText>(R.id.entryText).setText("")
    }

    open fun menuBtn(v: View) {
        if (applicationContext.packageName.contains("pro")) {
            // launch prefs
            val gopref = Intent(this, PreferencesActivity::class.java)
            gopref.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            startActivity(gopref)
        } else {
            openOptionsMenu()
        }
    }

    private fun afterViews() {
        val editText = findViewById<EditText>(R.id.entryText)
        val addBtn = findViewById<ImageButton>(R.id.addBtn)
        val voiceBtn = findViewById<ImageView>(R.id.voiceBtn)
        checkmarkGray = findViewById(R.id.checkmark_gray)
        checkmarkGreen = findViewById(R.id.checkmark_green)
        checkmarkOrange = findViewById(R.id.checkmark_orange)
        checkmarkRed = findViewById(R.id.checkmark_red)
        checkmarkGray.setOnClickListener { checkmark_gray() }
        checkmarkGreen.setOnClickListener { checkmark_green() }
        checkmarkOrange.setOnClickListener { checkmark_orange() }
        checkmarkRed.setOnClickListener { checkmark_red() }

        // Toolbar setup
        mToolbar = findViewById(R.id.toolbar)
        mToolbar!!.setTitle(resources.getString(R.string.app_name))
        mToolbar!!.setTitleTextColor(Color.WHITE)
        // Set an OnMenuItemClickListener to handle menu item clicks
        mToolbar!!.setOnMenuItemClickListener(object : Toolbar.OnMenuItemClickListener {
            override fun onMenuItemClick(item: MenuItem): Boolean {
                return onOptionsItemSelected(item)
            }
        })

        // Inflate a menu to be displayed in the toolbar
        mToolbar!!.inflateMenu(R.menu.activity_main)
        val pinItem = mToolbar!!.menu.findItem(R.id.menu_pin)
        if (pinItem != null) {
            pinItem.isVisible = false
        }

        addBtn.isEnabled = false
        addBtn.isClickable = false
        checkmarkGray.isSelected = true
        icon = NotificationItem.CHECKMARK_GRAY
        // Request focus and show soft keyboard automatically
        editText.requestFocus()
        window.setSoftInputMode(LayoutParams.SOFT_INPUT_STATE_VISIBLE)

        var theme = R.style.TransAppTheme
        if (PreferenceManager.getDefaultSharedPreferences(this).getBoolean("dark_theme", false)) {
            theme = R.style.TransDarkAppTheme
        }

        val a: TypedArray = getTheme().obtainStyledAttributes(theme, intArrayOf(R.attr.ic_send))
        val sendResourceId = a.getResourceId(0, 0)

        val b: TypedArray = getTheme().obtainStyledAttributes(theme, intArrayOf(R.attr.ic_send_disabled))
        val disabledResourceId = b.getResourceId(0, 0)
        editText.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                if (editText.length() > 0) {
                    addBtn.setImageDrawable(resources.getDrawable(sendResourceId))
                    addBtn.isEnabled = true
                    addBtn.isClickable = true
                    voiceBtn.visibility = View.GONE
                } else {
                    addBtn.setImageDrawable(resources.getDrawable(disabledResourceId))
                    addBtn.isEnabled = false
                    addBtn.isClickable = false
                    voiceBtn.visibility = View.VISIBLE
                }
            }

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        val info = shareInfo
        if (info != null) {
            Log.i(TAG, "Received an share intent...")
            shareFields(info)
        }

        if (savedId != -1) {
            Log.i(TAG, "Loading from database: $savedId")
            updateFields()
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (MenuHandler.handle(this, item)) {
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    fun checkVoiceRecognition(): Boolean {
        // Check if voice recognition is present
        val pm = packageManager
        val activities: List<ResolveInfo> = pm.queryIntentActivities(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH), 0
        )
        return activities.isNotEmpty()
    }

    fun startVoiceRecognition(view: View) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        intent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Say something.")
        startActivityForResult(intent, VOICE_RECOGNITION_REQUEST_CODE)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == VOICE_RECOGNITION_REQUEST_CODE && resultCode == RESULT_OK && data != null) {
            val matches: ArrayList<String>? =
                data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (matches == null || matches.isEmpty()) {
                return
            }
            val editText = findViewById<EditText>(R.id.entryText)
            val firstMatch = matches[0]
            editText.setText(firstMatch)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != NOTIFICATION_PERMISSION_REQUEST_CODE) {
            return
        }
        val granted = grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            showNotificationsDisabledDialog()
        }
    }

    private fun showNotificationsDisabledDialog() {
        if (isFinishing || (Build.VERSION.SDK_INT >= 17 && isDestroyed)) {
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.notification_permission_title)
            .setMessage(R.string.notification_permission_message)
            .setPositiveButton(R.string.notification_permission_settings) { _, _ ->
                openNotificationSettings()
            }
            .setNegativeButton(R.string.notification_permission_later, null)
            .show()
    }

    private fun openNotificationSettings() {
        var intent: Intent? = null
        if (Build.VERSION.SDK_INT >= 26) {
            intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        try {
            if (intent == null) {
                throw IllegalStateException("No notification settings screen")
            }
            startActivity(intent)
        } catch (e: Exception) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (ignored: Exception) {
                Log.w(TAG, "Could not open notification settings", ignored)
            }
        }
    }

    private fun checkmark_gray() {
        resetBkg()
        checkmarkGray.isSelected = true
        icon = NotificationItem.CHECKMARK_GRAY
    }

    private fun checkmark_green() {
        resetBkg()
        checkmarkGreen.isSelected = true
        icon = NotificationItem.CHECKMARK_GREEN
    }

    private fun checkmark_orange() {
        resetBkg()
        checkmarkOrange.isSelected = true
        icon = NotificationItem.CHECKMARK_ORANGE
    }

    private fun checkmark_red() {
        resetBkg()
        checkmarkRed.isSelected = true
        icon = NotificationItem.CHECKMARK_RED
    }

    fun resetBkg() {
        checkmarkGray.isSelected = false
        checkmarkGreen.isSelected = false
        checkmarkOrange.isSelected = false
        checkmarkRed.isSelected = false
    }

    override fun onClick(v: View) {
    }
}
