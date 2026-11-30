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
import android.view.View
import android.widget.*
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager.PERMISSION_GRANTED
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("qcc_profiles", Context.MODE_PRIVATE) }
    private lateinit var root: LinearLayout
    private lateinit var body: LinearLayout
    private var currentTab = "Main"
    private val bg = Color.rgb(8, 20, 31)
    private val panel = Color.rgb(15, 39, 54)
    private val blue = Color.rgb(0, 116, 210)
    private val cyan = Color.rgb(50, 210, 190)
    private val yellow = Color.rgb(240, 210, 55)
    private val muted = Color.rgb(165, 190, 200)
    private val shizukuPermissionCode = 7102
    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        runOnUiThread {
            if (requestCode == shizukuPermissionCode) {
                Toast.makeText(this, if (grantResult == PERMISSION_GRANTED) "System-control permission granted" else "Permission not granted", Toast.LENGTH_SHORT).show()
                render()
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(s: String, size: Float = 15f, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(3), dp(5), dp(3), dp(5))
        }
    private fun button(s: String, action: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; setOnClickListener { action() }
    }
    private fun section(title: String) {
        val bar = TextView(this).apply {
            text = title; textSize = 17f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setBackgroundColor(blue)
            setPadding(dp(5), dp(7), dp(5), dp(7))
        }
        body.addView(bar, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(10); bottomMargin = dp(7)
        })
    }
    private fun card(title: String, detail: String) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(panel)
            addView(text(title, 16f, cyan, true))
            addView(text(detail, 13f, muted))
        }
        body.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    }
    private fun shell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(10), dp(8), dp(10), dp(6))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        header.addView(text("QUEST CONTROL CENTER", 12f, yellow, true))
        header.addView(text(android.os.Build.MODEL + "  •  " + android.os.Build.VERSION.RELEASE, 12f, muted))
        root.addView(header)
        val scroll = ScrollView(this)
        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(4), dp(2), dp(12))
        }
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(panel)
        }
        listOf("Main", "Recording", "Tools", "Misc").forEach { tab ->
            val b = TextView(this).apply {
                text = tab; gravity = Gravity.CENTER; textSize = 13f
                setTextColor(if (tab == currentTab) yellow else Color.WHITE)
                setPadding(dp(7), dp(12), dp(7), dp(12))
                setOnClickListener { currentTab = tab; render() }
            }
            tabs.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(tabs)
        setContentView(root)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        render()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        super.onDestroy()
    }

    private fun render() {
        shell()
        when (currentTab) {
            "Main" -> mainPage()
            "Recording" -> recordingPage()
            "Tools" -> toolsPage()
            else -> miscPage()
        }
    }

    private fun mainPage() {
        body.addView(text("Main Controls", 23f, Color.WHITE, true))
        val bm = getSystemService(BATTERY_SERVICE) as BatteryManager
        val battery = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val stat = StatFs(Environment.getDataDirectory().path)
        card("Device", android.os.Build.MODEL + "  •  Android " + android.os.Build.VERSION.RELEASE)
        card("Battery / storage", battery.toString() + "% battery  •  " +
            (stat.availableBytes / (1024L * 1024L * 1024L)).toString() + " GB free")
        section("Display and performance")
        card("System resolution", "Quest-wide resolution changes require privileged Meta/ADB access. The value below is a saved per-game preference only.")
        val resolution = prefs.getInt("resolution", 100)
        body.addView(text("Resolution preset: " + resolution + "%", 14f, yellow, true))
        val seek = SeekBar(this).apply { max = 4; progress = when (resolution) { 75 -> 0; 85 -> 1; 100 -> 2; 115 -> 3; else -> 4 } }
        body.addView(seek)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                val values = listOf(75, 85, 100, 115, 125)
                prefs.edit().putInt("resolution", values[p]).apply()
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) { render() }
        })
        val ar = prefs.getString("aspect", "Auto") ?: "Auto"
        body.addView(button("Aspect ratio: " + ar + "  (tap to cycle)") {
            val values = listOf("Auto", "1:1", "16:9", "4:3")
            val next = values[(values.indexOf(ar) + 1) % values.size]
            prefs.edit().putString("aspect", next).apply(); render()
        })
        card("FFR / CPU / GPU", "These are protected headset or game-level controls. This normal app cannot force global FFR or CPU/GPU clock settings.")
        section("Display frequency")
        val supported = windowManager.defaultDisplay.supportedModes.map { it.refreshRate.toInt() }.distinct().sorted()
        val current = windowManager.defaultDisplay.refreshRate.toInt()
        card("Available display modes", if (supported.isEmpty()) "Current: " + current + " Hz" else supported.joinToString(" / ") + " Hz")
        supported.forEach { hz ->
            body.addView(button("Use " + hz + " Hz for this app") { applyRefreshRate(hz) })
        }
        body.addView(button("Use system default refresh rate") {
            val attrs = window.attributes; attrs.preferredDisplayModeId = 0; window.attributes = attrs
            Toast.makeText(this, "Returned to system-selected mode", Toast.LENGTH_SHORT).show()
        })
        section("Game profiles and presets")
        val game = EditText(this).apply { hint = "Game name for profile"; setSingleLine(true); setTextColor(Color.WHITE) }
        body.addView(game)
        body.addView(button("Save current profile") {
            val name = game.text.toString().trim()
            if (name.isEmpty()) Toast.makeText(this, "Enter a game name", Toast.LENGTH_SHORT).show()
            else {
                prefs.edit().putString("profile_" + name, "Resolution " + prefs.getInt("resolution", 100) +
                    "% • Aspect " + (prefs.getString("aspect", "Auto") ?: "Auto")).apply()
                Toast.makeText(this, "Saved profile for " + name, Toast.LENGTH_SHORT).show()
                render()
            }
        })
        prefs.all.filterKeys { it.startsWith("profile_") }.forEach { entry ->
            val name = entry.key.removePrefix("profile_")
            card(name, entry.value.toString())
            body.addView(button("Load " + name) {
                Toast.makeText(this, "Profile loaded as preferences. Protected system settings were not changed.", Toast.LENGTH_LONG).show()
            })
            body.addView(button("Delete " + name) { prefs.edit().remove(entry.key).apply(); render() })
        }
        body.addView(button("Manage installed games") { currentTab = "Tools"; render() })
        body.addView(button("Reset saved preferences") {
            prefs.edit().clear().apply()
            Toast.makeText(this, "Saved app preferences reset", Toast.LENGTH_SHORT).show(); render()
        })
    }

    private fun applyRefreshRate(hz: Int) {
        val mode = windowManager.defaultDisplay.supportedModes.firstOrNull { it.refreshRate.toInt() == hz }
        if (mode == null) {
            Toast.makeText(this, "That refresh rate is not exposed by this headset", Toast.LENGTH_SHORT).show()
        } else {
            val attrs = window.attributes
            attrs.preferredDisplayModeId = mode.modeId
            window.attributes = attrs
            Toast.makeText(this, "Requested " + hz + " Hz for this app window", Toast.LENGTH_SHORT).show()
        }
    }

    private fun recordingPage() {
        body.addView(text("Recording", 23f, Color.WHITE, true))
        section("Recording configuration")
        val sizes = listOf("1280 × 720", "1920 × 1080", "2560 × 1440", "3840 × 2160")
        val rates = listOf("30 fps", "60 fps", "72 fps", "90 fps", "120 fps")
        val eyes = listOf("Both eyes", "Left eye", "Right eye")
        listOf("record_size" to sizes, "record_rate" to rates, "record_eye" to eyes).forEach { pair ->
            val key = pair.first
            val options = pair.second
            val selected = prefs.getString(key, options[0]) ?: options[0]
            body.addView(button(key.replace("record_", "").replaceFirstChar { it.uppercase() } + ": " + selected) {
                val next = options[(options.indexOf(selected) + 1) % options.size]
                prefs.edit().putString(key, next).apply(); render()
            })
        }
        card("Recording permissions", "Quest controls screen capture through Android's system capture permission. This app version stores your choices but does not claim to record without that permission and a recording service.")
        body.addView(button("Open Android screen recording settings") { openSettings() })
        body.addView(button("Save recording preset") {
            prefs.edit().putBoolean("record_preset_saved", true).apply()
            Toast.makeText(this, "Recording preset saved on this headset", Toast.LENGTH_SHORT).show()
        })
        section("Saved recording preset")
        card("Current preset", (prefs.getString("record_size", sizes[0]) ?: sizes[0]) + " • " +
            (prefs.getString("record_rate", rates[1]) ?: rates[1]) + " • " +
            (prefs.getString("record_eye", eyes[0]) ?: eyes[0]))
        body.addView(button("Back to Main") { currentTab = "Main"; render() })
    }

    private fun toolsPage() {
        body.addView(text("Tools", 23f, Color.WHITE, true))
        section("Installed apps")
        val pm = packageManager
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }
        apps.forEach { app ->
            val name = pm.getApplicationLabel(app).toString()
            body.addView(button("Launch  •  " + name) {
                pm.getLaunchIntentForPackage(app.packageName)?.let { startActivity(it) }
            })
        }
        section("ADB utilities")
        card("ADB access", "ADB shell commands cannot be executed directly by an ordinary app. Connect using an authorized ADB workflow; this panel can prepare and copy commands for your own device.")
        val command = EditText(this).apply {
            hint = "Enter an ADB command to copy"; setTextColor(Color.WHITE); minLines = 2
        }
        body.addView(command)
        body.addView(button("Copy command") {
            val clip = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            clip.setPrimaryClip(ClipData.newPlainText("ADB command", command.text.toString()))
            Toast.makeText(this, "Copied to clipboard; not executed", Toast.LENGTH_SHORT).show()
        })
        body.addView(button("Open Android app settings") { openSettings() })
    }

    private fun miscPage() {
        body.addView(text("Miscellaneous", 23f, Color.WHITE, true))
        section("Authorized system-control bridge")
        val bridgeReady = try { Shizuku.pingBinder() } catch (_: Exception) { false }
        val hasPermission = try { bridgeReady && Shizuku.checkSelfPermission() == PERMISSION_GRANTED } catch (_: Exception) { false }
        card("Bridge status", when {
            !bridgeReady -> "Shizuku is not running. Install and start Shizuku first."
            hasPermission -> "Connected and authorized. ADB-level commands are available where Quest OS permits them."
            else -> "Shizuku is running, but Quest Control Center has not been granted permission."
        })
        body.addView(button("Open Shizuku") {
            val launch = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (launch != null) startActivity(launch)
            else startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://shizuku.rikka.app/download/")))
        })
        body.addView(button(if (hasPermission) "Permission granted" else "Authorize Quest Control Center") {
            try {
                if (!Shizuku.pingBinder()) {
                    Toast.makeText(this, "Start Shizuku first, then return here", Toast.LENGTH_LONG).show()
                } else if (Shizuku.checkSelfPermission() == PERMISSION_GRANTED) {
                    Toast.makeText(this, "Already authorized", Toast.LENGTH_SHORT).show()
                } else {
                    Shizuku.requestPermission(shizukuPermissionCode)
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Shizuku is not ready: " + (e.message ?: "unknown error"), Toast.LENGTH_LONG).show()
            }
        })
        body.addView(button("Test system-control connection") {
            runShellCommand("getprop ro.build.version.release; settings get system peak_refresh_rate; settings get system min_refresh_rate") { output ->
                card("ADB test result", output)
            }
        })
        section("System-wide refresh rate")
        card("Important", "These options use Android system settings through the authorized bridge. Quest firmware may ignore or override them. The app reads the values back and shows the actual command result; it cannot promise every game will honor them.")
        listOf(72, 80, 90, 120).forEach { hz ->
            body.addView(button("Set system refresh preference to " + hz + " Hz") {
                runShellCommand("settings put system peak_refresh_rate " + hz + "; settings put system min_refresh_rate " + hz + "; echo peak=$(settings get system peak_refresh_rate); echo min=$(settings get system min_refresh_rate)") { output ->
                    card("Refresh-rate command result", output)
                }
            })
        }
        body.addView(button("Restore Android refresh preferences") {
            runShellCommand("settings delete system peak_refresh_rate; settings delete system min_refresh_rate; echo peak=$(settings get system peak_refresh_rate); echo min=$(settings get system min_refresh_rate)") { output ->
                card("Restore result", output)
            }
        })
        section("System and permissions")
        body.addView(button("Open Android settings") { openSettings() })
        body.addView(button("Open app settings / permissions") {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(android.net.Uri.parse("package:" + packageName)))
        })
        body.addView(button("Open battery optimization settings") {
            try { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            catch (_: Exception) { openSettings() }
        })
        card("File access", "Files and folders are governed by Android's storage permissions and system file picker. This version does not silently access private data belonging to other apps.")
        body.addView(button("Open system file picker") {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            }
            startActivityForResult(i, 41)
        })
        section("App maintenance")
        body.addView(button("Reset Quest Control Center preferences") {
            prefs.edit().clear().apply()
            Toast.makeText(this, "App preferences reset", Toast.LENGTH_SHORT).show()
        })
        card("Firmware limits", "The bridge uses Shizuku's ADB identity, not root. CPU/GPU clocks, FFR, Quest compositor resolution, kiosk enforcement, and some recording controls may remain blocked by Horizon OS. Unsupported commands will be reported instead of being shown as successful.")
        section("About")
        card("Quest Control Center", "Quest 3S / Quest 3 utility interface. Local settings and profiles are stored on this headset.")
    }

    private fun runShellCommand(command: String, onResult: (String) -> Unit) {
        val ready = try { Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PERMISSION_GRANTED } catch (_: Exception) { false }
        if (!ready) {
            Toast.makeText(this, "Start Shizuku and authorize Quest Control Center first", Toast.LENGTH_LONG).show()
            return
        }
        Thread {
            val result = try {
                val method = Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                )
                method.isAccessible = true
                val process = method.invoke(
                    null,
                    arrayOf("/system/bin/sh", "-c", command),
                    null,
                    null
                ) as java.lang.Process
                val stdout = process.inputStream.bufferedReader().use { it.readText() }
                val stderr = process.errorStream.bufferedReader().use { it.readText() }
                val exit = process.waitFor()
                "Exit code: " + exit + "\n" + stdout + if (stderr.isNotBlank()) "\nError: " + stderr else ""
            } catch (e: Exception) {
                "Command failed: " + (e.message ?: e.javaClass.simpleName)
            }
            runOnUiThread { onResult(result.ifBlank { "Command completed with no output." }) }
        }.start()
    }

    private fun openSettings() {
        try { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        catch (_: Exception) { Toast.makeText(this, "Android settings could not be opened", Toast.LENGTH_SHORT).show() }
    }
}
