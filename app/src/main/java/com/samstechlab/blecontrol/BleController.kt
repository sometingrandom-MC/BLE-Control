package com.samstechlab.blecontrol

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import java.util.*

class BleController(private val context: Context) {
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.adapter
    private var bluetoothGatt: BluetoothGatt? = null

    private val prefs = context.getSharedPreferences("ble_prefs", Context.MODE_PRIVATE)

    var isConnected by mutableStateOf(false)
    var isConnecting by mutableStateOf(false)
    var isScanning by mutableStateOf(false)
    var deviceName by mutableStateOf("Not Connected")

    val foundDevices = mutableStateListOf<BluetoothDevice>()

    private var _targetDeviceName = mutableStateOf(prefs.getString("target_device_name", null))
    var targetDeviceName: String?
        get() = _targetDeviceName.value
        set(value) {
            _targetDeviceName.value = value
            prefs.edit { putString("target_device_name", value) }
        }

    private val handler = Handler(Looper.getMainLooper())
    private var currentScanCallback: ScanCallback? = null
    private var isClosed = false

    private val stopScanRunnable = Runnable { stopScan() }

    private val connectTimeoutRunnable = Runnable {
        if (isConnecting && !isConnected) {
            Log.w("BleController", "Connection attempt timed out, closing GATT")
            closeGatt()
            isConnecting = false
            deviceName = "Disconnected"
            callback?.onConnectionStateChange(false)
        }
    }

    private val reconnectRunnable = object : Runnable {
        override fun run() {
            if (isClosed) return
            if (!isConnected && !isConnecting && !isScanning) {
                targetDeviceName?.let { startScan(it) }
            }
            handler.postDelayed(this, RECONNECT_INTERVAL_MS)
        }
    }

    init {
        handler.post(reconnectRunnable)
    }

    interface BleCallback {
        fun onValueUpdated(characteristicUuid: UUID, value: ByteArray)
        fun onConnectionStateChange(isConnected: Boolean)
        fun onServicesDiscovered(gatt: BluetoothGatt)
    }

    private var callback: BleCallback? = null

    fun setCallback(callback: BleCallback) {
        this.callback = callback
    }

    private sealed interface GattOperation {
        data class WriteDescriptor(val descriptor: BluetoothGattDescriptor) : GattOperation
        data class ReadCharacteristic(val characteristic: BluetoothGattCharacteristic) : GattOperation
        class WriteCharacteristic(
            val characteristic: BluetoothGattCharacteristic,
            val data: ByteArray,
            val writeType: Int = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        ) : GattOperation
    }

    private val gattOperationQueue: Queue<GattOperation> = LinkedList()
    private var isGattOperationInProgress = false

    private fun hasBluetoothPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    }

    fun triggerReconnectNow() {
        handler.post {
            if (!isClosed && !isConnected && !isConnecting && !isScanning) {
                targetDeviceName?.let { startScan(it) }
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            Log.d("BleController", "Connection State Change: status=$status, newState=$newState")
            handler.post {
                // Ignore callbacks from stale/replaced GATT instances
                if (gatt != bluetoothGatt) {
                    Log.w("BleController", "Ignoring callback from stale GATT instance")
                    try {
                        gatt.close()
                    } catch (_: Exception) {
                    }
                    return@post
                }

                handler.removeCallbacks(connectTimeoutRunnable)

                if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                    isConnecting = false
                    isConnected = true
                    deviceName = gatt.device.name ?: targetDeviceName ?: "Connected"
                    if (!gatt.requestMtu(100)) {
                        Log.w("BleController", "requestMtu(100) returned false, discovering services directly")
                        gatt.discoverServices()
                    }
                    callback?.onConnectionStateChange(true)
                } else {
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        Log.w("BleController", "GATT connection error: status=$status, newState=$newState")
                    }
                    isConnecting = false
                    isConnected = false
                    deviceName = "Disconnected"
                    closeGatt()
                    callback?.onConnectionStateChange(false)
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            Log.d("BleController", "MTU changed: mtu=$mtu status=$status")
            handler.post {
                if (gatt != bluetoothGatt) return@post
                gatt.discoverServices()
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            Log.d("BleController", "Services Discovered: status=$status")
            handler.post {
                if (gatt != bluetoothGatt) return@post
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    callback?.onServicesDiscovered(gatt)
                } else {
                    Log.e("BleController", "Service discovery failed: status=$status, disconnecting")
                    disconnect()
                }
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handler.post {
                if (gatt != bluetoothGatt) return@post
                callback?.onValueUpdated(characteristic.uuid, value)
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            Log.d("BleController", "Characteristic Read complete: uuid=${characteristic.uuid} status=$status size=${value.size}")
            handler.post {
                if (gatt != bluetoothGatt) return@post
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    callback?.onValueUpdated(characteristic.uuid, value)
                }
                isGattOperationInProgress = false
                processNextGattOperation()
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            Log.d("BleController", "Characteristic Write complete: uuid=${characteristic.uuid} status=$status")
            handler.post {
                if (gatt != bluetoothGatt) return@post
                isGattOperationInProgress = false
                processNextGattOperation()
            }
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            Log.d("BleController", "Descriptor Write complete: uuid=${descriptor.characteristic.uuid} status=$status")
            handler.post {
                if (gatt != bluetoothGatt) return@post
                isGattOperationInProgress = false
                processNextGattOperation()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun processNextGattOperation() {
        val gatt = bluetoothGatt ?: return
        if (isGattOperationInProgress || gattOperationQueue.isEmpty()) return

        val operation = gattOperationQueue.poll() ?: return
        isGattOperationInProgress = true
        val succeeded = when (operation) {
            is GattOperation.WriteDescriptor -> {
                val result = gatt.writeDescriptor(
                    operation.descriptor,
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                )
                if (result != BluetoothGatt.GATT_SUCCESS) {
                    Log.e("BleController", "Failed to initiate descriptor write: $result")
                    false
                } else {
                    true
                }
            }
            is GattOperation.ReadCharacteristic -> {
                val initiated = gatt.readCharacteristic(operation.characteristic)
                if (!initiated) {
                    Log.e("BleController", "Failed to initiate characteristic read: ${operation.characteristic.uuid}")
                }
                initiated
            }
            is GattOperation.WriteCharacteristic -> {
                val result = gatt.writeCharacteristic(
                    operation.characteristic,
                    operation.data,
                    operation.writeType
                )
                if (result != BluetoothGatt.GATT_SUCCESS) {
                    Log.e("BleController", "Failed to initiate characteristic write: $result")
                    false
                } else {
                    true
                }
            }
        }
        if (!succeeded) {
            isGattOperationInProgress = false
            processNextGattOperation()
        }
    }

    @SuppressLint("MissingPermission")
    fun enableNotifications(characteristic: BluetoothGattCharacteristic?) {
        val gatt = bluetoothGatt ?: return
        characteristic?.let {
            gatt.setCharacteristicNotification(it, true)
            val descriptor = it.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
            if (descriptor == null) {
                Log.w("BleController", "CCCD (0x2902) descriptor missing for ${it.uuid} — notifications won't be enabled")
            } else {
                gattOperationQueue.add(GattOperation.WriteDescriptor(descriptor))
                processNextGattOperation()
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun readCharacteristic(characteristic: BluetoothGattCharacteristic?) {
        if (bluetoothGatt == null || characteristic == null) return
        gattOperationQueue.add(GattOperation.ReadCharacteristic(characteristic))
        processNextGattOperation()
    }

    @SuppressLint("MissingPermission")
    fun startScan(targetName: String? = null) {
        if (isClosed || isScanning) return
        if (!hasBluetoothPermissions()) {
            Log.d("BleController", "Skipping scan: Bluetooth permissions not granted yet")
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            Log.d("BleController", "Skipping scan: Bluetooth adapter unavailable or disabled")
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: return

        isScanning = true
        foundDevices.clear()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        val filters = if (targetName != null) {
            listOf(ScanFilter.Builder().setDeviceName(targetName).build())
        } else {
            null
        }

        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                // Prefer scanRecord name to avoid synchronous Binder IPC (device.name) on the main thread
                val name = result.scanRecord?.deviceName ?: device.name ?: return
                handler.post {
                    if (currentScanCallback != this) return@post
                    if (!foundDevices.any { it.address == device.address }) {
                        foundDevices.add(device)
                    }

                    if (targetName != null && name == targetName) {
                        stopScan()
                        connect(device.address)
                    }
                }
            }

            override fun onScanFailed(errorCode: Int) {
                Log.e("BleController", "BLE scan failed with errorCode=$errorCode")
                handler.post {
                    if (currentScanCallback == this) {
                        isScanning = false
                        currentScanCallback = null
                        handler.removeCallbacks(stopScanRunnable)
                    }
                }
            }
        }

        currentScanCallback = scanCallback
        try {
            scanner.startScan(filters, settings, scanCallback)
            handler.removeCallbacks(stopScanRunnable)
            handler.postDelayed(stopScanRunnable, SCAN_DURATION_MS)
        } catch (e: Exception) {
            Log.e("BleController", "Failed to start BLE scan", e)
            isScanning = false
            currentScanCallback = null
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        handler.removeCallbacks(stopScanRunnable)
        if (!isScanning) return
        isScanning = false
        val scanCallback = currentScanCallback
        currentScanCallback = null
        if (scanCallback != null && hasBluetoothPermissions() && bluetoothAdapter?.isEnabled == true) {
            try {
                bluetoothAdapter.bluetoothLeScanner?.stopScan(scanCallback)
            } catch (e: Exception) {
                Log.w("BleController", "Error stopping BLE scan", e)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(deviceAddress: String) {
        if (isClosed || !hasBluetoothPermissions()) return
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) return

        stopScan()
        closeGatt()

        val device = adapter.getRemoteDevice(deviceAddress)
        isConnecting = true
        deviceName = "Connecting..."
        Log.d("BleController", "Connecting to $deviceAddress (TRANSPORT_LE, autoConnect=false)")
        bluetoothGatt = device.connectGatt(
            context,
            false,
            gattCallback,
            BluetoothDevice.TRANSPORT_LE
        )
        handler.removeCallbacks(connectTimeoutRunnable)
        handler.postDelayed(connectTimeoutRunnable, CONNECT_TIMEOUT_MS)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        handler.removeCallbacks(connectTimeoutRunnable)
        val gatt = bluetoothGatt
        if (gatt != null) {
            if (isConnected) {
                gatt.disconnect()
            } else {
                // Still connecting: close immediately since onConnectionStateChange may not fire
                isConnecting = false
                deviceName = "Disconnected"
                closeGatt()
                callback?.onConnectionStateChange(false)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeGatt() {
        handler.removeCallbacks(connectTimeoutRunnable)
        gattOperationQueue.clear()
        isGattOperationInProgress = false
        val gatt = bluetoothGatt
        bluetoothGatt = null
        try {
            gatt?.close()
        } catch (e: Exception) {
            Log.w("BleController", "Error closing GATT", e)
        }
    }

    @SuppressLint("MissingPermission")
    fun writeCharacteristic(serviceUuid: UUID, characteristicUuid: UUID, data: ByteArray) {
        val service = bluetoothGatt?.getService(serviceUuid)
        val characteristic = service?.getCharacteristic(characteristicUuid)
        characteristic?.let {
            gattOperationQueue.add(GattOperation.WriteCharacteristic(it, data))
            processNextGattOperation()
        }
    }

    @SuppressLint("MissingPermission")
    fun writeCharacteristicNoResponse(serviceUuid: UUID, characteristicUuid: UUID, data: ByteArray) {
        val service = bluetoothGatt?.getService(serviceUuid)
        val characteristic = service?.getCharacteristic(characteristicUuid)
        characteristic?.let {
            // Drop any stale pending writes for this characteristic so repeats never pile up
            // and a STOP packet is never followed by an older queued move packet.
            val iterator = gattOperationQueue.iterator()
            while (iterator.hasNext()) {
                val op = iterator.next()
                if (op is GattOperation.WriteCharacteristic && op.characteristic.uuid == characteristicUuid) {
                    iterator.remove()
                }
            }
            gattOperationQueue.add(
                GattOperation.WriteCharacteristic(
                    it,
                    data,
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                )
            )
            processNextGattOperation()
        }
    }

    fun close() {
        isClosed = true
        handler.removeCallbacksAndMessages(null)
        stopScan()
        isConnecting = false
        isConnected = false
        closeGatt()
    }

    companion object {
        private const val RECONNECT_INTERVAL_MS = 10_000L
        private const val SCAN_DURATION_MS = 10_000L
        private const val CONNECT_TIMEOUT_MS = 15_000L
    }
}
