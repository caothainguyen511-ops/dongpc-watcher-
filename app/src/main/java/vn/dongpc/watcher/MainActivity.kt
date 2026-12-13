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
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Switch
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
    private lateinit var header: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var selectionText: TextView
    private lateinit var autoRentSwitch: Switch
    private lateinit var backButton: Button
    private var fullscreen = false

    private val ink = Color.rgb(39, 43, 59)
    private val muted = Color.rgb(112, 119, 137)
    private val orange = Color.rgb(238, 91, 48)
    private val purple = Color.rgb(91, 76, 190)
    private val page = Color.rgb(247, 247, 252)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(255, 243, 236)
        window.navigationBarColor = Color.WHITE
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        requestNotificationPermission()
        buildUi()
    }

    private fun buildUi() {
        val root = FrameLayout(this).apply { setBackgroundColor(page) }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(page)
        }
        header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(12))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(255, 244, 237), Color.rgb(241, 239, 255))).apply {
                cornerRadii = floatArrayOf(0f,0f,0f,0f,dp(22).toFloat(),dp(22).toFloat(),dp(22).toFloat(),dp(22).toFloat())
            }
        }
        val titleRow = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        titleRow.addView(TextView(this).apply {
            text = "DongPC Watcher"
            textSize = 22f
            setTextColor(ink)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }, LinearLayout.LayoutParams(0,-2,1f))
        titleRow.addView(makeButton("↻", false) { webView.reload() })
        header.addView(titleRow)
        header.addView(TextView(this).apply {
            text = "Canh máy trống · Mở DongPC ngay trong ứng dụng"
            textSize = 12f; setTextColor(muted); setPadding(0,dp(3),0,dp(11))
        })
        val statusCard = LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; setPadding(dp(13),dp(10),dp(13),dp(10))
            background = rounded(Color.WHITE,15)
        }
        statusText = TextView(this).apply {
            text = "●  Chưa bật theo dõi"; textSize=13f; setTextColor(purple); typeface=Typeface.DEFAULT_BOLD
        }
        selectionText = TextView(this).apply { textSize=12f; setTextColor(muted); setPadding(0,dp(3),0,0) }
        statusCard.addView(statusText); statusCard.addView(selectionText)
        header.addView(statusCard)
        val controls = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(0,dp(9),0,0) }
        controls.addView(makeButton("Chọn máy",false){showMachinePicker()}, LinearLayout.LayoutParams(0,dp(43),1f).apply{marginEnd=dp(7)})
        controls.addView(makeButton("Bật theo dõi",true){startMonitoring()}, LinearLayout.LayoutParams(0,dp(43),1.15f).apply{marginEnd=dp(7)})
        controls.addView(makeButton("Dừng",false){stopMonitoring()}, LinearLayout.LayoutParams(0,dp(43),0.7f))
        header.addView(controls)

        val autoRow = LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL
            setPadding(dp(13),dp(7),dp(13),dp(7)); setBackground(rounded(Color.rgb(255,250,244),13))
        }
        val autoLabel = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        autoLabel.addView(TextView(this).apply {
            text="Tự động mở bước thuê"; textSize=14f; setTextColor(ink); typeface=Typeface.DEFAULT_BOLD
        })
        autoLabel.addView(TextView(this).apply {
            text="Mặc định tắt · Có máy sẽ mở DongPC để bạn xác nhận thuê"
            textSize=10f; setTextColor(muted)
        })
        autoRow.addView(autoLabel,LinearLayout.LayoutParams(0,-2,1f))
        autoRentSwitch = Switch(this).apply {
            isChecked = prefs.getBoolean("auto_open_rent_enabled",false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("auto_open_rent_enabled",checked).apply()
                Toast.makeText(this@MainActivity, if(checked) "Đã bật mở nhanh DongPC khi có máy. Bạn vẫn xác nhận thuê." else "Đã tắt mở nhanh.",Toast.LENGTH_LONG).show()
            }
        }
        autoRow.addView(autoRentSwitch)
        header.addView(autoRow,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})
        column.addView(header,LinearLayout.LayoutParams(-1,-2))

        backButton = makeButton("←  Quay lại bảng điều khiển",true) { setFullscreen(false) }
        backButton.visibility = View.GONE
        column.addView(backButton,LinearLayout.LayoutParams(-1,dp(48)).apply{setMargins(dp(10),dp(6),dp(10),dp(4))})

        webView = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled=true; settings.domStorageEnabled=true
            settings.loadsImagesAutomatically=true; settings.javaScriptCanOpenWindowsAutomatically=true
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this,true)
            webViewClient=WebViewClient(); webChromeClient=WebChromeClient()
            loadUrl(MonitorService.PAGE_URL)
        }
        column.addView(webView,LinearLayout.LayoutParams(-1,0,1f))
        val openFull = makeButton("Mở DongPC toàn màn hình",true) { setFullscreen(true) }
        column.addView(openFull,LinearLayout.LayoutParams(-1,dp(49)).apply{setMargins(dp(12),dp(7),dp(12),dp(8))})
        root.addView(column,FrameLayout.LayoutParams(-1,-1))
        setContentView(root)
        refreshSelectionSummary()
        if (intent.getBooleanExtra("open_dongpc_fullscreen", false)) setFullscreen(true)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.getBooleanExtra("open_dongpc_fullscreen", false) == true) setFullscreen(true)
    }

    private fun setFullscreen(value:Boolean) {
        fullscreen=value
        header.visibility=if(value) View.GONE else View.VISIBLE
        backButton.visibility=if(value) View.VISIBLE else View.GONE
        // Hide the bottom full-screen action while already in full-screen mode.
        val col=webView.parent as LinearLayout
        if(col.childCount>0) col.getChildAt(col.childCount-1).visibility=if(value) View.GONE else View.VISIBLE
        window.statusBarColor=if(value) Color.WHITE else Color.rgb(255,243,236)
    }

    private fun showMachinePicker() {
        val checked=BooleanArray(4){prefs.getBoolean("machine_$it",it==1)}
        AlertDialog.Builder(this).setTitle("Chọn cấu hình cần theo dõi")
            .setMultiChoiceItems(machines.toTypedArray(),checked){_,which,isChecked->checked[which]=isChecked}
            .setPositiveButton("Lưu"){_,_->prefs.edit().apply{checked.forEachIndexed{i,v->putBoolean("machine_$i",v)}}.apply();refreshSelectionSummary()}
            .setNeutralButton("Chọn tất cả"){_,_->prefs.edit().apply{(0..3).forEach{putBoolean("machine_$it",true)}}.apply();refreshSelectionSummary()}
            .setNegativeButton("Huỷ",null).show()
    }
    private fun selectedCount()=(0..3).count{prefs.getBoolean("machine_$it",it==1)}
    private fun refreshSelectionSummary() {
        selectionText.text="Đang chọn ${selectedCount()}/4 cấu hình · Theo dõi nền mỗi 45 giây"
    }
    private fun startMonitoring() {
        if(selectedCount()==0){Toast.makeText(this,"Chọn ít nhất một cấu hình.",Toast.LENGTH_LONG).show();return}
        val i=Intent(this,MonitorService::class.java).setAction(MonitorService.ACTION_START)
        if(Build.VERSION.SDK_INT>=26) startForegroundService(i) else startService(i)
        statusText.text="●  Đã bật yêu cầu theo dõi nền"
    }
    private fun stopMonitoring() {
        stopService(Intent(this,MonitorService::class.java));statusText.text="●  Đã dừng theo dõi"
    }
    private fun makeButton(label:String,primary:Boolean,action:()->Unit)=Button(this).apply{
        text=label;textSize=12f;isAllCaps=false;typeface=Typeface.DEFAULT_BOLD
        setTextColor(if(primary)Color.WHITE else ink)
        background=rounded(if(primary)orange else Color.WHITE,12)
        setPadding(dp(6),0,dp(6),0);setOnClickListener{action()}
    }
    private fun rounded(color:Int,radius:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(radius).toFloat()}
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun requestNotificationPermission(){
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),70)
    }
    override fun onBackPressed(){
        if(fullscreen){setFullscreen(false);return}
        if(::webView.isInitialized && webView.canGoBack())webView.goBack() else super.onBackPressed()
    }
    override fun onDestroy(){
        if(::webView.isInitialized){webView.stopLoading();webView.destroy()}
        super.onDestroy()
    }
}