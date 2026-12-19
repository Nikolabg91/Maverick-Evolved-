package com.maverick.launcher.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

enum class NetworkStatus { WIFI, ETHERNET, OTHER, NONE }
enum class BluetoothStatus { ON, OFF, UNAVAILABLE }

/** Baterija (TV uredjaji je obicno nemaju -> present = false, ikonica se ne prikazuje). */
data class BatteryStatus(val present: Boolean = false, val level: Int = 0, val charging: Boolean = false)

class SystemStatusRepository(private val context: Context) {

    private val cm = context.getSystemService(ConnectivityManager::class.java)

    fun currentNetwork(): NetworkStatus {
        val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) } ?: return NetworkStatus.NONE
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkStatus.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkStatus.ETHERNET
            else -> NetworkStatus.OTHER
        }
    }

    fun network(): Flow<NetworkStatus> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(currentNetwork()) }
            override fun onLost(network: Network) { trySend(currentNetwork()) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(currentNetwork())
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(request, callback)
        trySend(currentNetwork())
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    @SuppressLint("MissingPermission")
    fun currentBluetooth(): BluetoothStatus {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: return BluetoothStatus.UNAVAILABLE
        return try {
            if (adapter.isEnabled) BluetoothStatus.ON else BluetoothStatus.OFF
        } catch (e: SecurityException) {
            BluetoothStatus.UNAVAILABLE
        }
    }

    fun bluetooth(): Flow<BluetoothStatus> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) { trySend(currentBluetooth()) }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        trySend(currentBluetooth())
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    /** Stanje baterije; prijemnik je "sticky", pa se odmah dobija trenutna vrednost. */
    fun battery(): Flow<BatteryStatus> = callbackFlow {
        fun parse(i: Intent?): BatteryStatus {
            if (i == null) return BatteryStatus()
            val level = i.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val status = i.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)
            return BatteryStatus(
                present = i.getBooleanExtra(android.os.BatteryManager.EXTRA_PRESENT, false) && level >= 0,
                level = level * 100 / scale,
                charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING || status == android.os.BatteryManager.BATTERY_STATUS_FULL,
            )
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { trySend(parse(i)) }
        }
        val sticky = ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(parse(sticky))
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()
}
