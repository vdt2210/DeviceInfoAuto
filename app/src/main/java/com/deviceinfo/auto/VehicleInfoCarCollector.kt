package com.deviceinfo.auto

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.GnssStatus
import android.os.Build
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.car.app.CarContext
import androidx.car.app.connection.CarConnection
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.CarInfo
import androidx.car.app.hardware.info.CarHardwareLocation
import androidx.car.app.hardware.info.CarSensors
import androidx.car.app.hardware.info.EnergyLevel
import androidx.car.app.hardware.info.EnergyProfile
import androidx.car.app.hardware.info.Mileage
import androidx.car.app.hardware.info.Model
import androidx.car.app.hardware.info.Speed
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executor

/**
 * Subscribes to [CarInfo] while an Android Auto / AAOS car-app session is active and mirrors
 * telemetry into [VehicleInfoStore] for the phone vehicle tab. Does not touch [DeviceInfoScreen].
 */
class VehicleInfoCarCollector private constructor(
    private val carContext: CarContext,
) {
    private val executor: Executor = Executor { runnable -> carContext.mainExecutor.execute(runnable) }
    private val locationManager = carContext.getSystemService(LocationManager::class.java)
    private var started = false
    private val lifecycleGate = ActiveGenerationGate()
    private val registrations = mutableSetOf<String>()
    private val cleanup = mutableListOf<Pair<String, () -> Unit>>()

    fun start() {
        if (started) return
        started = true
        val generation = lifecycleGate.start()
        VehicleInfoStore.setCarAppSessionActive(true)
        // Phone GPS is independent of the host hardware API and vehicle permissions.
        startDeviceLocation(generation)
        val requested = attempt("request vehicle permissions") {
            SensitivePermissions.requestVehiclePermissions(carContext) {
                if (lifecycleGate.isCurrent(generation)) requestLocationAndHardware(generation)
            }
        }
        if (requested == null) requestLocationAndHardware(generation)
    }

    private fun requestLocationAndHardware(generation: Long) {
        if (!lifecycleGate.isCurrent(generation)) return
        startHardwareListeners(generation)
        attempt("request location permissions") {
            SensitivePermissions.requestLocationPermissions(carContext) {
                if (!lifecycleGate.isCurrent(generation)) return@requestLocationPermissions
                startDeviceLocation(generation)
                startHardwareListeners(generation)
            }
        }
    }

    private fun startHardwareListeners(generation: Long) {
        if (!lifecycleGate.isCurrent(generation) || carContext.carAppApiLevel < 3) return
        val manager = attempt("get hardware manager") {
            carContext.getCarService(CarHardwareManager::class.java)
        } ?: return
        val info = attempt("get car info") { manager.carInfo }
        if (info != null) {
            register("model") {
                info.fetchModel(executor) { value ->
                    if (lifecycleGate.isCurrent(generation)) applyModel(value)
                }
            }
            val denied = SensitivePermissions.vehicleDenied(carContext)
            if (SensitivePermissions.CAR_FUEL !in denied) {
                register("energy profile") {
                    info.fetchEnergyProfile(executor) { value ->
                        if (lifecycleGate.isCurrent(generation)) applyEnergyProfile(value)
                    }
                }
                val listener = OnCarDataAvailableListener<EnergyLevel> { value ->
                    if (lifecycleGate.isCurrent(generation)) applyEnergy(value)
                }
                register("energy", { info.removeEnergyLevelListener(listener) }) {
                    info.addEnergyLevelListener(executor, listener)
                }
            }
            if (SensitivePermissions.CAR_SPEED !in denied) {
                val listener = OnCarDataAvailableListener<Speed> { value ->
                    if (lifecycleGate.isCurrent(generation)) applySpeed(value)
                }
                register("speed", { info.removeSpeedListener(listener) }) {
                    info.addSpeedListener(executor, listener)
                }
            }
            if (SensitivePermissions.CAR_MILEAGE !in denied) {
                val listener = OnCarDataAvailableListener<Mileage> { value ->
                    if (lifecycleGate.isCurrent(generation)) applyMileage(value)
                }
                register("mileage", { info.removeMileageListener(listener) }) {
                    info.addMileageListener(executor, listener)
                }
            }
        }
        if (SensitivePermissions.hasFineLocationPermission(carContext)) {
            val sensors = attempt("get car sensors") { manager.carSensors } ?: return
            val listener = OnCarDataAvailableListener<CarHardwareLocation> { value ->
                if (lifecycleGate.isCurrent(generation)) {
                    val location = value.location
                    CarLocationStore.updateVehicle(
                        if (location.status == CarValue.STATUS_SUCCESS) location.value else null,
                    )
                }
            }
            register("car location", { sensors.removeCarHardwareLocationListener(listener) }) {
                sensors.addCarHardwareLocationListener(CarSensors.UPDATE_RATE_UI, executor, listener)
            }
        }
    }

    fun stop() {
        if (!started) return
        started = false
        lifecycleGate.stop()
        cleanup.asReversed().forEach { (name, remove) -> attempt("remove $name", remove) }
        cleanup.clear()
        registrations.clear()
        CarGnssInfoStore.clear()
        VehicleInfoStore.setCarAppSessionActive(false)
        VehicleInfoStore.clear()
        CarLocationStore.clear()
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun startDeviceLocation(generation: Long) {
        if (!lifecycleGate.isCurrent(generation)) return
        if (!SensitivePermissions.hasLocationPermission(carContext)) return
        val manager = locationManager ?: return
        val fine = SensitivePermissions.hasFineLocationPermission(carContext)
        // GPS/GNSS need precise access; approximate access can use network location.
        val provider = if (fine) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (lifecycleGate.isCurrent(generation)) {
                    val current = CarLocationStore.snapshot().device
                    if (current == null || location.elapsedRealtimeNanos >= current.elapsedRealtimeNanos) {
                        CarLocationStore.updateDevice(location)
                    }
                }
            }

            override fun onProviderDisabled(provider: String) {
                if (!lifecycleGate.isCurrent(generation)) return
                CarLocationStore.updateDevice(null)
                CarGnssInfoStore.clear()
            }
        }
        register("device location", { manager.removeUpdates(listener) }) {
            // Keep listening while disabled so enabling GPS later produces updates.
            manager.requestLocationUpdates(provider, 1_000L, 0f, listener, Looper.getMainLooper())
            attempt("last known location") {
                manager.getLastKnownLocation(provider)?.let(listener::onLocationChanged)
            }
        }
        if (!fine) return
        val callback = object : GnssStatus.Callback() {
            override fun onStopped() {
                if (lifecycleGate.isCurrent(generation)) CarGnssInfoStore.clear()
            }

            override fun onFirstFix(ttffMillis: Int) {
                if (lifecycleGate.isCurrent(generation)) CarGnssInfoStore.updateTimeToFirstFix(ttffMillis)
            }

            override fun onSatelliteStatusChanged(status: GnssStatus) {
                if (lifecycleGate.isCurrent(generation)) CarGnssInfoStore.updateStatus(status)
            }
        }
        register("gnss", { manager.unregisterGnssStatusCallback(callback) }) {
            val registered = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                manager.registerGnssStatusCallback(executor, callback)
            } else {
                manager.registerGnssStatusCallback(callback, Handler(Looper.getMainLooper()))
            }
            check(registered) { "GNSS callback registration rejected" }
        }
    }

    private fun register(name: String, remove: (() -> Unit)? = null, add: () -> Unit) {
        if (name in registrations) return
        attempt("register $name") {
            add()
            registrations.add(name)
            if (remove != null) cleanup.add(name to remove)
        }
    }

    private fun <T> attempt(operation: String, action: () -> T): T? = try {
        action()
    } catch (error: Exception) {
        Log.w("VehicleInfoCollector", "Failed to $operation", error)
        null
    }

    private fun applyModel(model: Model) {
        VehicleInfoStore.update {
            it.copy(
                make = unwrapString(model.manufacturer),
                model = unwrapString(model.name),
                year = unwrapInt(model.year),
                lastUpdatedAtMs = now(),
                hardwareActive = true,
            )
        }
    }

    private fun applyEnergyProfile(profile: EnergyProfile) {
        VehicleInfoStore.update {
            it.copy(
                fuelTypes = unwrapIntList(profile.fuelTypes),
                evConnectorTypes = unwrapIntList(profile.evConnectorTypes),
                lastUpdatedAtMs = now(),
                hardwareActive = true,
            )
        }
    }

    private fun applySpeed(speed: Speed) {
        VehicleInfoStore.update {
            it.copy(
                // AndroidX uses negative speed for backwards motion.
                speedDisplayMps = unwrapFloat(speed.displaySpeedMetersPerSecond, allowNegative = true),
                speedRawMps = unwrapFloat(speed.rawSpeedMetersPerSecond, allowNegative = true),
                speedUpdatedAtMs = SystemClock.elapsedRealtime(),
                lastUpdatedAtMs = now(),
                hardwareActive = true,
            )
        }
    }

    private fun applyEnergy(energy: EnergyLevel) {
        VehicleInfoStore.update {
            it.copy(
                fuelVolumePercent = unwrapFloat(energy.fuelPercent),
                evBatteryPercent = unwrapFloat(energy.batteryPercent),
                fuelLevelLow = unwrapBoolean(energy.energyIsLow),
                rangeRemainingMeters = unwrapFloat(energy.rangeRemainingMeters)?.toInt(),
                energyUpdatedAtMs = SystemClock.elapsedRealtime(),
                lastUpdatedAtMs = now(),
                hardwareActive = true,
            )
        }
    }

    private fun applyMileage(mileage: Mileage) {
        VehicleInfoStore.update {
            it.copy(
                // AndroidX getOdometerMeters actually returns kilometers despite its name.
                odometerMeters = unwrapFloat(mileage.odometerMeters)?.let { (it.toDouble() * 1_000).toLong() },
                lastUpdatedAtMs = now(),
                hardwareActive = true,
            )
        }
    }

    private fun unwrapString(value: CarValue<String>?): String? {
        if (value == null || !value.isSuccess()) return null
        return value.value?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun unwrapInt(value: CarValue<Int>?): Int? {
        if (value == null || !value.isSuccess()) return null
        val v = value.value ?: return null
        return v.takeIf { it > 0 }
    }

    private fun unwrapFloat(value: CarValue<Float>?, allowNegative: Boolean = false): Float? {
        if (value == null || !value.isSuccess()) return null
        val v = value.value ?: return null
        return v.takeIf { it.isFinite() && (allowNegative || it >= 0f) }
    }

    private fun unwrapBoolean(value: CarValue<Boolean>?): Boolean? {
        if (value == null || !value.isSuccess()) return null
        return value.value
    }

    private fun unwrapIntList(value: CarValue<List<Int>>?): List<Int> {
        if (value == null || !value.isSuccess()) return emptyList()
        return value.value.orEmpty()
    }

    private fun CarValue<*>.isSuccess(): Boolean = status == CarValue.STATUS_SUCCESS

    private fun now(): Long = System.currentTimeMillis()

    companion object {
        private val collectors = mutableMapOf<CarContext, VehicleInfoCarCollector>()

        fun attach(carContext: CarContext, owner: LifecycleOwner) {
            if (owner.lifecycle.currentState == Lifecycle.State.DESTROYED) return
            if (carContext in collectors) return
            val collector = VehicleInfoCarCollector(carContext)
            collectors[carContext] = collector
            owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) = collector.start()
                override fun onStop(owner: LifecycleOwner) = collector.stop()
                override fun onDestroy(owner: LifecycleOwner) {
                    collectors.remove(carContext)
                    collector.stop()
                    owner.lifecycle.removeObserver(this)
                }
            })
        }
    }
}

object VehicleInfoReader {

    fun read(context: Context, hw: VehicleHardwareSnapshot = VehicleInfoStore.snapshot()): VehicleTabSnapshot {
        val connectionType = VehicleConnectionState.connectionType()
        val sessionActive = VehicleInfoStore.isCarAppSessionActive()
        val connectionSummary = if (sessionActive && connectionType == CarConnection.CONNECTION_TYPE_NOT_CONNECTED) {
            context.getString(R.string.vehicle_connection_unknown)
        } else {
            connectionLabel(context, connectionType)
        }
        val connected = connectionType != CarConnection.CONNECTION_TYPE_NOT_CONNECTED || sessionActive
        if (!connected) {
            return VehicleTabSnapshot(
                connectionSummary = connectionSummary,
                dataStatus = context.getString(R.string.vehicle_data_connect_aa),
            )
        }
        if (!sessionActive) {
            return VehicleTabSnapshot(
                connectionSummary = connectionSummary,
                dataStatus = context.getString(R.string.vehicle_data_open_aa_app),
            )
        }
        val powertrain = VehiclePowertrainRules.fromHardware(hw)
        val dataStatus = if (hw.lastUpdatedAtMs > 0L) {
            context.getString(R.string.vehicle_data_live)
        } else {
            context.getString(R.string.vehicle_data_waiting)
        }
        return VehicleTabSnapshot(
            dataRowsVisible = true,
            connectionSummary = connectionSummary,
            make = VehicleInfoFormats.textOrDash(context, hw.make),
            model = VehicleInfoFormats.textOrDash(context, hw.model),
            year = VehicleInfoFormats.yearLabel(context, hw.year),
            speedDisplay = MeasurementUnits.speed(context, hw.speedDisplayMps),
            speedRaw = MeasurementUnits.speed(context, hw.speedRawMps),
            fuelLevel = VehicleInfoFormats.percentWithEnergyLow(
                context,
                hw.fuelVolumePercent,
                hw.fuelLevelLow.takeIf { powertrain == VehiclePowertrain.FUEL || powertrain == VehiclePowertrain.HYBRID },
                R.string.vehicle_energy_low_fuel,
            ),
            evBattery = VehicleInfoFormats.percentWithEnergyLow(
                context,
                hw.evBatteryPercent,
                hw.fuelLevelLow.takeIf { powertrain == VehiclePowertrain.EV || powertrain == VehiclePowertrain.HYBRID },
                R.string.vehicle_energy_low_battery,
            ),
            rangeRemaining = MeasurementUnits.range(context, hw.rangeRemainingMeters),
            odometer = MeasurementUnits.odometer(context, hw.odometerMeters),
            fuelTypes = VehicleInfoFormats.fuelTypeLabels(context, hw.fuelTypes),
            evConnectors = VehicleInfoFormats.evConnectorLabels(context, hw.evConnectorTypes),
            dataStatus = dataStatus,
            powertrain = powertrain,
        )
    }

    fun connectionLabel(context: Context, connectionType: Int): String =
        when (connectionType) {
            CarConnection.CONNECTION_TYPE_PROJECTION ->
                context.getString(R.string.vehicle_connection_projection)
            CarConnection.CONNECTION_TYPE_NATIVE ->
                context.getString(R.string.vehicle_connection_native)
            CarConnection.CONNECTION_TYPE_NOT_CONNECTED ->
                context.getString(R.string.vehicle_connection_none)
            else -> context.getString(R.string.vehicle_connection_unknown)
        }
}
