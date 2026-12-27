package com.samajit.nettoggle

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {
    private val requestCodeShizuku = 100
    private val requestCodePhoneState = 101
    private lateinit var txtStatus: TextView

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        txtStatus.text = if (grantResult == PackageManager.PERMISSION_GRANTED) {
            "Shizuku Ready! Add the Quick Settings tile."
        } else {
            "Shizuku permission denied"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        txtStatus = findViewById(R.id.txtStatus)
        findViewById<Button>(R.id.btnGrantPermission).setOnClickListener {
            when {
                checkSelfPermission(Manifest.permission.READ_PHONE_STATE) !=
                    PackageManager.PERMISSION_GRANTED -> {
                    requestPermissions(
                        arrayOf(Manifest.permission.READ_PHONE_STATE),
                        requestCodePhoneState
                    )
                }
                !Shizuku.pingBinder() -> txtStatus.text = "Shizuku is not running!"
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ->
                    txtStatus.text = "All permissions ready! Add the Quick Settings tile."
                else -> Shizuku.requestPermission(requestCodeShizuku)
            }
        }

        Shizuku.addRequestPermissionResultListener(permissionListener)
        updateStatus()
    }

    private fun updateStatus() {
        txtStatus.text = when {
            checkSelfPermission(Manifest.permission.READ_PHONE_STATE) !=
                PackageManager.PERMISSION_GRANTED ->
                "Grant Phone permission to enable Auto mode during calls"
            !Shizuku.pingBinder() -> "Shizuku is not running"
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ->
                "All permissions ready! Add the Quick Settings tile."
            else -> "Tap below to grant Shizuku permission"
        }
    }

    @Deprecated("Deprecated in Android, retained for compatibility with the current Activity setup")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestCodePhoneState) updateStatus()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }
}
