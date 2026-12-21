package com.example.chesshelper

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    // ชื่อแอปเกมที่จะเปิดให้อัตโนมัติ (เปลี่ยนได้ถ้าชื่อในเครื่องไม่ตรง)
    private val TARGET_LABEL = "chess club"
    private val REQ = 1

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val tv = TextView(this).apply {
            text = "ผู้ช่วยหมากรุก\n\nกดเริ่มใช้งาน อนุญาตการแสดงทับแอปอื่นและการบันทึกหน้าจอ แล้วแอปจะเปิด Chess Club ให้เอง"
            textSize = 18f; gravity = Gravity.CENTER
        }
        val btn = Button(this).apply { text = "เริ่มใช้งาน"; setOnClickListener { go() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(48, 48, 48, 48)
            addView(tv); addView(btn)
        })
    }

    private fun go() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            Toast.makeText(this, "เปิดสิทธิ์ แสดงทับแอปอื่น แล้วกลับมากดอีกครั้ง", Toast.LENGTH_LONG).show()
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        val mpm = getSystemService(MediaProjectionManager::class.java)
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ)
    }

    @Deprecated("ok")
    override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        super.onActivityResult(rc, res, d)
        if (rc == REQ && res == RESULT_OK && d != null) {
            startForegroundService(Intent(this, CaptureService::class.java).putExtra("code", res).putExtra("data", d))
            Handler(Looper.getMainLooper()).postDelayed({ launchChess() }, 700)
        }
    }

    private fun launchChess() {
        val pm = packageManager
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val app = pm.queryIntentActivities(q, 0).firstOrNull { it.loadLabel(pm).toString().contains(TARGET_LABEL, true) }
        val i = app?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
        if (i != null) startActivity(i)
        else Toast.makeText(this, "ไม่พบแอป Chess Club กรุณาเปิดเองได้เลย", Toast.LENGTH_LONG).show()
    }
}
