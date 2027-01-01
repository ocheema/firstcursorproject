package com.joinqueue.notifier

import android.Manifest
import android.annotation.SuppressLint
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.joinqueue.notifier.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_AUTO_START = "extra_auto_start"
        const val ACTION_AUTO_START = "com.joinqueue.notifier.action.AUTO_START_UI"
        private const val AUTO_START_READY_TIMEOUT_MS = 60_000L
    }

    private lateinit var binding: ActivityMainBinding
    private val handler = Handler(Looper.getMainLooper())
    private val cycleGate = ClickCycleGate()
    private var attempts = 0
    private var running = false
    private var joined = false
    private var pageLoaded = false
    private var pendingAutoStart = false

    private val loopRunnable = Runnable { runAttempt() }
    private val autoStartTimeoutRunnable = Runnable {
        if (pendingAutoStart && !running) {
            pendingAutoStart = false
            Notifier.showAutoStartFailed(
                this,
                "Auto-start couldn't begin: page not ready or not logged in. Open the app, log into Feather, then leave schedule on."
            )
            setStatus("Auto-start failed — log in and keep cookies, then wait for next schedule.")
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        )

        Notifier.ensureChannel(this)
        requestNotificationPermissionIfNeeded()
        setupWebView()
        bindScheduleUi()
        binding.intervalSeconds.setText(Prefs.clickIntervalSeconds(this).toString())
        binding.webView.loadUrl(Prefs.campaignUrl(this))
        setStatus("Log into Feather below, then tap Start (or wait for daily auto-start).")

        binding.startButton.setOnClickListener { startClicker(fromAuto = false) }
        binding.stopButton.setOnClickListener { stopClicker("Stopped") }
        binding.reloadButton.setOnClickListener {
            binding.webView.loadUrl(Prefs.campaignUrl(this))
            setStatus("Reloading campaign page…")
        }

        refreshScheduleLabel()
        AlarmScheduler.scheduleNext(this)
        handleLaunchIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshScheduleLabel()
    }

    override fun onPause() {
        persistIntervalFromUi()
        persistScheduleFromUi()
        super.onPause()
    }

    private fun handleLaunchIntent(intent: Intent?) {
        val auto = intent?.getBooleanExtra(EXTRA_AUTO_START, false) == true ||
            intent?.action == ACTION_AUTO_START
        if (auto) {
            pendingAutoStart = true
            setStatus("Auto-start received — waiting for campaign page…")
            handler.removeCallbacks(autoStartTimeoutRunnable)
            handler.postDelayed(autoStartTimeoutRunnable, AUTO_START_READY_TIMEOUT_MS)
            maybeBeginAutoStart()
        }
    }

    private fun setupWebView() {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(binding.webView, true)

        binding.webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString =
                "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Mobile Safari/537.36"
        }
        binding.webView.webChromeClient = WebChromeClient()
        binding.webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                pageLoaded = false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                pageLoaded = true
                if (!running && !pendingAutoStart) {
                    setStatus("Page loaded. Log in if needed, then tap Start.")
                }
                maybeBeginAutoStart()
            }
        }
    }

    private fun maybeBeginAutoStart() {
        if (!pendingAutoStart || running || !pageLoaded) return
        // Give the SPA a moment to render Join Queue after load
        handler.postDelayed({
            if (!pendingAutoStart || running) return@postDelayed
            pendingAutoStart = false
            handler.removeCallbacks(autoStartTimeoutRunnable)
            startClicker(fromAuto = true)
        }, 2500)
    }

    private fun bindScheduleUi() {
        binding.scheduleEnabled.isChecked = Prefs.scheduleEnabled(this)
        binding.pickScheduleTime.text = ScheduleClock.formatHm(
            Prefs.scheduleHour(this),
            Prefs.scheduleMinute(this)
        )

        binding.scheduleEnabled.setOnCheckedChangeListener { _, checked ->
            Prefs.setScheduleEnabled(this, checked)
            AlarmScheduler.scheduleNext(this)
            refreshScheduleLabel()
        }

        binding.pickScheduleTime.setOnClickListener {
            val hour = Prefs.scheduleHour(this)
            val minute = Prefs.scheduleMinute(this)
            TimePickerDialog(this, { _, h, m ->
                Prefs.setScheduleTime(this, h, m)
                binding.pickScheduleTime.text = ScheduleClock.formatHm(h, m)
                AlarmScheduler.scheduleNext(this)
                refreshScheduleLabel()
            }, hour, minute, true).show()
        }

        binding.exactAlarmButton.setOnClickListener { openExactAlarmSettings() }
        binding.batteryButton.setOnClickListener { requestBatteryExemption() }
    }

    private fun refreshScheduleLabel() {
        if (!Prefs.scheduleEnabled(this)) {
            binding.nextScheduleText.text = "Next auto-start: off"
            return
        }
        if (!AlarmScheduler.canScheduleExact(this)) {
            binding.nextScheduleText.text =
                "Next auto-start: blocked — tap “Allow exact alarms”"
            return
        }
        val next = Prefs.nextScheduledStartEpochMs(this)
        binding.nextScheduleText.text = "Next auto-start: ${ScheduleClock.formatLocal(next)} (local)"
    }

    private fun persistScheduleFromUi() {
        Prefs.setScheduleEnabled(this, binding.scheduleEnabled.isChecked)
        AlarmScheduler.scheduleNext(this)
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } else {
            Toast.makeText(this, "Exact alarms are available on this Android version", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestBatteryExemption() {
        val pm = getSystemService(PowerManager::class.java)
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "Battery optimization already disabled for this app", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:$packageName")
        }
        startActivity(intent)
    }

    private fun startClicker(fromAuto: Boolean) {
        if (running) return
        if (fromAuto && !AlarmScheduler.canScheduleExact(this) && Prefs.scheduleEnabled(this)) {
            // Still allow manual-like auto path if we already launched, but warn if exact missing next time
        }
        val interval = persistIntervalFromUi()
        joined = false
        attempts = 0
        running = true
        cycleGate.reset()
        Prefs.setRunning(this, true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ContextCompat.startForegroundService(
            this,
            Intent(this, ClickerForegroundService::class.java)
        )
        Notifier.updateProgress(this, "Clicker running…", silent = true)
        val source = if (fromAuto) "auto-start" else "manual"
        setStatus("Starting ($source) — base ${interval}s ±${Prefs.INTERVAL_JITTER_SECONDS}s")
        handler.removeCallbacks(loopRunnable)
        handler.postDelayed(loopRunnable, 3000)
        if (!fromAuto) {
            Toast.makeText(
                this,
                "Clicker started — interval ${interval}s ±${Prefs.INTERVAL_JITTER_SECONDS}s",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun stopClicker(message: String) {
        running = false
        pendingAutoStart = false
        Prefs.setRunning(this, false)
        cycleGate.reset()
        handler.removeCallbacks(loopRunnable)
        handler.removeCallbacks(autoStartTimeoutRunnable)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        stopService(Intent(this, ClickerForegroundService::class.java))
        setStatus(message)
    }

    private fun runAttempt() {
        if (!running || joined) return
        if (!pageLoaded) {
            setStatus("Waiting for page to finish loading…")
            handler.removeCallbacks(loopRunnable)
            handler.postDelayed(loopRunnable, 2000)
            return
        }
        if (!cycleGate.tryBegin()) {
            setStatus("Skipping overlapping cycle (already in flight)")
            return
        }

        attempts += 1
        setStatus("Attempt $attempts: clicking Join Queue…")
        Notifier.updateProgress(this, "Attempt $attempts — clicking…", silent = true)

        eval(JsScripts.CLICK_JOIN_QUEUE) { clickResult ->
            val cleaned = cleanJsResult(clickResult)
            if (cleaned.startsWith("NOT_FOUND") || cleaned.startsWith("CLICK_ERROR")) {
                setStatus("Attempt $attempts: $cleaned — retrying")
                finishCycleAndScheduleNext()
                return@eval
            }

            cycleGate.recordSingleClick()
            setStatus("Attempt $attempts: click sent ($cleaned) — checking result…")
            handler.postDelayed({
                if (!running || joined) {
                    cycleGate.end()
                    return@postDelayed
                }
                eval(JsScripts.CHECK_STATE) { stateRaw ->
                    val state = cleanJsResult(stateRaw)
                    when (state) {
                        "SUCCESS" -> confirmSuccess()
                        "FAILED_ERROR" -> {
                            setStatus("Attempt $attempts: click landed but join failed — retrying")
                            Notifier.updateProgress(this, "Attempt $attempts failed — retrying", silent = true)
                            finishCycleAndScheduleNext()
                        }
                        else -> {
                            setStatus("Attempt $attempts: no success yet ($state) — retrying")
                            Notifier.updateProgress(this, "Attempt $attempts — retrying", silent = true)
                            finishCycleAndScheduleNext()
                        }
                    }
                }
            }, 2500)
        }
    }

    private fun confirmSuccess() {
        handler.postDelayed({
            if (!running || joined) {
                cycleGate.end()
                return@postDelayed
            }
            eval(JsScripts.CHECK_STATE) { stateRaw ->
                if (cleanJsResult(stateRaw) == "SUCCESS") {
                    onJoined()
                } else {
                    setStatus("Success not confirmed — keep retrying")
                    finishCycleAndScheduleNext()
                }
            }
        }, 1500)
    }

    private fun onJoined() {
        if (joined) return
        joined = true
        stopClicker("Joined after $attempts attempts")
        Notifier.showJoined(this)
        Toast.makeText(this, "Successfully joined the queue", Toast.LENGTH_LONG).show()
    }

    private fun finishCycleAndScheduleNext() {
        cycleGate.end()
        scheduleNext()
    }

    private fun scheduleNext() {
        if (!running || joined) return
        val delay = Prefs.nextClickDelayMs(this)
        val base = Prefs.clickIntervalSeconds(this)
        setStatus(
            "${Prefs.status(this)}\nNext try in ${"%.1f".format(delay / 1000.0)}s " +
                "(base ${base}s ±${Prefs.INTERVAL_JITTER_SECONDS}s)"
        )
        handler.removeCallbacks(loopRunnable)
        handler.postDelayed(loopRunnable, delay)
    }

    private fun persistIntervalFromUi(): Int {
        val parsed = binding.intervalSeconds.text?.toString()?.trim()?.toIntOrNull()
            ?: Prefs.DEFAULT_INTERVAL_SECONDS
        val seconds = parsed.coerceAtLeast(1)
        Prefs.setClickIntervalSeconds(this, seconds)
        binding.intervalSeconds.setText(seconds.toString())
        return seconds
    }

    private fun eval(script: String, callback: (String?) -> Unit) {
        binding.webView.evaluateJavascript(script) { result ->
            runOnUiThread { callback(result) }
        }
    }

    private fun cleanJsResult(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return "UNKNOWN"
        return raw.trim().removeSurrounding("\"")
            .replace("\\n", " ")
            .replace("\\\"", "\"")
    }

    private fun setStatus(text: String) {
        Prefs.setStatus(this, text)
        binding.statusText.text = text
    }

    override fun onDestroy() {
        if (running) stopClicker("Stopped")
        binding.webView.destroy()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (binding.webView.canGoBack()) {
            binding.webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                100
            )
        }
    }
}
