package com.questcontrolcenter

import android.app.Activity
import android.os.Bundle
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("game_profiles", Context.MODE_PRIVATE) }
    private lateinit var content: LinearLayout
    private val bg = Color.rgb(13, 18, 27)
    private val panel = Color.rgb(25, 33, 46)
    private val accent = Color.rgb(95, 190, 160)
    private val muted = Color.rgb(169, 183, 199)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(5), 0, dp(5))
        }
    private fun button(value: String, action: () -> Unit) = Button(this).apply {
        text = value; isAllCaps = false; setOnClickListener { action() }
    }
    private fun shell(title: String, subtitle: String) {
        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(28))
        }
        scroll.addView(content)
        setContentView(scroll)
        content.addView(label("QUEST CONTROL CENTER", 13f, accent, true))
        content.addView(label(title, 28f, Color.WHITE, true))
        content.addView(label(subtitle, 14f, muted))
    }
    private fun card(title: String, detail: String) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setBackgroundColor(panel)
            addView(label(title, 17f, Color.WHITE, true))
            addView(label(detail, 14f, muted))
        }
        val lp = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
        content.addView(box, lp)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        buildHome()
    }

    private fun buildHome() {
        shell("Device dashboard", "Standalone headset utility • Quest 3S and Quest 3")
        val batteryManager = getSystemService(BATTERY_SERVICE) as BatteryManager
        val battery = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val stat = StatFs(Environment.getDataDirectory().path)
        val free = stat.availableBytes / (1024L * 1024L * 1024L)
        val total = stat.totalBytes / (1024L * 1024L * 1024L)
        card("Headset", "${android.os.Build.MODEL}\nAndroid ${android.os.Build.VERSION.RELEASE} • API ${android.os.Build.VERSION.SDK_INT}")
        card("Battery", if (battery >= 0) "$battery% reported charge" else "Battery information unavailable")
        card("Storage", "$free GB free of $total GB (approximate)")
        content.addView(button("Installed games and apps") { showGames() })
        content.addView(button("Game profiles") { showProfiles() })
        content.addView(button("Performance information") { showPerformance() })
        content.addView(button("Open Android settings") { openSettings() })
        content.addView(button("About") { showAbout() })
    }

    private fun showGames() {
        shell("Installed apps", "Launchable apps returned by Android")
        val pm = packageManager
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase(Locale.getDefault()) }
        if (apps.isEmpty()) card("No apps found", "Android did not return launchable apps.")
        apps.forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(7), dp(12), dp(7))
                setBackgroundColor(panel)
                addView(label(pm.getApplicationLabel(app).toString(), 16f, Color.WHITE, true))
                addView(label(app.packageName, 11f, muted))
                addView(button("Launch") {
                    pm.getLaunchIntentForPackage(app.packageName)?.let { startActivity(it) }
                })
            }
            content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        content.addView(button("Back") { buildHome() })
    }

    private fun showProfiles() {
        shell("Game profiles", "Save local notes for each game on this headset")
        val gameName = EditText(this).apply { hint = "Game name"; setSingleLine(true) }
        val notes = EditText(this).apply { hint = "Profile notes (e.g. preferred settings)"; minLines = 2 }
        content.addView(gameName)
        content.addView(notes)
        content.addView(button("Save profile") {
            val name = gameName.text.toString().trim()
            if (name.isEmpty()) {
                Toast.makeText(this, "Enter a game name first", Toast.LENGTH_SHORT).show()
            } else {
                prefs.edit().putString(name, notes.text.toString()).apply()
                Toast.makeText(this, "Profile saved", Toast.LENGTH_SHORT).show()
                showProfiles()
            }
        })
        val all = prefs.all.toSortedMap(String.CASE_INSENSITIVE_ORDER)
        if (all.isEmpty()) card("No saved profiles", "Create a profile above. Profiles are stored locally on this headset.")
        all.forEach { (name, value) ->
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)); setBackgroundColor(panel)
                addView(label(name, 16f, Color.WHITE, true))
                addView(label(value?.toString().orEmpty(), 13f, muted))
                addView(button("Delete profile") {
                    prefs.edit().remove(name).apply()
                    showProfiles()
                })
            }
            content.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        content.addView(button("Back") { buildHome() })
    }

    private fun showPerformance() {
        shell("Performance", "Supported information and honest control limits")
        card("CPU / GPU", "A regular sideloaded app cannot change Quest system CPU/GPU clock levels. Those controls require privileged Meta access.")
        card("Resolution and refresh rate", "Quest-wide render resolution and refresh-rate overrides are not exposed to ordinary apps. Individual games may offer their own graphics settings.")
        card("Fixed Foveated Rendering", "FFR controls are game- or system-level features and cannot be universally changed by this app.")
        card("Available here", "This version reports basic device information, launches installed apps, stores local game profiles, and opens Android settings.")
        content.addView(button("Back") { buildHome() })
    }

    private fun openSettings() {
        try { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        catch (_: Exception) { Toast.makeText(this, "Settings could not be opened", Toast.LENGTH_SHORT).show() }
    }
    private fun showAbout() {
        shell("About", "Quest Control Center 1.0")
        card("Compatibility", "Built for Android-based Meta Quest 3S and Quest 3. Actual compatibility must be verified on each headset.")
        card("Privacy", "Game profiles are stored locally in this app's private storage. This starter version does not send data to a server.")
        card("Limitations", "This is a first working foundation, not a privileged headset tuning tool. It does not overclock, alter protected system settings, or bypass Quest security.")
        content.addView(button("Back") { buildHome() })
    }
}
