package com.quadremote

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import java.util.UUID

data class MidiTarget(val name: String, val ble: BluetoothDevice, val remembered: Boolean = false)

@SuppressLint("MissingPermission")
class MidiController(context: Context) {
    private val midiManager = context.getSystemService(Context.MIDI_SERVICE) as MidiManager
    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val handler = Handler(Looper.getMainLooper())

    private var device: MidiDevice? = null
    private var port: MidiInputPort? = null

    var status by mutableStateOf("Not connected"); private set
    var connectedName by mutableStateOf<String?>(null); private set
    var connecting by mutableStateOf(false); private set
    var scanning by mutableStateOf(false); private set
    val found = mutableStateListOf<MidiTarget>()

    /** MIDI channel 0..15 (shown as 1..16). Match "MIDI Input Channel" on the QC, or set it to OMNI. */
    var channel by mutableIntStateOf(0)

    private val prefs = context.getSharedPreferences("ble", Context.MODE_PRIVATE)
    val log = mutableStateListOf<String>()
    private var attempt = 0
    private val timeout = Runnable { stopScan() }
    private val removed = object : MidiManager.DeviceCallback() {
        override fun onDeviceRemoved(info: MidiDeviceInfo) {
            if (device?.info?.id == info.id) lost()
        }
    }

    @Suppress("DEPRECATION")
    fun observe() = midiManager.registerDeviceCallback(removed, handler)

    fun dispose() {
        midiManager.unregisterDeviceCallback(removed)
        close()
    }

    private fun lost() {
        close()
        status = "Connection lost"
    }

    fun permissionDenied() { status = "Bluetooth scan permission needed" }

    private val scanCb = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!scanning) return
            val d = result.device
            if (found.none { it.ble.address == d.address }) {
                val n = d.name ?: result.scanRecord?.deviceName ?: d.address
                found.add(MidiTarget(n, d))
            }
        }
        override fun onScanFailed(errorCode: Int) { status = "Scan failed ($errorCode)"; scanning = false; handler.removeCallbacks(timeout) }
    }

    fun startScan() {
        if (scanning) return
        found.clear()
        status = "Not connected"
        val adapter = btManager.adapter
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) { status = "Bluetooth is off"; return }
        prefs.getString("address", null)?.let { address ->
            found.add(MidiTarget(prefs.getString("name", null) ?: address,
                adapter.getRemoteDevice(address), true))
        }
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(BLE_MIDI_SERVICE)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(listOf(filter), settings, scanCb)
            scanning = true
            handler.postDelayed(timeout, 8000)
        } catch (e: SecurityException) { status = "Bluetooth permission needed" }
    }

    fun stopScan() {
        handler.removeCallbacks(timeout)
        if (!scanning) return
        try { btManager.adapter?.bluetoothLeScanner?.stopScan(scanCb) } catch (_: Exception) {}
        scanning = false
    }

    fun connect(t: MidiTarget) {
        close()
        val token = attempt
        connecting = true
        status = "Connecting to ${t.name}…"
        val listener = MidiManager.OnDeviceOpenedListener { dev ->
            if (token != attempt) {
                runCatching { dev?.close() }
                return@OnDeviceOpenedListener
            }
            connecting = false
            val p = dev?.openInputPort(0)
            if (dev == null || p == null) {
                runCatching { dev?.close() }
                status = "Couldn't open ${t.name}"
                return@OnDeviceOpenedListener
            }
            device = dev; port = p
            prefs.edit().putString("address", t.ble.address).putString("name", t.name).apply()
            connectedName = t.name
            status = "Connected: ${t.name}"
        }
        try {
            midiManager.openBluetoothDevice(t.ble, listener, handler)
            handler.postDelayed({
                if (attempt == token && connecting) {
                    close()
                    status = "Connection timed out"
                }
            }, 20000)
        } catch (e: RuntimeException) {
            close()
            status = "Could not connect"
        }
    }

    fun close() {
        attempt++
        connecting = false
        stopScan()
        try { port?.close() } catch (_: Exception) {}
        try { device?.close() } catch (_: Exception) {}
        port = null; device = null; connectedName = null
        status = "Not connected"
    }

    val connected: Boolean get() = connectedName != null

    fun cc(number: Int, value: Int) =
        send(byteArrayOf((0xB0 or channel).toByte(), number.toByte(), value.toByte()))

    fun pc(program: Int) =
        send(byteArrayOf((0xC0 or channel).toByte(), program.toByte()))

    private fun send(bytes: ByteArray) {
        val p = port ?: run { status = "Not connected — tap Connect"; return }
        try {
            p.send(bytes, 0, bytes.size)
            val message = if (bytes.size == 2) "PC ${bytes[1]}" else "CC ${bytes[1]} = ${bytes[2]}"
            log.add(0, "Ch ${channel + 1}   $message")
            if (log.size > 50) log.removeAt(50)
        } catch (e: IOException) { lost() }
    }

    companion object {
        val BLE_MIDI_SERVICE: UUID = UUID.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700")
    }
}
