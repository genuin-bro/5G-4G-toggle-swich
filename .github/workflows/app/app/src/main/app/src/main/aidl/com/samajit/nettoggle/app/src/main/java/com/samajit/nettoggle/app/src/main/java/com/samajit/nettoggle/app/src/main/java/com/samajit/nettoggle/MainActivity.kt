package com.samajit.nettoggle

import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private val REQUEST_CODE_SHIZUKU = 100
    private lateinit var txtStatus: TextView

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            txtStatus.text = "Shizuku Ready! Add the Quick Settings tile."
        } else {
            txtStatus.text = "Permission Denied"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        txtStatus = findViewById(R.id.txtStatus)
        val btnGrant = findViewById<Button>(R.id.btnGrantPermission)

        Shizuku.addRequestPermissionResultListener(permissionListener)

        btnGrant.setOnClickListener {
            if (!Shizuku.pingBinder()) {
                txtStatus.text = "Shizuku is not running!"
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                txtStatus.text = "Already Granted! Add the tile."
            } else {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            }
        }

        updateStatus()
    }

    private fun updateStatus() {
        txtStatus.text = when {
            !Shizuku.pingBinder() -> "Shizuku is not running"
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> "Shizuku Ready! Add the tile."
            else -> "Tap below to grant Shizuku permission"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(permissionListener)
    }
}
