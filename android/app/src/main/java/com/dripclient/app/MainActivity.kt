package com.dripclient.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dripclient.app.ui.DripAppRoot

/**
 * The single Activity. The overlay opens it with [EXTRA_ROUTE]; the route is sanitized and consumed once
 * (docs/ARCHITECTURE.md 7). No browsable deep links.
 */
class MainActivity : ComponentActivity() {

    private var requestedRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestedRoute = intent?.getStringExtra(EXTRA_ROUTE)
        val container = (application as DripApp).container
        setContent {
            DripAppRoot(
                container = container,
                requestedRoute = requestedRoute,
                onRouteConsumed = { requestedRoute = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedRoute = intent.getStringExtra(EXTRA_ROUTE)
    }

    override fun onResume() {
        super.onResume()
        // Permission may have been granted or revoked while we were away.
        val container = (application as DripApp).container
        container.onReturnedToForeground()
    }

    companion object {
        const val EXTRA_ROUTE = "route"
    }
}
