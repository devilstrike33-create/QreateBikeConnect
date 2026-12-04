package com.qreate.bikeconnect

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val targetName = "DL_8FDFA7"
    private val permissionRequest = 42
    private lateinit var status: TextView
    private lateinit var output: TextView
    private lateinit var scanButton: Button
    private var gatt: BluetoothGatt? = null
    private var foundDevice: BluetoothDevice? = null

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            val name = try {
                device.name ?: result.scanRecord?.deviceName
            } catch (_: SecurityException) { null }

            if (name == targetName) {
                foundDevice = device
                stopScan()
                runOnUiThread {
                    status.text = "Found $targetName (${result.rssi} dBm)"
                    scanButton.text = "Connect"
                    scanButton.isEnabled = true
                    scanButton.setOnClickListener { foundDevice?.let { connect(it) } }
                }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            runOnUiThread {
                status.text = "Bluetooth scan failed (code $errorCode)."
                scanButton.isEnabled = true
                scanButton.text = "Scan again"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }
        root.addView(TextView(this).apply {
            text = "QREATE Bike Connect"
            textSize = 25f
        })
        status = TextView(this).apply {
            text = "Ready. Switch on the bike display and Bluetooth."
            textSize = 16f
            setPadding(0, 20, 0, 16)
        }
        scanButton = Button(this).apply {
            text = "Scan for DL_8FDFA7"
            setOnClickListener { checkPermissionsAndScan() }
        }
        output = TextView(this).apply {
            textSize = 14f
            setPadding(0, 20, 0, 0)
        }
        root.addView(status)
        root.addView(scanButton)
        root.addView(output)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    private fun checkPermissionsAndScan() {
        val missing = requiredPermissions().filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), permissionRequest)
        else startScan()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequest && grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            startScan()
        } else {
            status.text = "Bluetooth permissions are required to scan."
        }
    }

    @SuppressLint("MissingPermission")
    private fun startScan() {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            status.text = "Turn on Bluetooth on your phone."
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            status.text = "BLE scanner unavailable."
            return
        }
        foundDevice = null
        status.text = "Scanning for $targetName…"
        scanButton.isEnabled = false
        scanButton.text = "Scanning…"
        scanner.startScan(scanCallback)
        scanButton.postDelayed({
            stopScan()
            if (foundDevice == null) {
                status.text = "No matching device found. Keep the display awake and try again."
                scanButton.text = "Scan again"
                scanButton.isEnabled = true
            }
        }, 12000)
    }

    @SuppressLint("MissingPermission")
    private fun stopScan() {
        try {
            BluetoothAdapter.getDefaultAdapter()?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Exception) { }
    }

    @SuppressLint("MissingPermission")
    private fun connect(device: BluetoothDevice) {
        status.text = "Connecting to $targetName…"
        output.text = ""
        gatt?.close()
        gatt = device.connectGatt(this, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(
                g: BluetoothGatt, statusCode: Int, newState: Int
            ) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    runOnUiThread { status.text = "Connected. Discovering services…" }
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    runOnUiThread { status.text = "Disconnected (status $statusCode)." }
                    g.close()
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, statusCode: Int) {
                val report = if (statusCode == BluetoothGatt.GATT_SUCCESS) {
                    buildString {
                        appendLine("GATT services and characteristics")
                        appendLine("Read-only discovery; no bike commands are sent.")
                        g.services.forEach { service ->
                            appendLine()
                            appendLine("Service: ${service.uuid}")
                            service.characteristics.forEach { characteristic ->
                                val p = characteristic.properties
                                val flags = mutableListOf<String>()
                                if (p and 2 != 0) flags += "READ"
                                if (p and 8 != 0) flags += "WRITE"
                                if (p and 4 != 0) flags += "WRITE_NO_RESPONSE"
                                if (p and 16 != 0) flags += "NOTIFY"
                                if (p and 32 != 0) flags += "INDICATE"
                                appendLine("  ${characteristic.uuid} [${flags.joinToString()}]")
                            }
                        }
                    }
                } else {
                    "Service discovery failed (status $statusCode)."
                }
                runOnUiThread { output.text = report }
            }
        })
    }

    override fun onDestroy() {
        gatt?.close()
        gatt = null
        super.onDestroy()
    }
}
