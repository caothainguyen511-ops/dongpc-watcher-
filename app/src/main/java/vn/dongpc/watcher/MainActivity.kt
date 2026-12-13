package vn.dongpc.watcher

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("watcher", MODE_PRIVATE) }
    private val machines = listOf(
        "RTX 2060 / 2060 SUPER · RAM 32GB · 4.000đ/giờ",
        "RTX 5060 · RAM 32GB · 6.000đ/giờ",
        "RTX 2060 / 2060 SUPER · RAM 16GB · 3.000đ/giờ",
        "RX 5700XT · RAM 32GB · 5.000đ/giờ"
    )
    private lateinit var webView: WebView
    private lateinit var selectionSummary: TextView
    private lateinit var monitorStatus: TextView

    private val background = Color.rgb(245, 247, 250)
    private val ink = Color.rgb(25, 32, 42)
    private val muted = Color.rgb(105, 116, 130)
    private val accent = Color.rgb(38, 93, 170)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermission()
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(background)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(15), dp(18), dp(12))
            setBackgroundColor(Color.WHITE)
        }
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "DongPC Watcher"
            textSize = 21f
            setTextColor(ink)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        titleRow.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        titleRow.addView(makeSmallButton("↻") { webView.reload() })
        header.addView(titleRow)

        val subtitle = TextView(this).apply {
            text = "Theo dõi máy trống · Thuê trực tiếp trên DongPC"
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(3), 0, dp(12))
        }
        header.addView(subtitle)

        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = rounded(Color.rgb(239, 244, 251), 13)
        }
        monitorStatus = TextView(this).apply {
            text = "●  Chưa bật theo dõi"
            textSize = 13f
            setTextColor(accent)
            typeface = Typeface.DEFAULT_BOLD
        }
        selectionSummary = TextView(this).apply {
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(3), 0, 0)
        }
        statusCard.addView(monitorStatus)
        statusCard.addView(selectionSummary)
        header.addView(statusCard)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        controls.addView(makeButton("Chọn máy", false) { showMachinePicker() },
            LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(7) })
        controls.addView(makeButton("Bắt đầu theo dõi", true) { startMonitoring() },
            LinearLayout.LayoutParams(0, dp(42), 1.35f).apply { marginEnd = dp(7) })
        controls.addView(makeSmallButton("■") { stopMonitoring() },
            LinearLayout.LayoutParams(dp(44), dp(42)))
        header.addView(controls)

        root.addView(header, LinearLayout.LayoutParams(-1, -2))

        val webLabel = TextView(this).apply {
            text = "DONGPC  /  TRANG THUÊ MÁY"
            textSize = 10f
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(muted)
            setPadding(dp(18), dp(9), dp(18), dp(7))
            setBackgroundColor(background)
        }
        root.addView(webLabel)

        webView = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            loadUrl(MonitorService.PAGE_URL)
        }
        root.addView(webView, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(root)
        refreshSelectionSummary()
    }

    private fun showMachinePicker() {
        val checked = BooleanArray(4) { prefs.getBoolean("machine_$it", it == 1) }
        AlertDialog.Builder(this)
            .setTitle("Chọn cấu hình cần theo dõi")
            .setMultiChoiceItems(machines.toTypedArray(), checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setPositiveButton("Lưu") { _, _ ->
                prefs.edit().apply {
                    checked.forEachIndexed { index, value -> putBoolean("machine_$index", value) }
                }.apply()
                refreshSelectionSummary()
            }
            .setNegativeButton("Huỷ", null)
            .setNeutralButton("Chọn tất cả") { _, _ ->
                prefs.edit().apply { (0..3).forEach { putBoolean("machine_$it", true) } }.apply()
                refreshSelectionSummary()
            }
            .show()
    }

    private fun selectedCount(): Int =
        (0..3).count { prefs.getBoolean("machine_$it", it == 1) }

    private fun refreshSelectionSummary() {
        selectionSummary.text = "Đang chọn ${selectedCount()}/4 cấu hình · Chỉ báo khi có máy, không tự thuê"
    }

    private fun startMonitoring() {
        if (selectedCount() == 0) {
            Toast.makeText(this, "Chọn ít nhất một cấu hình trước đã.", Toast.LENGTH_LONG).show()
            return
        }
        val intent = Intent(this, MonitorService::class.java).setAction(MonitorService.ACTION_START)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        monitorStatus.text = "●  Đã yêu cầu bật theo dõi nền"
        Toast.makeText(this, "Đã bật yêu cầu theo dõi. Đăng nhập DongPC ở bên dưới nếu cần.", Toast.LENGTH_SHORT).show()
    }

    private fun stopMonitoring() {
        stopService(Intent(this, MonitorService::class.java))
        monitorStatus.text = "●  Đã dừng theo dõi"
        Toast.makeText(this, "Đã dừng theo dõi.", Toast.LENGTH_SHORT).show()
    }

    private fun makeButton(label: String, primary: Boolean, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (primary) Color.WHITE else ink)
            background = rounded(if (primary) accent else Color.rgb(235, 239, 245), 11)
            setPadding(dp(7), 0, dp(7), 0)
            setOnClickListener { action() }
        }

    private fun makeSmallButton(label: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(ink)
            background = rounded(Color.rgb(235, 239, 245), 11)
            setOnClickListener { action() }
        }

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 70)
        }
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }
}
