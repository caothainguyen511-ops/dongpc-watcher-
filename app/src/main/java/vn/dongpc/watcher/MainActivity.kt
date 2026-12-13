package vn.dongpc.watcher

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ScrollView
import android.widget.Toast

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("watcher", MODE_PRIVATE) }
    private val checks = mutableListOf<CheckBox>()
    private val machines = listOf(
        "Cấu hình 1 · RTX 2060/2060 SUPER · RAM 32GB · 4.000đ/giờ",
        "Cấu hình 2 · RTX 5060 · RAM 32GB · 6.000đ/giờ",
        "Cấu hình 3 · RTX 2060/2060 SUPER · RAM 16GB · 3.000đ/giờ",
        "Cấu hình 4 · RX 5700XT · RAM 32GB · 5.000đ/giờ"
    )
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermission()
        buildUi()
    }
    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 26, 22, 22)
            setBackgroundColor(0xFFF7F8FA.toInt())
        }
        root.addView(TextView(this).apply {
            text = "DongPC Watcher"; textSize = 25f
            setTextColor(0xFF17191C.toInt()); setPadding(0, 0, 0, 8)
        })
        root.addView(TextView(this).apply {
            text = "Chọn cấu hình muốn theo dõi. Có máy là báo ngay, không tự thuê."
            textSize = 14f; setTextColor(0xFF626B75.toInt()); setPadding(0, 0, 0, 18)
        })
        root.addView(Button(this).apply {
            text = "Chọn tất cả / Bỏ chọn tất cả"
            setOnClickListener {
                val selectAll = checks.any { !it.isChecked }
                checks.forEach { it.isChecked = selectAll }; saveSelection()
            }
        }, matchWrap())
        machines.forEachIndexed { index, label ->
            val cb = CheckBox(this).apply {
                text = label; textSize = 14f; setTextColor(0xFF24282D.toInt())
                setPadding(8, 13, 8, 13)
                isChecked = prefs.getBoolean("machine_$index", index == 1)
                setOnCheckedChangeListener { _, _ -> saveSelection() }
            }
            checks.add(cb); root.addView(cb, matchWrap())
        }
        root.addView(Button(this).apply {
            text = "Đăng nhập / kiểm tra DongPC"
            setOnClickListener { startActivity(Intent(this@MainActivity, LoginActivity::class.java)) }
        }, matchWrap())
        root.addView(Button(this).apply {
            text = "BẮT ĐẦU THEO DÕI NỀN"
            setOnClickListener {
                saveSelection()
                if (checks.none { it.isChecked }) {
                    Toast.makeText(this@MainActivity, "Chọn ít nhất một cấu hình trước đã.", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                val i = Intent(this@MainActivity, MonitorService::class.java).setAction(MonitorService.ACTION_START)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
                Toast.makeText(this@MainActivity, "Đã yêu cầu bật theo dõi nền.", Toast.LENGTH_SHORT).show()
            }
        }, matchWrap())
        root.addView(Button(this).apply {
            text = "DỪNG THEO DÕI"
            setOnClickListener { stopService(Intent(this@MainActivity, MonitorService::class.java)) }
        }, matchWrap())
        root.addView(TextView(this).apply {
            text = "Đăng nhập trong cửa sổ DongPC trước khi bật theo dõi. Theo dõi nền dùng pin; hãy cho phép thông báo và đặt pin ứng dụng thành Không hạn chế để tăng độ ổn định."
            textSize = 12f; setTextColor(0xFF68717B.toInt()); setPadding(0, 18, 0, 0)
        })
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
    }
    private fun saveSelection() {
        prefs.edit().apply { checks.forEachIndexed { index, cb -> putBoolean("machine_$index", cb.isChecked) } }.apply()
    }
    private fun matchWrap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 7 }
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 70)
    }
}
