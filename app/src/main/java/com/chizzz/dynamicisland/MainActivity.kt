package com.chizzz.dynamicisland

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.chizzz.dynamicisland.data.IslandPrefs
import com.chizzz.dynamicisland.data.IslandStateManager
import com.chizzz.dynamicisland.model.EventType
import com.chizzz.dynamicisland.model.IslandEvent

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: IslandPrefs

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        Toast.makeText(this, "Đã cập nhật quyền hệ thống!", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = IslandPrefs(this)

        findViewById<Button>(R.id.btnPermAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnPermNotification).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        findViewById<Button>(R.id.btnPermRuntime).setOnClickListener {
            val perms = mutableListOf(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                perms.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            permissionLauncher.launch(perms.toTypedArray())
        }

        setupCalibrationSliders()
        setupTestButtons()
    }

    private fun setupCalibrationSliders() {
        val tvX = findViewById<TextView>(R.id.tvOffsetX)
        val seekX = findViewById<SeekBar>(R.id.seekOffsetX)
        seekX.progress = prefs.offsetX + 300
        tvX.text = "Vị trí ngang (X): ${prefs.offsetX} px"
        seekX.setOnSeekBarChangeListener(simpleSeekListener { p ->
            val realX = p - 300
            prefs.offsetX = realX
            tvX.text = "Vị trí ngang (X): $realX px"
            IslandStateManager.notifyConfigChanged()
        })

        val tvY = findViewById<TextView>(R.id.tvOffsetY)
        val seekY = findViewById<SeekBar>(R.id.seekOffsetY)
        seekY.progress = prefs.offsetY
        tvY.text = "Vị trí dọc (Y): ${prefs.offsetY} px"
        seekY.setOnSeekBarChangeListener(simpleSeekListener { p ->
            prefs.offsetY = p
            tvY.text = "Vị trí dọc (Y): $p px"
            IslandStateManager.notifyConfigChanged()
        })

        val tvW = findViewById<TextView>(R.id.tvPillWidth)
        val seekW = findViewById<SeekBar>(R.id.seekPillWidth)
        seekW.progress = prefs.pillWidthDp
        tvW.text = "Độ rộng viên thuốc: ${prefs.pillWidthDp} dp"
        seekW.setOnSeekBarChangeListener(simpleSeekListener { p ->
            val w = p.coerceAtLeast(80)
            prefs.pillWidthDp = w
            tvW.text = "Độ rộng viên thuốc: $w dp"
            IslandStateManager.notifyConfigChanged()
        })

        val tvH = findViewById<TextView>(R.id.tvPillHeight)
        val seekH = findViewById<SeekBar>(R.id.seekPillHeight)
        seekH.progress = prefs.pillHeightDp
        tvH.text = "Độ cao viên thuốc: ${prefs.pillHeightDp} dp"
        seekH.setOnSeekBarChangeListener(simpleSeekListener { p ->
            val h = p.coerceAtLeast(24)
            prefs.pillHeightDp = h
            tvH.text = "Độ cao viên thuốc: $h dp"
            IslandStateManager.notifyConfigChanged()
        })
    }

    private fun setupTestButtons() {
        findViewById<Button>(R.id.btnTestNotif).setOnClickListener {
            IslandStateManager.postEvent(
                IslandEvent(
                    type = EventType.NOTIFICATION,
                    title = "Tin nhắn mới",
                    subtitle = "Giữ vào đảo để mở rộng, vuốt ngang để tắt!",
                    iconRes = R.drawable.ic_bell,
                    autoDismissMs = 5000L
                )
            )
        }

        findViewById<Button>(R.id.btnTestCharging).setOnClickListener {
            IslandStateManager.postEvent(
                IslandEvent(
                    type = EventType.CHARGING,
                    title = "Đang sạc nhanh",
                    subtitle = "Pin hiện tại 88%",
                    badgeText = "88%",
                    iconRes = R.drawable.ic_battery,
                    autoDismissMs = 4000L
                )
            )
        }

        findViewById<Button>(R.id.btnTestTimer).setOnClickListener {
            IslandStateManager.startDemoTimer(30)
            Toast.makeText(this, "Đã bật hẹn giờ 30s! Mở thêm nhạc để xem tách đôi đảo.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun simpleSeekListener(onChanged: (Int) -> Unit) =
        object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) onChanged(progress)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        }
}
