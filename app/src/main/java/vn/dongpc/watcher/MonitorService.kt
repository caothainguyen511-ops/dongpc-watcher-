package vn.dongpc.watcher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.view.ContextThemeWrapper
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONTokener

class MonitorService : Service() {
    companion object {
        const val PAGE_URL = "https://dongpc.net/play"
        const val ACTION_START = "vn.dongpc.watcher.START"
        private const val CHANNEL_ID = "dongpc_monitor"
        private const val NOTIFICATION_ID = 10
        private const val CHECK_INTERVAL_MS = 45_000L
    }
    private val handler = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var isChecking = false
    private val prefs by lazy { getSharedPreferences("watcher", MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, ongoingNotification("Đang khởi động bộ theo dõi…"))
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DongPCWatcher:Monitor").apply {
            setReferenceCounted(false); acquire()
        }
        createMonitorWebView()
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (webView == null) createMonitorWebView()
        return START_STICKY
    }
    private fun createMonitorWebView() {
        if (webView != null) return
        val wv = WebView(ContextThemeWrapper(this, android.R.style.Theme_Material_Light))
        webView = wv
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.settings.loadsImagesAutomatically = false
        wv.settings.blockNetworkImage = true
        wv.settings.cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                if (url?.startsWith(PAGE_URL) == true) handler.postDelayed({ inspectPage() }, 1800)
            }
        }
        wv.loadUrl(PAGE_URL)
    }
    private fun inspectPage() {
        val wv = webView ?: return
        if (isChecking) return
        isChecking = true
        val selected = (0..3).filter { prefs.getBoolean("machine_$it", it == 1) }
        if (selected.isEmpty()) { isChecking = false; stopSelf(); return }
        val js = """
            (function() {
              const norm = s => (s || '').replace(/\s+/g, ' ').trim();
              const out = [];
              for (let n = 1; n <= 4; n++) {
                const candidates = Array.from(document.querySelectorAll('body *')).filter(e => norm(e.textContent) === 'Cấu hình ' + n);
                let card = null;
                for (const h of candidates) {
                  let p = h;
                  for (let depth = 0; p && depth < 10; depth++, p = p.parentElement) {
                    const t = norm(p.innerText || p.textContent);
                    if (t.includes('Hết máy') || t.includes('Thuê ngay')) { card = p; break; }
                  }
                  if (card) break;
                }
                if (!card) { out.push({id:n-1, status:'unknown'}); continue; }
                const t = norm(card.innerText || card.textContent);
                if (t.includes('Thuê ngay')) out.push({id:n-1, status:'available'});
                else if (t.includes('Hết máy')) out.push({id:n-1, status:'unavailable'});
                else out.push({id:n-1, status:'unknown'});
              }
              return JSON.stringify(out);
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { raw ->
            try {
                val decoded = if (raw == null || raw == "null") "" else JSONTokener(raw).nextValue().toString()
                val arr = JSONArray(decoded)
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optInt("id", -1)
                    val status = item.optString("status")
                    if (id in selected && (status == "available" || status == "unavailable")) {
                        val available = status == "available"
                        val key = "last_available_$id"
                        val hadBaseline = prefs.contains(key)
                        val wasAvailable = prefs.getBoolean(key, false)
                        if (available && (!hadBaseline || !wasAvailable)) sendAvailableNotification(id)
                        prefs.edit().putBoolean(key, available).apply()
                    }
                }
                updateOngoing("Đang theo dõi " + selected.size + " cấu hình · kiểm tra mỗi 45 giây")
            } catch (_: Exception) {
                updateOngoing("Đang theo dõi · chưa đọc được trạng thái trang")
            } finally {
                isChecking = false
                handler.postDelayed({ webView?.reload() }, CHECK_INTERVAL_MS)
            }
        }
    }
    private fun sendAvailableNotification(id: Int) {
        val names = arrayOf(
            "Cấu hình 1 · RTX 2060/2060 SUPER · RAM 32GB",
            "Cấu hình 2 · RTX 5060 · RAM 32GB",
            "Cấu hình 3 · RTX 2060/2060 SUPER · RAM 16GB",
            "Cấu hình 4 · RX 5700XT · RAM 32GB"
        )
        val openIntent = Intent(this, MainActivity::class.java).apply {\n            if (prefs.getBoolean("auto_open_rent_enabled", false)) putExtra("open_dongpc_fullscreen", true)\n        }\n        val open = PendingIntent.getActivity(this, 100 + id, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("DongPC: Có máy trống!")
            .setContentText(names[id] + " · Mở DongPC để thuê")
            .setStyle(Notification.BigTextStyle().bigText(names[id] + " hiện có máy. Nhấn để mở trang DongPC; việc thuê và thanh toán vẫn do bạn xác nhận."))
            .setContentIntent(open).setAutoCancel(true).setPriority(Notification.PRIORITY_HIGH)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(100 + id, builder.build())
    }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Theo dõi DongPC", NotificationManager.IMPORTANCE_HIGH)
            channel.description = "Thông báo khi cấu hình máy được chọn có máy trống"
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }
    private fun ongoingNotification(message: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        return builder.setSmallIcon(android.R.drawable.ic_menu_search).setContentTitle("DongPC Watcher")
            .setContentText(message).setOngoing(true).setPriority(Notification.PRIORITY_LOW).build()
    }
    private fun updateOngoing(message: String) {
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, ongoingNotification(message))
    }
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        webView?.stopLoading(); webView?.destroy(); webView = null
        wakeLock?.let { if (it.isHeld) it.release() }; wakeLock = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
