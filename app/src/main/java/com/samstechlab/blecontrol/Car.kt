package com.samstechlab.blecontrol

import android.bluetooth.BluetoothGatt
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CanFrame(
    val id: String,
    val dataHex: String,
    val bytes: List<String>,
    val changedIndices: Set<Int>,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class KeyPosition(val code: Int, val label: String) {
    OFF(0, "Off"),
    ACCESSORY(1, "Accessory"),
    IGNITION(2, "Ignition"),
    CRANKING(3, "Cranking");

    companion object {
        fun fromCode(code: Int): KeyPosition = entries.find { it.code == code } ?: OFF
    }
}

enum class SeatHeatLevel(val code: Int, val label: String) {
    OFF(0, "Off"),
    LOW(1, "Low"),
    HIGH(2, "High");

    companion object {
        fun fromCode(code: Int): SeatHeatLevel = entries.find { it.code == code } ?: OFF
    }
}

enum class SeatId(val code: Byte, val label: String) {
    DRIVER(0, "Driver Seat"),
    PASSENGER(1, "Passenger Seat")
}

enum class SeatMoveDirection(val code: Byte, val label: String) {
    STOP(0, "Stop"),
    FORWARD(1, "Forward"),
    BACKWARD(2, "Backward")
}

enum class WindowId(val code: Byte, val label: String) {
    DRIVER(0, "Driver"),
    PASSENGER(1, "Passenger"),
    REAR_A(2, "Rear A"),
    REAR_B(3, "Rear B"),
    ALL(4, "All Windows")
}

enum class WindowMoveDirection(val code: Byte, val label: String) {
    STOP(0, "Stop"),
    DOWN(1, "Down"),
    UP(2, "Up"),
    RESTORE(3, "Restore")
}

class Car : BleController.BleCallback {

    private val SERVICE_UUID = UUID.fromString("4fafc201-1fb5-459e-8fcc-c5c9c331914b")
    private val AUTO_MODE_UUID = UUID.fromString("beb5483e-36e1-4688-b7f5-ea07361b26a8")
    private val VOLTAGE_UUID = UUID.fromString("0859e192-00ba-4690-bb66-94d2d132a255")
    private val INVERTER_STATE_UUID = UUID.fromString("83a4e976-f0ac-49b7-8212-27724af75ab6")
    private val CAN_BATTERY_VOLTAGE_UUID = UUID.fromString("cbb15209-e8b9-4f2a-ac7d-e389eb76e38c")
    private val CAN_RPM_UUID = UUID.fromString("3c40635e-bb06-47cd-bb93-7f479305b1c9")
    private val CAN_KEY_POSITION_UUID = UUID.fromString("41437605-16c0-4ea7-91cb-9f11e7ba0d8a")
    private val CAN_KEY_INSERTED_UUID = UUID.fromString("8ef23772-b33e-4afb-949d-d77344cd6598")
    private val CAN_ENGINE_RUNNING_UUID = UUID.fromString("cd9913cd-2543-489a-9229-bc42b973ed29")
    private val CAN_DRIVER_DOOR_OPEN_UUID = UUID.fromString("6b70ff97-7f75-436b-bd20-729969695098")
    private val CAN_DOORS_UUID = UUID.fromString("8c4b3170-6e1a-4097-ad9e-e1f844c51d4f")
    private val CAN_SEAT_HEAT_UUID = UUID.fromString("be9be02e-44c7-49a7-a236-4d356049b927")
    private val CAN_LOCK_STATUS_UUID = UUID.fromString("26910710-9be3-4407-bcfc-4aa0f959b387")
    private val CAN_LOCK_CONTROL_UUID = UUID.fromString("460a23e8-f522-4dc6-a2f8-73d575f7ce0e")
    private val CAN_SEND_UUID = UUID.fromString("6d8085d1-e6eb-46ea-b089-692921cc526c")
    private val CAN_SEAT_MOVE_UUID = UUID.fromString("713eb030-29d1-4252-a6fe-a7a1d8fe55f9")
    private val CAN_SNIFF_FILTER_UUID = UUID.fromString("388a04a5-edf3-4c7e-b44e-f242503e66d3")
    private val CAN_SNIFF_FRAMES_UUID = UUID.fromString("a8cbff13-e4d6-4a82-9842-91c1e78b784d")
    private val CAN_LIGHTS_UUID = UUID.fromString("091fae6f-0690-4ad3-9aae-911102b05652")
    private val CAN_INTERIOR_LIGHTS_UUID = UUID.fromString("1f6bd9e8-5509-4b5b-86f0-34934fe1bb04")
    private val CAN_AIRMATIC_UUID = UUID.fromString("75d79aa5-caa2-445f-842a-a2c3e4f45b85")
    private val CAN_COOLANT_TEMP_UUID = UUID.fromString("92fdb4dc-d4f5-44f4-8232-35739390345a")
    private val CAN_DASH_UUID = UUID.fromString("c188bfa9-4d8a-431d-aae0-73c18a5a10cf")
    private val CAN_SPEED_UUID = UUID.fromString("4a003285-4515-4da8-8b9d-33e366381c3c")
    private val CAN_GEAR_UUID = UUID.fromString("67931a5a-0b2f-4338-ae06-22f5f5893336")
    private val CAN_WINDOW_POSITIONS_UUID = UUID.fromString("b6c9cced-27f6-42d4-9431-9412449fc8de")
    private val CAN_WINDOW_MOVE_UUID = UUID.fromString("729cbc1b-0c13-4dbc-8bf8-7a87f893234a")

    val inverter = Inverter()
    val battery = Battery()
    val engine = Engine()
    val speed = Speed()
    val gear = Gear()
    val key = Key()
    val doors = Doors()
    val locks = Locks()
    val windows = Windows()
    val sunshade = Sunshade()
    val rearHeadrests = RearHeadrests()
    val airmatic = Airmatic()
    val turnSignals = TurnSignals()
    val lights = Lights()
    val interiorLights = InteriorLights()
    val coolant = Coolant()
    val dash = Dash()
    val seatHeat = SeatHeat()
    val seatMove = SeatMove()
    val sniffer = CanSniffer()

    private val commandCooldownMs = 1000L
    private val commandHandler = Handler(Looper.getMainLooper())
    private var _isCommandCoolingDown by mutableStateOf(false)
    private var _lastCommandStatus by mutableStateOf<String?>(null)
    private var activeCommandStatusCallback: ((String) -> Unit)? = null
    private val clearCommandCooldownRunnable = Runnable {
        _isCommandCoolingDown = false
    }

    fun isCommandCoolingDown(): Boolean = _isCommandCoolingDown
    fun getLastCommandStatus(): String? = _lastCommandStatus

    internal fun sendVehicleCommand(
        code: Byte,
        pendingLabel: String,
        onStatus: (String) -> Unit
    ) {
        if (_isCommandCoolingDown) return
        val controller = bleController
        if (controller == null || !controller.isConnected) {
            val error = "ERR Not connected"
            _lastCommandStatus = error
            onStatus(error)
            return
        }
        _isCommandCoolingDown = true
        _lastCommandStatus = pendingLabel
        activeCommandStatusCallback = onStatus
        onStatus(pendingLabel)
        commandHandler.removeCallbacks(clearCommandCooldownRunnable)
        commandHandler.postDelayed(clearCommandCooldownRunnable, commandCooldownMs)
        controller.writeCharacteristic(
            SERVICE_UUID,
            CAN_LOCK_CONTROL_UUID,
            byteArrayOf(code)
        )
    }

    private fun handleVehicleCommandStatus(status: String) {
        val trimmed = status.trim()
        if (trimmed.isEmpty()) return
        val callback = activeCommandStatusCallback ?: return
        _lastCommandStatus = trimmed
        callback(trimmed)
        if (trimmed.startsWith("DONE", ignoreCase = true) ||
            trimmed.startsWith("ERR", ignoreCase = true)
        ) {
            activeCommandStatusCallback = null
        }
    }

    private fun resetVehicleCommands() {
        commandHandler.removeCallbacks(clearCommandCooldownRunnable)
        _isCommandCoolingDown = false
        activeCommandStatusCallback = null
    }
    var bleController: BleController? = null
        set(value) {
            field = value
            value?.setCallback(this)
        }

    inner class Battery {
        private var _batteryVoltage by mutableFloatStateOf(0f)
        private var _canBatteryVoltage by mutableFloatStateOf(0f)

        fun getVoltage(): Float = _batteryVoltage

        fun getCanVoltage(): Float = _canBatteryVoltage

        internal fun updateVoltageFromBle(voltage: Float) {
            _batteryVoltage = voltage
        }

        internal fun updateCanVoltageFromBle(voltage: Float) {
            _canBatteryVoltage = voltage
        }
    }

    inner class Engine {
        private var _rpm by mutableIntStateOf(0)
        private var _isRunning by mutableStateOf(false)

        fun getRpm(): Int = _rpm

        fun isRunning(): Boolean = _isRunning

        internal fun updateRpmFromBle(rpm: Int) {
            _rpm = rpm
        }

        internal fun updateRunningFromBle(running: Boolean) {
            _isRunning = running
        }
    }

    inner class Speed {
        private var _kmh by mutableFloatStateOf(0f)
        private var _useMph by mutableStateOf(true)

        fun getKmh(): Float = _kmh

        fun getMph(): Float = _kmh * 0.621371f

        fun isUsingMph(): Boolean = _useMph

        fun toggleUnit() {
            _useMph = !_useMph
        }

        fun isMoving(): Boolean = _kmh > 0.5f

        fun getDisplayText(): String = if (_useMph) {
            "%.0f mph".format(getMph())
        } else {
            "%.0f km/h".format(_kmh)
        }

        internal fun updateFromBle(kmh: Float) {
            if (kmh.isFinite()) {
                _kmh = kmh
            }
        }
    }

    inner class Gear {
        private var _code by mutableStateOf('?')

        fun getCode(): Char = _code

        fun isKnown(): Boolean = _code != '?'

        fun isInDriveOrReverse(): Boolean = _code == 'D' || _code == 'R'

        fun getLabel(): String = when (_code) {
            'P' -> "Park"
            'R' -> "Reverse"
            'N' -> "Neutral"
            'D' -> "Drive"
            else -> "Unknown"
        }

        internal fun updateFromBle(rawByte: Byte) {
            val ch = (rawByte.toInt() and 0xFF).toChar().uppercaseChar()
            _code = if (ch == 'P' || ch == 'R' || ch == 'N' || ch == 'D') ch else '?'
        }
    }

    inner class Key {
        private var _position by mutableStateOf(KeyPosition.OFF)
        private var _inserted by mutableStateOf(false)

        fun getPosition(): KeyPosition = _position

        fun isInserted(): Boolean = _inserted

        internal fun updatePositionFromBle(position: KeyPosition) {
            _position = position
        }

        internal fun updateInsertedFromBle(inserted: Boolean) {
            _inserted = inserted
        }
    }

    inner class Doors {
        private var _doorMask by mutableIntStateOf(0)

        fun isDriverFrontOpen(): Boolean = (_doorMask and 0x01) != 0
        fun isPassengerFrontOpen(): Boolean = (_doorMask and 0x02) != 0
        fun isDriverRearOpen(): Boolean = (_doorMask and 0x04) != 0
        fun isPassengerRearOpen(): Boolean = (_doorMask and 0x08) != 0
        fun isTrunkOpen(): Boolean = (_doorMask and 0x10) != 0
        fun isHoodOpen(): Boolean = (_doorMask and 0x20) != 0

        internal fun updateDriverDoorOpenFromBle(open: Boolean) {
            _doorMask = if (open) _doorMask or 0x01 else _doorMask and 0x01.inv()
        }

        internal fun updateMaskFromBle(mask: Int) {
            _doorMask = mask
        }

        fun getOpenDoors(): List<String> = buildList {
            if (isDriverFrontOpen()) add("Driver")
            if (isPassengerFrontOpen()) add("Passenger")
            if (isDriverRearOpen()) add("Driver rear")
            if (isPassengerRearOpen()) add("Pass. rear")
            if (isTrunkOpen()) add("Trunk")
            if (isHoodOpen()) add("Hood")
        }

        fun anyDoorOpen(): Boolean = _doorMask != 0

        fun getStatusText(): String {
            val openDoors = getOpenDoors()
            return when {
                openDoors.isEmpty() -> "Closed"
                openDoors.size <= 2 -> "${openDoors.joinToString(", ")} open"
                else -> "${openDoors.size} open"
            }
        }
    }

    inner class Locks {
        private var _lockMask by mutableIntStateOf(0xFF)
        private var _lastCommandStatus by mutableStateOf<String?>(null)
        private var _isBusy by mutableStateOf(false)

        fun hasData(): Boolean = _lockMask != 0xFF
        fun isDriverFrontUnlocked(): Boolean = hasData() && (_lockMask and 0x01) != 0
        fun isPassengerFrontUnlocked(): Boolean = hasData() && (_lockMask and 0x02) != 0
        fun isDriverRearUnlocked(): Boolean = hasData() && (_lockMask and 0x04) != 0
        fun isPassengerRearUnlocked(): Boolean = hasData() && (_lockMask and 0x08) != 0
        fun isTrunkUnlocked(): Boolean = hasData() && (_lockMask and 0x10) != 0
        fun anyUnlocked(): Boolean = hasData() && (_lockMask and 0x1F) != 0
        fun isBusy(): Boolean = _isBusy
        fun getLastCommandStatus(): String? = _lastCommandStatus

        internal fun updateMaskFromBle(raw: Int) {
            if (raw == 0x80) return // Locks moving; keep previous state until it clears
            _lockMask = if (raw == 0xFF) 0xFF else (raw and 0x1F)
        }

        internal fun updateCommandStatusFromBle(status: String) {
            val trimmed = status.trim()
            if (trimmed.isEmpty()) return
            val isExplicitLockProgress = trimmed.startsWith("LOCKING", ignoreCase = true) ||
                trimmed.startsWith("UNLOCKING", ignoreCase = true)
            val isSharedProgress = trimmed.startsWith("QUEUED", ignoreCase = true) ||
                trimmed.startsWith("WAKING", ignoreCase = true)
            if (isExplicitLockProgress || _isBusy) {
                _lastCommandStatus = trimmed
                _isBusy = isExplicitLockProgress || isSharedProgress
            }
        }

        internal fun onDisconnected() {
            _isBusy = false
        }

        /** Lock the car and arm the alarm (key lock; wakes bus if off). */
        fun lock() = sendLockCommand(12, "Locking & arming...")

        /** Smart unlock: disarms alarm & flashes if armed, quiet interior unlock otherwise. */
        fun unlock() = sendLockCommand(13, "Unlocking...")

        /** Quiet interior lock without arming the alarm. */
        fun lockInterior() = sendLockCommand(1, "Locking (interior)...")

        fun toggle() {
            if (anyUnlocked()) lock() else unlock()
        }

        private fun sendLockCommand(command: Byte, pendingLabel: String) {
            if (_isBusy) return
            val controller = bleController
            if (controller == null || !controller.isConnected) {
                _lastCommandStatus = "ERR Not connected"
                return
            }
            _isBusy = true
            _lastCommandStatus = pendingLabel
            controller.writeCharacteristic(
                SERVICE_UUID,
                CAN_LOCK_CONTROL_UUID,
                byteArrayOf(command)
            )
        }

        fun getUnlockedDoors(): List<String> = buildList {
            if (isDriverFrontUnlocked()) add("Driver")
            if (isPassengerFrontUnlocked()) add("Passenger")
            if (isDriverRearUnlocked()) add("Driver rear")
            if (isPassengerRearUnlocked()) add("Pass. rear")
            if (isTrunkUnlocked()) add("Trunk")
        }

        fun getStatusText(): String {
            if (!hasData()) return "No data"
            val unlocked = getUnlockedDoors()
            return when {
                unlocked.isEmpty() -> "Locked"
                _lockMask == 0x1F -> "Unlocked"
                unlocked.size <= 2 -> "${unlocked.joinToString(", ")} unlocked"
                else -> "${unlocked.size} unlocked"
            }
        }
    }

    inner class Sunshade {
        private var _lastStatus by mutableStateOf<String?>(null)

        fun getLastStatus(): String? = _lastStatus
        fun isCoolingDown(): Boolean = isCommandCoolingDown()

        fun up() = sendVehicleCommand(3, "Sunshade up...") { _lastStatus = it }
        fun down() = sendVehicleCommand(4, "Sunshade down...") { _lastStatus = it }
    }

    inner class RearHeadrests {
        private var _lastStatus by mutableStateOf<String?>(null)

        fun getLastStatus(): String? = _lastStatus
        fun isCoolingDown(): Boolean = isCommandCoolingDown()

        fun fold() = sendVehicleCommand(5, "Folding rear headrests...") { _lastStatus = it }
    }

    inner class Airmatic {
        private var _damping by mutableIntStateOf(0xFF)
        private var _level by mutableIntStateOf(0xFF)
        private var _lastStatus by mutableStateOf<String?>(null)

        fun getDamping(): Int = _damping
        fun getLevel(): Int = _level
        fun getLastStatus(): String? = _lastStatus
        fun isCoolingDown(): Boolean = isCommandCoolingDown()

        fun raise() = sendVehicleCommand(6, "Raising Airmatic...") { _lastStatus = it }
        fun lower() = sendVehicleCommand(7, "Lowering Airmatic...") { _lastStatus = it }
        fun dampingFirmer() = sendVehicleCommand(8, "Setting damping firmer...") { _lastStatus = it }
        fun dampingSofter() = sendVehicleCommand(9, "Setting damping softer...") { _lastStatus = it }

        internal fun updateFromBle(damping: Int, level: Int) {
            _damping = damping and 0xFF
            _level = level and 0xFF
        }

        fun getDampingText(): String = when (_damping) {
            0 -> "Comfort"
            1 -> "Sport 1"
            2 -> "Sport 2"
            else -> "Unknown"
        }

        fun getStatusText(): String {
            if (_damping == 0xFF && _level == 0xFF) return "No data"
            val levelText = if (_level == 0xFF) "Unknown" else _level.toString()
            return "${getDampingText()} · Level $levelText"
        }
    }

    inner class TurnSignals {
        private var _lastStatus by mutableStateOf<String?>(null)

        fun getLastStatus(): String? = _lastStatus
        fun isCoolingDown(): Boolean = isCommandCoolingDown()

        fun flashOnce() = sendVehicleCommand(10, "Flashing turn signals (1x)...") { _lastStatus = it }
        fun flashThreeTimes() = sendVehicleCommand(11, "Flashing turn signals (3x)...") { _lastStatus = it }
    }

    inner class Lights {
        private var _mask by mutableIntStateOf(0xFF)

        fun hasData(): Boolean = _mask != 0xFF
        fun isSideLampsOn(): Boolean = hasData() && (_mask and 0x04) != 0
        fun isLowBeamOn(): Boolean = hasData() && (_mask and 0x08) != 0
        fun isFrontFogOn(): Boolean = hasData() && (_mask and 0x10) != 0
        fun isRearFogOn(): Boolean = hasData() && (_mask and 0x20) != 0

        internal fun updateFromBle(raw: Int) {
            _mask = raw and 0xFF
        }

        fun getStatusText(): String {
            if (!hasData()) return "No data"
            val active = buildList {
                if (isSideLampsOn()) add("Side lamps")
                if (isLowBeamOn()) add("Low beam")
                if (isFrontFogOn()) add("Front fog")
                if (isRearFogOn()) add("Rear fog")
            }
            return if (active.isEmpty()) "Off" else active.joinToString(", ")
        }
    }

    inner class InteriorLights {
        private var _mask by mutableIntStateOf(0xFF)

        fun hasData(): Boolean = _mask != 0xFF
        fun isFrontOn(): Boolean = hasData() && (_mask and 0x10) != 0
        fun isRearOn(): Boolean = hasData() && (_mask and 0x20) != 0
        fun isReadingLampOn(): Boolean = hasData() && (_mask and 0x40) != 0
        fun isAutoModeOff(): Boolean = hasData() && (_mask and 0x01) != 0

        internal fun updateFromBle(raw: Int) {
            _mask = raw and 0xFF
        }

        fun getStatusText(): String {
            if (!hasData()) return "No data"
            val active = buildList {
                if (isFrontOn()) add("Front")
                if (isRearOn()) add("Rear")
                if (isReadingLampOn()) add("Reading lamp")
            }
            val base = if (active.isEmpty()) "Off" else active.joinToString(", ")
            return if (isAutoModeOff()) "$base (Auto off)" else base
        }
    }

    inner class Coolant {
        private var _tempC by mutableIntStateOf(-128)

        fun hasData(): Boolean = _tempC != -128
        fun getTempC(): Int = _tempC

        internal fun updateFromBle(tempC: Int) {
            _tempC = tempC
        }

        fun getStatusText(): String {
            if (!hasData()) return "No data"
            return "${_tempC}°C"
        }
    }

    inner class Dash {
        private val maxLogEntries = 50
        private var _isBusy by mutableStateOf(false)
        private var _lastStatus by mutableStateOf<String?>(null)
        val log = mutableStateListOf<String>()

        fun isBusy(): Boolean = _isBusy
        fun getLastStatus(): String? = _lastStatus

        fun send(address: String, format: String, text: String) {
            val payload = "${address.trim()}/${format.trim()}/$text"
            sendRaw(payload)
        }

        fun sendRaw(payload: String) {
            if (_isBusy) return
            val controller = bleController
            if (controller == null || !controller.isConnected) {
                val err = "ERR Not connected"
                _lastStatus = err
                appendLog(err)
                return
            }
            _isBusy = true
            _lastStatus = "Sending..."
            appendLog("> $payload")
            controller.writeCharacteristic(
                SERVICE_UUID,
                CAN_DASH_UUID,
                payload.toByteArray(Charsets.UTF_8)
            )
        }

        fun clearLog() {
            log.clear()
            _lastStatus = null
        }

        internal fun updateStatusFromBle(status: String) {
            val trimmed = status.trim()
            if (trimmed.isEmpty()) return
            _lastStatus = trimmed
            appendLog(trimmed)
            if (trimmed.startsWith("DONE", ignoreCase = true) ||
                trimmed.startsWith("ERR", ignoreCase = true)
            ) {
                _isBusy = false
            }
        }

        internal fun onDisconnected() {
            _isBusy = false
        }

        private fun appendLog(entry: String) {
            val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            if (log.size >= maxLogEntries) {
                log.removeAt(0)
            }
            log.add("[$ts] $entry")
        }
    }

    inner class SeatHeat {
        private var _driver by mutableStateOf(SeatHeatLevel.OFF)
        private var _passenger by mutableStateOf(SeatHeatLevel.OFF)
        private var _lastSendStatus by mutableStateOf<String?>(null)
        private var _isSending by mutableStateOf(false)

        fun getDriver(): SeatHeatLevel = _driver

        fun getPassenger(): SeatHeatLevel = _passenger

        fun getLastSendStatus(): String? = _lastSendStatus

        fun isSending(): Boolean = _isSending

        internal fun updateFromBle(driver: SeatHeatLevel, passenger: SeatHeatLevel) {
            _driver = driver
            _passenger = passenger
        }

        internal fun updateSendStatusFromBle(status: String) {
            val trimmed = status.trim()
            if (trimmed.isEmpty()) return
            _lastSendStatus = trimmed
            _isSending = trimmed.startsWith("QUEUED", ignoreCase = true)
        }

        internal fun onDisconnected() {
            _isSending = false
        }

        fun pressDriverHigh() = sendCommand("210#800020,000020,800020,000000")
        fun pressDriverLow() = sendCommand("210#800010,000010,800010,000000")
        fun pressPassengerHigh() = sendCommand("211#800020,000020,800020,000000")
        fun pressPassengerLow() = sendCommand("211#800010,000010,800010,000000")

        fun cycleDriver() {
            when (_driver) {
                SeatHeatLevel.OFF -> pressDriverHigh()
                SeatHeatLevel.HIGH -> pressDriverLow()
                SeatHeatLevel.LOW -> pressDriverLow()
            }
        }

        fun cyclePassenger() {
            when (_passenger) {
                SeatHeatLevel.OFF -> pressPassengerHigh()
                SeatHeatLevel.HIGH -> pressPassengerLow()
                SeatHeatLevel.LOW -> pressPassengerLow()
            }
        }

        private fun sendCommand(command: String) {
            if (_isSending) return
            val controller = bleController
            if (controller == null || !controller.isConnected) {
                _lastSendStatus = "Not connected"
                return
            }
            _isSending = true
            _lastSendStatus = "Sending..."
            controller.writeCharacteristic(
                SERVICE_UUID,
                CAN_SEND_UUID,
                command.toByteArray(Charsets.UTF_8)
            )
        }
    }

    inner class SeatMove {
        private val repeatIntervalMs = 100L
        private val handler = Handler(Looper.getMainLooper())

        private var _activeSeat by mutableStateOf<SeatId?>(null)
        private var _activeDirection by mutableStateOf(SeatMoveDirection.STOP)
        private var _lastStatus by mutableStateOf<String?>(null)

        fun getActiveSeat(): SeatId? = _activeSeat

        fun getActiveDirection(): SeatMoveDirection = _activeDirection

        fun getLastStatus(): String? = _lastStatus

        fun isMoving(seat: SeatId, direction: SeatMoveDirection): Boolean =
            _activeSeat == seat && _activeDirection == direction

        private val repeatRunnable = object : Runnable {
            override fun run() {
                val seat = _activeSeat ?: return
                val direction = _activeDirection
                if (direction == SeatMoveDirection.STOP) return

                val controller = bleController
                if (controller == null || !controller.isConnected) {
                    onDisconnected()
                    return
                }

                controller.writeCharacteristicNoResponse(
                    SERVICE_UUID,
                    CAN_SEAT_MOVE_UUID,
                    byteArrayOf(seat.code, direction.code)
                )
                handler.postDelayed(this, repeatIntervalMs)
            }
        }

        fun startMove(seat: SeatId, direction: SeatMoveDirection) {
            if (direction == SeatMoveDirection.STOP) {
                stopMove(seat)
                return
            }

            val controller = bleController
            if (controller == null || !controller.isConnected) {
                _lastStatus = "Not connected"
                return
            }

            handler.removeCallbacks(repeatRunnable)

            val previousSeat = _activeSeat
            if (previousSeat != null && previousSeat != seat) {
                controller.writeCharacteristicNoResponse(
                    SERVICE_UUID,
                    CAN_SEAT_MOVE_UUID,
                    byteArrayOf(previousSeat.code, SeatMoveDirection.STOP.code)
                )
            }

            _activeSeat = seat
            _activeDirection = direction

            controller.writeCharacteristicNoResponse(
                SERVICE_UUID,
                CAN_SEAT_MOVE_UUID,
                byteArrayOf(seat.code, direction.code)
            )
            handler.postDelayed(repeatRunnable, repeatIntervalMs)
        }

        fun stopMove(seat: SeatId? = null) {
            val targetSeat = when {
                seat == null -> _activeSeat
                _activeSeat == seat -> seat
                else -> null
            } ?: return

            handler.removeCallbacks(repeatRunnable)
            _activeSeat = null
            _activeDirection = SeatMoveDirection.STOP

            val controller = bleController
            if (controller != null && controller.isConnected) {
                controller.writeCharacteristicNoResponse(
                    SERVICE_UUID,
                    CAN_SEAT_MOVE_UUID,
                    byteArrayOf(targetSeat.code, SeatMoveDirection.STOP.code)
                )
            }
        }

        internal fun updateStatusFromBle(status: String) {
            val trimmed = status.trim()
            if (trimmed.isEmpty()) return
            _lastStatus = trimmed
        }

        internal fun onDisconnected() {
            handler.removeCallbacks(repeatRunnable)
            _activeSeat = null
            _activeDirection = SeatMoveDirection.STOP
        }
    }

    inner class Windows {
        private val repeatIntervalMs = 100L
        private val handler = Handler(Looper.getMainLooper())

        // 0..100 = % open (0 = closed, 100 = fully down), 0xFF = no data yet
        private var _driverPos by mutableIntStateOf(0xFF)
        private var _passengerPos by mutableIntStateOf(0xFF)
        private var _rearAPos by mutableIntStateOf(0xFF)
        private var _rearBPos by mutableIntStateOf(0xFF)

        private var _activeWindow by mutableStateOf<WindowId?>(null)
        private var _activeDirection by mutableStateOf(WindowMoveDirection.STOP)
        private var _lastStatus by mutableStateOf<String?>(null)
        private var _awaitingStatus by mutableStateOf(false)

        fun getPosition(window: WindowId): Int? = when (window) {
            WindowId.DRIVER -> _driverPos.takeIf { it in 0..100 }
            WindowId.PASSENGER -> _passengerPos.takeIf { it in 0..100 }
            WindowId.REAR_A -> _rearAPos.takeIf { it in 0..100 }
            WindowId.REAR_B -> _rearBPos.takeIf { it in 0..100 }
            WindowId.ALL -> {
                val known = listOf(_driverPos, _passengerPos, _rearAPos, _rearBPos)
                    .filter { it in 0..100 }
                if (known.isEmpty()) null else known.average().toInt()
            }
        }

        fun getPositionText(window: WindowId): String {
            val pos = getPosition(window) ?: return "No data"
            return when (pos) {
                0 -> "Closed"
                100 -> "Fully open"
                else -> "$pos% open"
            }
        }

        fun getActiveWindow(): WindowId? = _activeWindow

        fun getActiveDirection(): WindowMoveDirection = _activeDirection

        fun getLastStatus(): String? = _lastStatus

        fun isMoving(window: WindowId, direction: WindowMoveDirection): Boolean =
            (_activeWindow == window || (_activeWindow == WindowId.ALL && window != WindowId.ALL)) &&
                _activeDirection == direction

        fun isDirectlyHeld(window: WindowId, direction: WindowMoveDirection): Boolean =
            _activeWindow == window && _activeDirection == direction

        internal fun updatePositionsFromBle(driver: Int, passenger: Int, rearA: Int, rearB: Int) {
            // Keep the last known value when a byte is 0xFF (no data yet / bus asleep)
            if (driver in 0..100) _driverPos = driver
            if (passenger in 0..100) _passengerPos = passenger
            if (rearA in 0..100) _rearAPos = rearA
            if (rearB in 0..100) _rearBPos = rearB
        }

        private val repeatRunnable = object : Runnable {
            override fun run() {
                val window = _activeWindow ?: return
                val direction = _activeDirection
                if (direction == WindowMoveDirection.STOP) return

                val controller = bleController
                if (controller == null || !controller.isConnected) {
                    onDisconnected()
                    return
                }

                controller.writeCharacteristicNoResponse(
                    SERVICE_UUID,
                    CAN_WINDOW_MOVE_UUID,
                    byteArrayOf(window.code, direction.code)
                )
                handler.postDelayed(this, repeatIntervalMs)
            }
        }

        fun startMove(window: WindowId, direction: WindowMoveDirection) {
            if (direction == WindowMoveDirection.STOP) {
                stopMove(window)
                return
            }

            val controller = bleController
            if (controller == null || !controller.isConnected) {
                _lastStatus = "ERR Not connected"
                return
            }

            handler.removeCallbacks(repeatRunnable)

            val previousWindow = _activeWindow
            if (previousWindow != null && previousWindow != window) {
                controller.writeCharacteristicNoResponse(
                    SERVICE_UUID,
                    CAN_WINDOW_MOVE_UUID,
                    byteArrayOf(previousWindow.code, WindowMoveDirection.STOP.code)
                )
            }

            _activeWindow = window
            _activeDirection = direction
            _awaitingStatus = true

            controller.writeCharacteristicNoResponse(
                SERVICE_UUID,
                CAN_WINDOW_MOVE_UUID,
                byteArrayOf(window.code, direction.code)
            )
            handler.postDelayed(repeatRunnable, repeatIntervalMs)
        }

        fun stopMove(window: WindowId? = null) {
            val targetWindow = when {
                window == null -> _activeWindow
                _activeWindow == window -> window
                else -> null
            } ?: return

            handler.removeCallbacks(repeatRunnable)
            _activeWindow = null
            _activeDirection = WindowMoveDirection.STOP

            val controller = bleController
            if (controller != null && controller.isConnected) {
                controller.writeCharacteristicNoResponse(
                    SERVICE_UUID,
                    CAN_WINDOW_MOVE_UUID,
                    byteArrayOf(targetWindow.code, WindowMoveDirection.STOP.code)
                )
            }
        }

        internal fun updateStatusFromBle(status: String) {
            val trimmed = status.trim()
            if (trimmed.isEmpty()) return
            val isWindowLifecycle = trimmed.startsWith("WAKING", ignoreCase = true)
            if (_activeWindow != null || _awaitingStatus || isWindowLifecycle) {
                _lastStatus = trimmed
                if (trimmed.startsWith("DONE", ignoreCase = true) ||
                    trimmed.startsWith("ERR", ignoreCase = true)
                ) {
                    _awaitingStatus = false
                }
            }
        }

        internal fun onDisconnected() {
            handler.removeCallbacks(repeatRunnable)
            _activeWindow = null
            _activeDirection = WindowMoveDirection.STOP
            _awaitingStatus = false
        }
    }

    inner class CanSniffer {
        private val maxFrames = 100_000
        private var _filter by mutableStateOf("OFF")
        private val lastBytesById = mutableMapOf<String, List<String>>()

        // Stored chronologically (oldest -> newest) for O(1) appends and full exports
        val frames = mutableStateListOf<CanFrame>()

        fun getFilter(): String = _filter

        fun isActive(): Boolean = _filter != "OFF"

        fun setFilter(newFilter: String) {
            val normalized = newFilter.trim().uppercase().removePrefix("0X").ifEmpty { "OFF" }
            _filter = normalized
            lastBytesById.clear()
            bleController?.writeCharacteristic(
                SERVICE_UUID,
                CAN_SNIFF_FILTER_UUID,
                normalized.toByteArray(Charsets.UTF_8)
            )
        }

        fun clearFrames() {
            frames.clear()
            lastBytesById.clear()
        }

        fun exportAsText(): String {
            val exportedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val frameTimeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
            return buildString {
                appendLine("# CAN Sniffer Capture")
                appendLine("# Exported: $exportedAt")
                appendLine("# Filter: $_filter")
                appendLine("# Frames: ${frames.size} (oldest to newest)")
                appendLine("# Format: <timestamp> <ID>#<HEX_DATA> [changed byte indices]")
                appendLine()
                frames.forEach { frame ->
                    val ts = frameTimeFormat.format(Date(frame.timestampMs))
                    val diffNote = if (frame.changedIndices.isNotEmpty()) {
                        "  // changed bytes: ${frame.changedIndices.sorted()}"
                    } else {
                        ""
                    }
                    appendLine("$ts ${frame.id}#${frame.dataHex}$diffNote")
                }
            }
        }

        internal fun updateFilterFromBle(raw: String) {
            val normalized = raw.trim().uppercase().ifEmpty { "OFF" }
            if (_filter != normalized) {
                _filter = normalized
                lastBytesById.clear()
            }
        }

        internal fun onFrameFromBle(raw: String) {
            val trimmed = raw.trim()
            val separatorIndex = trimmed.indexOf('#')
            if (separatorIndex <= 0) return

            val id = trimmed.substring(0, separatorIndex).uppercase()
            val dataHex = trimmed.substring(separatorIndex + 1).uppercase()
            val bytes = if (dataHex.isEmpty()) emptyList() else dataHex.chunked(2)

            val previousBytes = lastBytesById[id]
            val changedIndices = if (previousBytes == null) {
                emptySet()
            } else {
                bytes.indices.filter { index ->
                    index >= previousBytes.size || previousBytes[index] != bytes[index]
                }.toSet()
            }
            lastBytesById[id] = bytes

            if (frames.size >= maxFrames) {
                frames.removeAt(0)
            }
            frames.add(
                CanFrame(
                    id = id,
                    dataHex = dataHex,
                    bytes = bytes,
                    changedIndices = changedIndices
                )
            )
        }

        internal fun onDisconnected() {
            _filter = "OFF"
            lastBytesById.clear()
        }
    }

    inner class Inverter {
        private var _powerState by mutableStateOf(value = false)
        private var _automaticMode by mutableStateOf(value = true)

        fun getState(): Boolean = _powerState

        fun setState(enabled: Boolean) {
            _powerState = enabled
            _automaticMode = false // Manual override turns off auto mode
            bleController?.writeCharacteristic(SERVICE_UUID, INVERTER_STATE_UUID, (if (enabled) "1" else "0").toByteArray())
            bleController?.writeCharacteristic(SERVICE_UUID, AUTO_MODE_UUID, "0".toByteArray())
        }

        fun getAutoMode(): Boolean = _automaticMode

        fun setAutoMode(enabled: Boolean) {
            _automaticMode = enabled
            bleController?.writeCharacteristic(SERVICE_UUID, AUTO_MODE_UUID, (if (enabled) "1" else "0").toByteArray())
        }

        internal fun updateStateFromBle(enabled: Boolean) {
            _powerState = enabled
        }

        internal fun updateAutoModeFromBle(enabled: Boolean) {
            _automaticMode = enabled
        }
    }

    override fun onValueUpdated(characteristicUuid: UUID, value: ByteArray) {
        val hex = value.joinToString(" ") { "%02X".format(it) }
        Log.d("Car", "onValueUpdated: uuid=$characteristicUuid size=${value.size} bytes=[$hex]")
        when (characteristicUuid) {
            VOLTAGE_UUID -> {
                // ESP32 sends a raw float (4 bytes, little endian)
                if (value.size >= 4) {
                    val voltage = ByteBuffer.wrap(value).order(ByteOrder.LITTLE_ENDIAN).float
                    battery.updateVoltageFromBle(voltage)
                }
            }
            INVERTER_STATE_UUID -> {
                // ESP32 sends a raw bool (1 byte: 1 for true, 0 for false)
                if (value.isNotEmpty()) {
                    val state = value[0].toInt() != 0
                    inverter.updateStateFromBle(state)
                }
            }
            AUTO_MODE_UUID -> {
                // ESP32 sends a raw bool (1 byte: 1 for true, 0 for false)
                if (value.isNotEmpty()) {
                    val auto = value[0].toInt() != 0
                    inverter.updateAutoModeFromBle(auto)
                }
            }
            CAN_BATTERY_VOLTAGE_UUID -> {
                // ESP32 sends a raw float (4 bytes, little endian)
                if (value.size >= 4) {
                    val voltage = ByteBuffer.wrap(value).order(ByteOrder.LITTLE_ENDIAN).float
                    battery.updateCanVoltageFromBle(voltage)
                }
            }
            CAN_RPM_UUID -> {
                // ESP32 sends a raw int32 (4 bytes, little endian)
                if (value.size >= 4) {
                    val rpm = ByteBuffer.wrap(value).order(ByteOrder.LITTLE_ENDIAN).int
                    engine.updateRpmFromBle(rpm)
                }
            }
            CAN_KEY_POSITION_UUID -> {
                // 1 byte: 0 off, 1 accessory, 2 ignition, 3 cranking
                if (value.isNotEmpty()) {
                    val position = KeyPosition.fromCode(value[0].toInt() and 0xFF)
                    key.updatePositionFromBle(position)
                }
            }
            CAN_KEY_INSERTED_UUID -> {
                // 1 byte: 0 / 1
                if (value.isNotEmpty()) {
                    key.updateInsertedFromBle(value[0].toInt() != 0)
                }
            }
            CAN_ENGINE_RUNNING_UUID -> {
                // 1 byte: 0 / 1 (RPM > 400)
                if (value.isNotEmpty()) {
                    engine.updateRunningFromBle(value[0].toInt() != 0)
                }
            }
            CAN_DRIVER_DOOR_OPEN_UUID -> {
                // 1 byte: 0 / 1
                if (value.isNotEmpty()) {
                    doors.updateDriverDoorOpenFromBle(value[0].toInt() != 0)
                }
            }
            CAN_DOORS_UUID -> {
                // 1 byte bitmask: 0x01 driver front, 0x02 pass front, 0x04 driver rear, 0x08 pass rear, 0x10 trunk, 0x20 hood
                if (value.isNotEmpty()) {
                    doors.updateMaskFromBle(value[0].toInt() and 0xFF)
                }
            }
            CAN_SEAT_HEAT_UUID -> {
                // 2 bytes [driver, passenger]: 0 = off, 1 = low, 2 = high
                if (value.size >= 2) {
                    val driver = SeatHeatLevel.fromCode(value[0].toInt() and 0xFF)
                    val passenger = SeatHeatLevel.fromCode(value[1].toInt() and 0xFF)
                    seatHeat.updateFromBle(driver, passenger)
                }
            }
            CAN_LOCK_STATUS_UUID -> {
                // 1 byte: 0x01 driver front, 0x02 pass front, 0x04 driver rear, 0x08 pass rear, 0x10 trunk (1 = unlocked)
                // 0x80 = locks moving (ignore), 0xFF = no data yet
                if (value.isNotEmpty()) {
                    locks.updateMaskFromBle(value[0].toInt() and 0xFF)
                }
            }
            CAN_SEND_UUID -> {
                val text = value.toString(Charsets.UTF_8)
                Log.d("Car", "CAN send status: $text")
                seatHeat.updateSendStatusFromBle(text)
                seatMove.updateStatusFromBle(text)
                windows.updateStatusFromBle(text)
                locks.updateCommandStatusFromBle(text)
                handleVehicleCommandStatus(text)
            }
            CAN_LIGHTS_UUID -> {
                // 1 byte bitmask: 0x04 side lamps, 0x08 low beam, 0x10 front fog, 0x20 rear fog. 0xFF = no data
                if (value.isNotEmpty()) {
                    lights.updateFromBle(value[0].toInt() and 0xFF)
                }
            }
            CAN_INTERIOR_LIGHTS_UUID -> {
                // 1 byte bitmask: 0x10 front, 0x20 rear, 0x40 reading lamp, 0x01 auto mode off. 0xFF = no data
                if (value.isNotEmpty()) {
                    interiorLights.updateFromBle(value[0].toInt() and 0xFF)
                }
            }
            CAN_AIRMATIC_UUID -> {
                // 2 bytes: [damping (0 comfort, 1 sport 1, 2 sport 2), level (raw)]. 0xFF = unknown
                if (value.size >= 2) {
                    airmatic.updateFromBle(
                        value[0].toInt() and 0xFF,
                        value[1].toInt() and 0xFF
                    )
                }
            }
            CAN_COOLANT_TEMP_UUID -> {
                // 1 signed byte in °C. -128 = no data
                if (value.isNotEmpty()) {
                    coolant.updateFromBle(value[0].toInt())
                }
            }
            CAN_DASH_UUID -> {
                val text = value.toString(Charsets.UTF_8)
                Log.d("Car", "Dash status: $text")
                dash.updateStatusFromBle(text)
            }
            CAN_SPEED_UUID -> {
                // 4-byte float, little-endian, km/h (reversing reads positive too)
                if (value.size >= 4) {
                    val kmh = ByteBuffer.wrap(value).order(ByteOrder.LITTLE_ENDIAN).float
                    speed.updateFromBle(kmh)
                }
            }
            CAN_GEAR_UUID -> {
                // 1 byte ASCII letter: P, R, N, D, or ? if unknown
                if (value.isNotEmpty()) {
                    gear.updateFromBle(value[0])
                }
            }
            CAN_WINDOW_POSITIONS_UUID -> {
                // 4 bytes [driver, passenger, rear A, rear B], each 0..100 = % open, 0xFF = no data yet
                if (value.size >= 4) {
                    windows.updatePositionsFromBle(
                        driver = value[0].toInt() and 0xFF,
                        passenger = value[1].toInt() and 0xFF,
                        rearA = value[2].toInt() and 0xFF,
                        rearB = value[3].toInt() and 0xFF
                    )
                }
            }
            CAN_SNIFF_FILTER_UUID -> {
                val text = value.toString(Charsets.UTF_8)
                sniffer.updateFilterFromBle(text)
            }
            CAN_SNIFF_FRAMES_UUID -> {
                val text = value.toString(Charsets.UTF_8)
                sniffer.onFrameFromBle(text)
            }
        }
    }

    override fun onConnectionStateChange(isConnected: Boolean) {
        Log.d("Car", "Connection state: $isConnected")
        if (!isConnected) {
            sniffer.onDisconnected()
            seatHeat.onDisconnected()
            seatMove.onDisconnected()
            windows.onDisconnected()
            locks.onDisconnected()
            dash.onDisconnected()
            resetVehicleCommands()
        }
    }

    override fun onServicesDiscovered(gatt: BluetoothGatt) {
        val service = gatt.getService(SERVICE_UUID)
        if (service == null) {
            Log.e("Car", "Service $SERVICE_UUID not found! Available services: ${gatt.services.map { it.uuid }}")
            return
        }
        Log.d("Car", "Service found with ${service.characteristics.size} characteristics: ${service.characteristics.map { it.uuid }}")
        val notifyCharacteristics = listOf(
            VOLTAGE_UUID,
            INVERTER_STATE_UUID,
            AUTO_MODE_UUID,
            CAN_BATTERY_VOLTAGE_UUID,
            CAN_RPM_UUID,
            CAN_KEY_POSITION_UUID,
            CAN_KEY_INSERTED_UUID,
            CAN_ENGINE_RUNNING_UUID,
            CAN_DRIVER_DOOR_OPEN_UUID,
            CAN_DOORS_UUID,
            CAN_SEAT_HEAT_UUID,
            CAN_LOCK_STATUS_UUID,
            CAN_SEND_UUID,
            CAN_LIGHTS_UUID,
            CAN_INTERIOR_LIGHTS_UUID,
            CAN_AIRMATIC_UUID,
            CAN_COOLANT_TEMP_UUID,
            CAN_DASH_UUID,
            CAN_SPEED_UUID,
            CAN_GEAR_UUID,
            CAN_WINDOW_POSITIONS_UUID,
            CAN_SNIFF_FRAMES_UUID
        )
        notifyCharacteristics.forEach { uuid ->
            val characteristic = service.getCharacteristic(uuid)
            if (characteristic == null) {
                Log.w("Car", "Characteristic NOT found in service: $uuid")
            } else {
                bleController?.enableNotifications(characteristic)
                bleController?.readCharacteristic(characteristic)
            }
        }

        val sniffFilterChar = service.getCharacteristic(CAN_SNIFF_FILTER_UUID)
        if (sniffFilterChar == null) {
            Log.w("Car", "Characteristic NOT found in service: $CAN_SNIFF_FILTER_UUID")
        } else {
            bleController?.readCharacteristic(sniffFilterChar)
        }
    }
}
