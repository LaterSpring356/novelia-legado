// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.core.performance

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.PowerManager
import androidx.core.content.ContextCompat
import io.novelia.performance.DevicePerformanceClassifier
import io.novelia.performance.PreloadEnvironment
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class AndroidPerformanceEnvironment(context: Context) {
    private val appContext = context.applicationContext
    private val activityManager = appContext.getSystemService(ActivityManager::class.java)
    private val connectivityManager = appContext.getSystemService(ConnectivityManager::class.java)
    private val powerManager = appContext.getSystemService(PowerManager::class.java)

    fun current(): PreloadEnvironment {
        val capabilities = connectivityManager
            ?.getNetworkCapabilities(connectivityManager.activeNetwork)
        val metered = capabilities == null ||
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return PreloadEnvironment(
            tier = DevicePerformanceClassifier.classify(
                lowRamDevice = activityManager?.isLowRamDevice == true,
                memoryClassMb = activityManager?.memoryClass ?: 0,
            ),
            meteredNetwork = metered,
            powerSaveMode = powerManager?.isPowerSaveMode == true,
        )
    }

    fun observe(): Flow<PreloadEnvironment> = callbackFlow {
        fun sendCurrent() {
            trySend(current())
        }

        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = sendCurrent()
            override fun onLost(network: Network) = sendCurrent()
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) = sendCurrent()
        }
        val powerReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = sendCurrent()
        }

        val networkRequest = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        connectivityManager?.registerNetworkCallback(networkRequest, networkCallback)
        ContextCompat.registerReceiver(
            appContext,
            powerReceiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        sendCurrent()

        awaitClose {
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
            runCatching { appContext.unregisterReceiver(powerReceiver) }
        }
    }.distinctUntilChanged()

}
