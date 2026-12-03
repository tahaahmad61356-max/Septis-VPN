package com.example.vpn

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.example.MainActivity
import com.example.SeptisApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class VpnPermissionActivity : ComponentActivity() {

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val app = application as? SeptisApplication
        if (result.resultCode == Activity.RESULT_OK && app != null) {
            app.vpnEngine.clearPermissionFlag()
            CoroutineScope(Dispatchers.IO).launch {
                app.vpnEngine.connect()
            }
        } else {
            // If no server is configured or permission denied, open main UI cleanly
            startActivity(Intent(this, MainActivity::class.java))
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prepIntent = VpnService.prepare(this)
        if (prepIntent != null) {
            vpnPermissionLauncher.launch(prepIntent)
        } else {
            val app = application as? SeptisApplication
            if (app != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    app.vpnEngine.connect()
                }
            }
            finish()
        }
    }
}
