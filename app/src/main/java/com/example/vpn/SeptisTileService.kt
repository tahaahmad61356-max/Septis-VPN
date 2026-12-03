package com.example.vpn

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.R
import com.example.SeptisApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class SeptisTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        val app = application as? SeptisApplication ?: return
        collectJob?.cancel()
        collectJob = scope.launch {
            app.vpnEngine.state.collectLatest { state ->
                updateTileUi(state)
            }
        }
    }

    override fun onStopListening() {
        collectJob?.cancel()
        collectJob = null
        super.onStopListening()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        val app = application as? SeptisApplication ?: return
        val engine = app.vpnEngine
        val current = engine.state.value

        when (current.status) {
            VpnStatus.CONNECTED,
            VpnStatus.NO_INTERNET,
            VpnStatus.CONNECTING,
            VpnStatus.RECONNECTING -> {
                scope.launch { engine.disconnect(userInitiated = true) }
            }
            VpnStatus.DISCONNECTED,
            VpnStatus.SERVER_UNREACHABLE,
            VpnStatus.AUTH_FAILED,
            VpnStatus.ERROR -> {
                val prepIntent = engine.prepareVpnIntent()
                if (prepIntent != null) {
                    launchPermissionActivity()
                } else {
                    scope.launch { engine.connect() }
                }
            }
            VpnStatus.DISCONNECTING -> Unit
        }
    }

    private fun launchPermissionActivity() {
        val intent = Intent(this, VpnPermissionActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                100,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTileUi(state: VpnEngineState) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.tile_label)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_septis)

        when (state.status) {
            VpnStatus.CONNECTED -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "${state.activeServerName} • ON"
                }
                tile.contentDescription = "SEPTIS VPN connected to ${state.activeServerName}"
            }
            VpnStatus.NO_INTERNET -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "No Internet"
                }
                tile.contentDescription = "SEPTIS VPN connected but no internet"
            }
            VpnStatus.SERVER_UNREACHABLE -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Server Unreachable"
                }
                tile.contentDescription = "SEPTIS VPN server unreachable"
            }
            VpnStatus.AUTH_FAILED -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Auth Failed"
                }
                tile.contentDescription = "SEPTIS VPN authentication failed"
            }
            VpnStatus.CONNECTING -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Connecting..."
                }
                tile.contentDescription = "SEPTIS VPN connecting"
            }
            VpnStatus.RECONNECTING -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Reconnecting..."
                }
                tile.contentDescription = "SEPTIS VPN reconnecting"
            }
            VpnStatus.DISCONNECTING -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Disconnecting..."
                }
                tile.contentDescription = "SEPTIS VPN disconnecting"
            }
            VpnStatus.ERROR -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Setup required"
                }
                tile.contentDescription = "SEPTIS VPN error: ${state.errorMessage}"
            }
            VpnStatus.DISCONNECTED -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Tap to connect"
                }
                tile.contentDescription = "SEPTIS VPN disconnected"
            }
        }
        tile.updateTile()
    }

    companion object {
        fun requestTileRefresh(context: Context) {
            runCatching {
                requestListeningState(
                    context,
                    ComponentName(context, SeptisTileService::class.java)
                )
            }
        }
    }
}
