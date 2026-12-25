package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DailySummaryEntity
import com.example.data.DataExporter
import com.example.data.DataImporter
import com.example.data.DtcRecordEntity
import com.example.data.DtcRepository
import com.example.data.FiestaDatabase
import com.example.data.FuelFillUpEntity
import com.example.data.RawObdLogEntity
import com.example.data.StorageStats
import com.example.data.TripMeterEntity
import com.example.data.TripRepository
import com.example.obd.BluetoothSppTransport
import com.example.obd.CommandValidationResult
import com.example.obd.ConnectionState
import com.example.obd.CustomPidDefinition
import com.example.obd.CustomPidFormula
import com.example.obd.ExperimentalPidReadout
import com.example.obd.ExperimentalResponseParser
import com.example.obd.LiveTelemetry
import com.example.obd.ObdConnectionManager
import com.example.obd.ObdResponse
import com.example.obd.PairedDeviceInfo
import com.example.obd.QuickProbeResult
import com.example.obd.SavedConnectionSettings
import com.example.service.ObdRecordingService
import com.example.settings.ActiveAlert
import com.example.settings.AlertSettings
import com.example.settings.AppearanceRepository
import com.example.settings.AppearanceSettings
import com.example.settings.ConnectionPreferences
import com.example.settings.CustomPidConfig
import com.example.settings.CustomPidPreferences
import com.example.settings.DashboardConfig
import com.example.settings.DashboardMetricKey
import com.example.settings.DashboardPage
import com.example.settings.DashboardRepository
import com.example.settings.DashboardSlotConfig
import com.example.settings.FuelPreferences
import com.example.settings.FuelSettings
import com.example.settings.PermissionHelper
import com.example.settings.PermissionStatus
import com.example.settings.resolveMetricReadout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class AppTab {
    DRIVE,
    LIVE,
    DTC,
    HISTORY,
    SETTINGS
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appearanceRepo = AppearanceRepository(application.applicationContext)
    private val connectionPrefs = ConnectionPreferences(application.applicationContext)
    private val dashboardRepo = DashboardRepository(application.applicationContext)
    private val fuelPrefs = FuelPreferences(application.applicationContext)
    private val customPidPrefs = CustomPidPreferences(application.applicationContext)
    private val database = FiestaDatabase.getInstance(application.applicationContext)
    private val tripRepo = TripRepository(
        application.applicationContext,
        database.tripDao()
    )
    private val dtcRepo = DtcRepository(database.dtcDao())
    private val fuelDao = database.fuelFillUpDao()
    private val logDao = database.rawObdLogDao()

    private val obdManager = ObdConnectionManager(
        context = application.applicationContext,
        scope = viewModelScope,
        onProtocolDetected = { proto ->
            connectionPrefs.saveProtocol(proto.code, proto.description)
        },
        onLogEvent = { cmd, rx, err, sim ->
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    logDao.insert(
                        RawObdLogEntity(
                            timestampMs = System.currentTimeMillis(),
                            command = cmd,
                            response = rx,
                            errorType = err,
                            isSimulated = sim
                        )
                    )
                    logDao.trimToLimit(1000)
                }
            }
        }
    )

    val appearance: StateFlow<AppearanceSettings> = appearanceRepo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppearanceSettings()
    )

    val dashboardConfig: StateFlow<DashboardConfig> = dashboardRepo.config.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardConfig()
    )

    val savedConnection: StateFlow<SavedConnectionSettings> = connectionPrefs.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SavedConnectionSettings()
    )

    val realTripMeters: StateFlow<List<TripMeterEntity>> = tripRepo.observeTripMeters(false)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val simTripMeters: StateFlow<List<TripMeterEntity>> = tripRepo.observeTripMeters(true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val realDailySummaries: StateFlow<List<DailySummaryEntity>> = tripRepo.observeDailySummaries(false)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val simDailySummaries: StateFlow<List<DailySummaryEntity>> = tripRepo.observeDailySummaries(true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val realDtcs: StateFlow<List<DtcRecordEntity>> = dtcRepo.observeAll(false)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val simDtcs: StateFlow<List<DtcRecordEntity>> = dtcRepo.observeAll(true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fuelSettings: StateFlow<FuelSettings> = fuelPrefs.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FuelSettings())

    val customPidConfig: StateFlow<CustomPidConfig> = customPidPrefs.config
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CustomPidConfig())

    private val _experimentalReadouts = MutableStateFlow<Map<String, ExperimentalPidReadout>>(emptyMap())
    val experimentalReadouts: StateFlow<Map<String, ExperimentalPidReadout>> = _experimentalReadouts.asStateFlow()

    private val _quickProbeResult = MutableStateFlow<QuickProbeResult?>(null)
    val quickProbeResult: StateFlow<QuickProbeResult?> = _quickProbeResult.asStateFlow()

    private val _experimentalBusy = MutableStateFlow(false)
    val experimentalBusy: StateFlow<Boolean> = _experimentalBusy.asStateFlow()

    private val _experimentalMessage = MutableStateFlow<String?>(null)
    val experimentalMessage: StateFlow<String?> = _experimentalMessage.asStateFlow()

    val realFillUps: StateFlow<List<FuelFillUpEntity>> = fuelDao.observeAll(false)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val simFillUps: StateFlow<List<FuelFillUpEntity>> = fuelDao.observeAll(true)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val connectionState: StateFlow<ConnectionState> = obdManager.connectionState
    val telemetry: StateFlow<LiveTelemetry> = obdManager.telemetry

    private val _selectedTab = MutableStateFlow(AppTab.DRIVE)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _backgroundBitmap = MutableStateFlow<ImageBitmap?>(null)
    val backgroundBitmap: StateFlow<ImageBitmap?> = _backgroundBitmap.asStateFlow()

    private val _photoError = MutableStateFlow(false)
    val photoError: StateFlow<Boolean> = _photoError.asStateFlow()

    private val _permissionStatus = MutableStateFlow(
        PermissionHelper.checkStatus(application.applicationContext)
    )
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<PairedDeviceInfo>>(emptyList())
    val pairedDevices: StateFlow<List<PairedDeviceInfo>> = _pairedDevices.asStateFlow()

    private val _isBluetoothEnabled = MutableStateFlow(false)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    val errorLogCount: StateFlow<Int> = logDao.observeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _maskVinInLog = MutableStateFlow(true)
    val maskVinInLog: StateFlow<Boolean> = _maskVinInLog.asStateFlow()

    private val _exportMessage = MutableStateFlow<String?>(null)
    val exportMessage: StateFlow<String?> = _exportMessage.asStateFlow()

    private val _dtcBusy = MutableStateFlow(false)
    val dtcBusy: StateFlow<Boolean> = _dtcBusy.asStateFlow()

    private val _dtcMessage = MutableStateFlow<String?>(null)
    val dtcMessage: StateFlow<String?> = _dtcMessage.asStateFlow()

    private val _simIgnitionOnly = MutableStateFlow(false)
    val simIgnitionOnly: StateFlow<Boolean> = _simIgnitionOnly.asStateFlow()

    private val _activeAlerts = MutableStateFlow<List<ActiveAlert>>(emptyList())
    val activeAlerts: StateFlow<List<ActiveAlert>> = _activeAlerts.asStateFlow()

    private val _metricHistory = MutableStateFlow<Map<DashboardMetricKey, List<Float>>>(emptyMap())
    val metricHistory: StateFlow<Map<DashboardMetricKey, List<Float>>> = _metricHistory.asStateFlow()

    private var loadedPhotoPath: String? = null
    private var autoConnectAttempted = false
    private var recordingServiceActive = false
    private val lastAlertSoundMs = mutableMapOf<String, Long>()

    init {
        viewModelScope.launch {
            appearance.collect { current ->
                val path = current.backgroundPhotoPath
                if (path != loadedPhotoPath) {
                    loadedPhotoPath = path
                    _backgroundBitmap.value = if (path != null) {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                BitmapFactory.decodeFile(path)?.asImageBitmap()
                            }.getOrNull()
                        }
                    } else {
                        null
                    }
                }
            }
        }

        refreshBluetoothDevices()
        maybeAutoConnectOnLaunch()
        startTripRecorderLoop()
        refreshStorageStats()
    }

    /**
     * Periodically integrates live telemetry (once per second) into whichever
     * Tripmeter is currently active, keeping simulator and real records isolated.
     */
    private fun startTripRecorderLoop() {
        viewModelScope.launch {
            var lastTickMs = System.currentTimeMillis()
            var sampleTick = 0
            while (isActive) {
                delay(1_000L)
                val nowMs = System.currentTimeMillis()
                val conn = connectionState.value
                val data = telemetry.value
                if (conn is ConnectionState.Connected && data.pidScanCompleted) {
                    val saveSample = (sampleTick % 2 == 0)
                    tripRepo.recordTelemetryTick(
                        prevMs = lastTickMs,
                        nowMs = nowMs,
                        telemetry = data,
                        simulated = conn.isSimulated,
                        saveRawSample = saveSample,
                        calibrationFactor = fuelSettings.value.calibrationFactor
                    )
                    updateSparklineHistory(data)
                    evaluateAndNotifyAlerts(data, nowMs)
                    if (sampleTick % 2 == 0) {
                        val prefix = if (conn.isSimulated) "[Deneme] " else ""
                        val rpmText = data.rpm?.toInt()?.let { "$it dev/dk" } ?: "— dev/dk"
                        val speedText = data.speedKmh?.let { "$it km/sa" } ?: "— km/sa"
                        ObdRecordingService.startOrUpdate(
                            context = getApplication(),
                            title = "${prefix}Fiesta OBD kayıt aktif",
                            text = "$rpmText · $speedText"
                        )
                        recordingServiceActive = true
                    }
                    sampleTick += 1
                    if (sampleTick % 10 == 0) {
                        refreshStorageStats()
                    }
                } else if (conn !is ConnectionState.Connected) {
                    if (_activeAlerts.value.isNotEmpty()) _activeAlerts.value = emptyList()
                    if (recordingServiceActive) {
                        ObdRecordingService.stop(getApplication())
                        recordingServiceActive = false
                    }
                }
                lastTickMs = nowMs
            }
        }
    }

    private fun updateSparklineHistory(data: LiveTelemetry) {
        val current = _metricHistory.value.toMutableMap()
        var changed = false
        for (metric in DashboardMetricKey.entries) {
            val numeric = resolveMetricReadout(metric, data, "—", "Yok").rawNumeric ?: continue
            val prev = current[metric].orEmpty()
            val next = (prev + numeric).takeLast(24)
            current[metric] = next
            changed = true
        }
        if (changed) _metricHistory.value = current
    }

    private fun evaluateAndNotifyAlerts(data: LiveTelemetry, nowMs: Long) {
        val alertSettings = dashboardConfig.value.alerts
        val found = DashboardConfig.evaluateAlerts(data, alertSettings)
        _activeAlerts.value = found
        if (!alertSettings.soundAlertsEnabled || found.isEmpty()) return
        val shouldBeep = found.any { alert ->
            val last = lastAlertSoundMs[alert.id] ?: 0L
            nowMs - last >= 15_000L
        }
        if (shouldBeep) {
            found.forEach { lastAlertSoundMs[it.id] = nowMs }
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55)
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
                    delay(220L)
                    tg.release()
                }
            }
        }
    }

    fun selectDashboardPage(page: DashboardPage) {
        viewModelScope.launch { dashboardRepo.setActivePage(page) }
    }

    fun saveDashboardSlot(
        page: DashboardPage,
        isLandscape: Boolean,
        slotIndex: Int,
        updated: DashboardSlotConfig
    ) {
        viewModelScope.launch {
            val current = dashboardConfig.value.slotsFor(page, isLandscape).toMutableList()
            if (slotIndex in current.indices) {
                current[slotIndex] = updated
                dashboardRepo.saveSlots(page, isLandscape, current)
            }
        }
    }

    fun moveDashboardSlot(
        page: DashboardPage,
        isLandscape: Boolean,
        fromIndex: Int,
        toIndex: Int
    ) {
        viewModelScope.launch {
            val current = dashboardConfig.value.slotsFor(page, isLandscape).toMutableList()
            if (fromIndex in current.indices && toIndex in current.indices) {
                val temp = current[fromIndex]
                current[fromIndex] = current[toIndex]
                current[toIndex] = temp
                dashboardRepo.saveSlots(page, isLandscape, current)
            }
        }
    }

    fun resetDashboardPage(page: DashboardPage, isLandscape: Boolean) {
        viewModelScope.launch { dashboardRepo.resetPage(page, isLandscape) }
    }

    fun updateAlertSettings(alerts: AlertSettings) {
        viewModelScope.launch { dashboardRepo.updateAlerts(alerts) }
    }

    fun scanDtcs() {
        val conn = connectionState.value as? ConnectionState.Connected ?: run {
            _dtcMessage.value = "Tarama için önce adaptöre veya deneme moduna bağlan."
            return
        }
        if (_dtcBusy.value) return
        viewModelScope.launch {
            _dtcBusy.value = true
            _dtcMessage.value = null
            val activeList = if (conn.isSimulated) simTripMeters.value else realTripMeters.value
            val estKm = activeList.firstOrNull { it.isActive }?.distanceKm

            val scanResult = obdManager.scanDtcs()
            scanResult.onSuccess { batch ->
                val newlyFound = dtcRepo.recordScan(
                    batch = batch,
                    simulated = conn.isSimulated,
                    estimatedKm = estKm
                )
                if (newlyFound.isNotEmpty()) {
                    ObdRecordingService.notifyNewDtc(
                        context = getApplication(),
                        codes = newlyFound.map { it.code },
                        isSimulated = conn.isSimulated
                    )
                }
                val total = batch.storedCodes.size + batch.pendingCodes.size + batch.permanentCodes.size
                _dtcMessage.value = if (total == 0) {
                    "Tarama tamamlandı: Araçta aktif, bekleyen veya kalıcı arıza kodu bulunamadı."
                } else {
                    "Tarama tamamlandı: ${batch.storedCodes.size} kayıtlı, ${batch.pendingCodes.size} bekleyen, ${batch.permanentCodes.size} kalıcı kod."
                }
            }.onFailure { err ->
                _dtcMessage.value = "Arıza taraması başarısız: ${err.message ?: "bilinmeyen hata"}"
            }
            _dtcBusy.value = false
        }
    }

    fun clearDtcsSafely() {
        val conn = connectionState.value as? ConnectionState.Connected ?: run {
            _dtcMessage.value = "Kod silmek için önce bağlan."
            return
        }
        val data = telemetry.value
        if (data.speedKmh != 0 || data.rpm != 0f) {
            _dtcMessage.value = "Güvenlik kilidi: Kod silme yalnızca araç dururken (0 km/sa) ve motor kapalıyken (0 dev/dk) yapılabilir."
            return
        }
        if (_dtcBusy.value) return
        viewModelScope.launch {
            _dtcBusy.value = true
            val ok = obdManager.clearDtcs()
            if (ok) {
                val marked = dtcRepo.markCleared(conn.isSimulated)
                _dtcMessage.value = "Mod 04 gönderildi. Uygulama geçmişi korundu ($marked kayıt 'silinmiş' olarak işaretlendi)."
            } else {
                _dtcMessage.value = "Mod 04 onaylanmadı. Adaptör yanıtı alınamadı; geçmiş değiştirilmedi."
            }
            _dtcBusy.value = false
        }
    }

    fun setSimulatorIgnitionOnly(enabled: Boolean) {
        _simIgnitionOnly.value = enabled
        obdManager.setSimulatorIgnitionOnly(enabled)
    }

    fun clearDtcMessage() {
        _dtcMessage.value = null
    }

    fun setExperimentalModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            customPidPrefs.setExperimentalEnabled(enabled)
            if (!enabled) {
                _experimentalMessage.value = null
            }
        }
    }

    fun saveCustomPid(def: CustomPidDefinition) {
        viewModelScope.launch {
            customPidPrefs.saveDefinition(def)
            _experimentalMessage.value = "${def.name} (${def.command}) kaydedildi."
        }
    }

    fun deleteCustomPid(id: String) {
        viewModelScope.launch {
            customPidPrefs.deleteDefinition(id)
            _experimentalReadouts.value = _experimentalReadouts.value - id
        }
    }

    fun toggleCustomPid(id: String, enabled: Boolean) {
        viewModelScope.launch {
            customPidPrefs.toggleDefinition(id, enabled)
        }
    }

    fun loadStandardExperimentalExamples() {
        viewModelScope.launch {
            customPidPrefs.loadStandardExamples()
            _experimentalMessage.value = "Standart 22F4xx deneysel örnekleri yüklendi (araçta desteklenmeyebilir)."
        }
    }

    fun probeSingleCustomPid(def: CustomPidDefinition) {
        if (_experimentalBusy.value) return
        val conn = connectionState.value as? ConnectionState.Connected ?: run {
            _experimentalMessage.value = "Önce adaptöre veya deneme moduna bağlan."
            return
        }
        viewModelScope.launch {
            _experimentalBusy.value = true
            val readout = executeCustomPidProbe(def, conn.isSimulated)
            _experimentalReadouts.value = _experimentalReadouts.value + (def.id to readout)
            _experimentalBusy.value = false
        }
    }

    fun probeAllCustomPids() {
        if (_experimentalBusy.value) return
        val conn = connectionState.value as? ConnectionState.Connected ?: run {
            _experimentalMessage.value = "Önce adaptöre veya deneme moduna bağlan."
            return
        }
        val activeDefs = customPidConfig.value.definitions.filter { it.isEnabled }
        if (activeDefs.isEmpty()) {
            _experimentalMessage.value = "Okunacak etkin özel ölçüm kodu yok."
            return
        }
        viewModelScope.launch {
            _experimentalBusy.value = true
            val next = _experimentalReadouts.value.toMutableMap()
            var okCount = 0
            for (def in activeDefs) {
                val readout = executeCustomPidProbe(def, conn.isSimulated)
                next[def.id] = readout
                if (!readout.isError && readout.computedValue != null) okCount++
            }
            _experimentalReadouts.value = next
            _experimentalMessage.value = "Okuma tamamlandı: ${activeDefs.size} kod içinden $okCount tanesi yanıt verdi."
            _experimentalBusy.value = false
        }
    }

    fun quickProbeCommand(command: String) {
        if (_experimentalBusy.value) return
        val conn = connectionState.value as? ConnectionState.Connected ?: run {
            _experimentalMessage.value = "Test için önce adaptöre veya deneme moduna bağlan."
            return
        }
        viewModelScope.launch {
            _experimentalBusy.value = true
            val res = obdManager.probeReadOnlyCommand(command)
            _quickProbeResult.value = res.fold(
                onSuccess = { (valid, response) ->
                    buildQuickProbeResult(valid, response, conn.isSimulated)
                },
                onFailure = { err ->
                    QuickProbeResult(
                        command = command.trim().uppercase(),
                        rawHex = "",
                        dataBytes = emptyList(),
                        statusText = err.message ?: "Komut engellendi",
                        isError = true,
                        isSimulated = conn.isSimulated
                    )
                }
            )
            _experimentalBusy.value = false
        }
    }

    fun clearExperimentalMessage() {
        _experimentalMessage.value = null
    }

    private suspend fun executeCustomPidProbe(
        def: CustomPidDefinition,
        isSimulated: Boolean
    ): ExperimentalPidReadout {
        val res = obdManager.probeReadOnlyCommand(def.command)
        return res.fold(
            onSuccess = { (valid, response) ->
                when (response) {
                    is ObdResponse.Failure -> ExperimentalPidReadout(
                        definitionId = def.id,
                        command = valid.normalizedCommand,
                        rawHex = response.raw,
                        dataBytes = emptyList(),
                        computedValue = null,
                        statusText = response.type.labelTr,
                        isError = true,
                        isSimulated = isSimulated
                    )
                    is ObdResponse.Success -> {
                        val (bytes, parseStatus) = ExperimentalResponseParser.parsePayloadBytes(
                            modeHex = valid.modeHex,
                            pidHex = valid.pidHex,
                            rawCleaned = response.cleaned
                        )
                        if (bytes == null) {
                            ExperimentalPidReadout(
                                definitionId = def.id,
                                command = valid.normalizedCommand,
                                rawHex = response.cleaned,
                                dataBytes = emptyList(),
                                computedValue = null,
                                statusText = parseStatus,
                                isError = true,
                                isSimulated = isSimulated
                            )
                        } else {
                            val computed = CustomPidFormula.evaluate(def.formula, bytes)
                            ExperimentalPidReadout(
                                definitionId = def.id,
                                command = valid.normalizedCommand,
                                rawHex = response.cleaned,
                                dataBytes = bytes,
                                computedValue = computed,
                                statusText = if (computed != null) "Başarılı" else "Formül hatası",
                                isError = computed == null,
                                isSimulated = isSimulated
                            )
                        }
                    }
                }
            },
            onFailure = { err ->
                ExperimentalPidReadout(
                    definitionId = def.id,
                    command = def.command,
                    rawHex = "",
                    dataBytes = emptyList(),
                    computedValue = null,
                    statusText = err.message ?: "Hata",
                    isError = true,
                    isSimulated = isSimulated
                )
            }
        )
    }

    private fun buildQuickProbeResult(
        valid: CommandValidationResult.Valid,
        response: ObdResponse,
        isSimulated: Boolean
    ): QuickProbeResult = when (response) {
        is ObdResponse.Failure -> QuickProbeResult(
            command = valid.normalizedCommand,
            rawHex = response.raw,
            dataBytes = emptyList(),
            statusText = response.type.labelTr,
            isError = true,
            isSimulated = isSimulated
        )
        is ObdResponse.Success -> {
            val (bytes, status) = ExperimentalResponseParser.parsePayloadBytes(
                modeHex = valid.modeHex,
                pidHex = valid.pidHex,
                rawCleaned = response.cleaned
            )
            QuickProbeResult(
                command = valid.normalizedCommand,
                rawHex = response.cleaned,
                dataBytes = bytes.orEmpty(),
                statusText = status,
                isError = bytes == null,
                isSimulated = isSimulated
            )
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = tripRepo.getStorageStats()
        }
    }

    fun createTripMeter(name: String) {
        viewModelScope.launch {
            val conn = connectionState.value
            val isSim = conn is ConnectionState.Connected && conn.isSimulated
            tripRepo.createAndStartTripMeter(name, simulated = isSim)
            refreshStorageStats()
        }
    }

    fun stopTripMeter(id: Long) {
        viewModelScope.launch {
            tripRepo.stopTripMeter(id)
            refreshStorageStats()
        }
    }

    fun activateTripMeter(trip: TripMeterEntity) {
        viewModelScope.launch {
            tripRepo.activateTripMeter(trip.id, simulated = trip.isSimulated)
        }
    }

    fun resetTripMeter(id: Long) {
        viewModelScope.launch {
            tripRepo.resetTripMeter(id)
        }
    }

    fun deleteTripMeter(id: Long) {
        viewModelScope.launch {
            tripRepo.deleteTripMeter(id)
            refreshStorageStats()
        }
    }

    fun addFuelFillUp(
        odometerKm: Double,
        liters: Double,
        totalCostTl: Double,
        isFullTank: Boolean,
        isSimulated: Boolean,
        note: String?
    ) {
        viewModelScope.launch {
            fuelDao.insert(
                FuelFillUpEntity(
                    timestampMs = System.currentTimeMillis(),
                    odometerKm = odometerKm,
                    liters = liters,
                    totalCostTl = totalCostTl,
                    isFullTank = isFullTank,
                    isSimulated = isSimulated,
                    note = note?.trim()?.ifEmpty { null }
                )
            )
            // Update active fuel unit price from latest real fill-up automatically
            if (!isSimulated && liters > 0.0 && totalCostTl > 0.0) {
                fuelPrefs.setFuelPrice(totalCostTl / liters)
            }
            refreshStorageStats()
        }
    }

    fun deleteFuelFillUp(id: Long) {
        viewModelScope.launch {
            fuelDao.deleteById(id)
            refreshStorageStats()
        }
    }

    fun setTankCapacity(liters: Double) {
        viewModelScope.launch { fuelPrefs.setTankCapacity(liters) }
    }

    fun setCalibrationFactor(factor: Double) {
        viewModelScope.launch { fuelPrefs.setCalibrationFactor(factor) }
    }

    fun setFuelPrice(priceTlPerLiter: Double) {
        viewModelScope.launch { fuelPrefs.setFuelPrice(priceTlPerLiter) }
    }

    fun exportZipToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val trips = tripRepo.getAllTripsForExport()
                    val days = tripRepo.getAllDailyForExport()
                    val samples = tripRepo.getAllSamplesForExport()
                    val fillUps = fuelDao.getAllOnce()
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openOutputStream(uri)?.use { out ->
                        DataExporter.writeZipExport(out, trips, days, samples, fillUps)
                    } ?: error("Dosya yazılamadı")
                    Triple(trips.size, samples.size, fillUps.size)
                }
            }
            _exportMessage.value = result.fold(
                onSuccess = { (t, s, f) -> "ZIP dışa aktarıldı ($t yolculuk sayacı, $s ölçüm, $f dolum)." },
                onFailure = { "Dışa aktarma hatası: ${it.message ?: "bilinmeyen hata"}" }
            )
        }
    }

    fun exportJsonToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val trips = tripRepo.getAllTripsForExport()
                    val days = tripRepo.getAllDailyForExport()
                    val samples = tripRepo.getAllSamplesForExport()
                    val fillUps = fuelDao.getAllOnce()
                    val json = DataExporter.buildJsonBackup(trips, days, samples, fillUps)
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Dosya yazılamadı")
                    Triple(trips.size, samples.size, fillUps.size)
                }
            }
            _exportMessage.value = result.fold(
                onSuccess = { (t, s, f) -> "JSON yedek kaydedildi ($t yolculuk sayacı, $s ölçüm, $f dolum)." },
                onFailure = { "Yedekleme hatası: ${it.message ?: "bilinmeyen hata"}" }
            )
        }
    }

    fun buildShareZipIntent(onReady: (Intent) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val exportDir = File(app.cacheDir, "exports").apply { mkdirs() }
                    exportDir.listFiles()?.forEach { it.delete() }
                    val file = File(exportDir, "fiesta_obd_${DataExporter.exportTimestampTag()}.zip")
                    val trips = tripRepo.getAllTripsForExport()
                    val days = tripRepo.getAllDailyForExport()
                    val samples = tripRepo.getAllSamplesForExport()
                    val fillUps = fuelDao.getAllOnce()
                    FileOutputStream(file).use { out ->
                        DataExporter.writeZipExport(out, trips, days, samples, fillUps)
                    }
                    FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                }
            }
            result.onSuccess { uri ->
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                onReady(Intent.createChooser(intent, "Fiesta OBD Verilerini Paylaş"))
            }.onFailure { err ->
                _exportMessage.value = "Paylaşım hazırlanamadı: ${err.message ?: "hata"}"
            }
        }
    }

    fun setMaskVinInLog(enabled: Boolean) {
        _maskVinInLog.value = enabled
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    val jsonText = resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Dosya okunamadı")
                    val backup = DataImporter.parseJsonBackup(jsonText).getOrThrow()
                    tripRepo.restoreFromBackup(backup, fuelDao)
                    Triple(backup.trips.size, backup.samples.size, backup.fillUps.size)
                }
            }
            refreshStorageStats()
            _exportMessage.value = result.fold(
                onSuccess = { (t, s, f) -> "Yedek geri yüklendi ($t yolculuk sayacı, $s ölçüm, $f dolum)." },
                onFailure = { "Geri yükleme hatası: ${it.message ?: "geçersiz dosya"}" }
            )
        }
    }

    fun cleanupOldSamples(daysToKeep: Int) {
        viewModelScope.launch {
            val result = runCatching { tripRepo.cleanupOldSamples(daysToKeep) }
            refreshStorageStats()
            _exportMessage.value = result.fold(
                onSuccess = { deleted -> "$daysToKeep günden eski $deleted ham ölçüm temizlendi (özetler korundu)." },
                onFailure = { "Temizleme hatası: ${it.message ?: "bilinmeyen hata"}" }
            )
        }
    }

    fun exportErrorLogToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val logs = logDao.getAllOnce()
                    val text = DataImporter.formatErrorLogExport(
                        logs = logs,
                        maskVin = _maskVinInLog.value,
                        knownVin = telemetry.value.vin
                    )
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(text.toByteArray(Charsets.UTF_8))
                    } ?: error("Dosya yazılamadı")
                    logs.size
                }
            }
            _exportMessage.value = result.fold(
                onSuccess = { count -> "Hata/iletişim günlüğü kaydedildi ($count kayıt)." },
                onFailure = { "Günlük dışa aktarma hatası: ${it.message ?: "bilinmeyen hata"}" }
            )
        }
    }

    fun clearErrorLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { logDao.clearAll() }
                .onSuccess { _exportMessage.value = "Hata ve iletişim günlüğü temizlendi." }
                .onFailure { _exportMessage.value = "Günlük temizlenemedi: ${it.message ?: "hata"}" }
        }
    }

    fun clearExportMessage() {
        _exportMessage.value = null
    }

    private fun maybeAutoConnectOnLaunch() {
        if (autoConnectAttempted) return
        autoConnectAttempted = true
        viewModelScope.launch {
            val saved = connectionPrefs.settings.first()
            val addr = saved.deviceAddress ?: return@launch
            val name = saved.deviceName ?: addr
            if (saved.autoConnect && _permissionStatus.value.bluetoothGranted && _isBluetoothEnabled.value) {
                val stillPaired = _pairedDevices.value.any { it.address == addr }
                if (stillPaired) {
                    obdManager.connectBluetooth(PairedDeviceInfo(name = name, address = addr))
                }
            }
        }
    }

    fun refreshBluetoothDevices() {
        val ctx = getApplication<Application>().applicationContext
        _permissionStatus.value = PermissionHelper.checkStatus(ctx)
        val adapter = BluetoothSppTransport.getBluetoothAdapter(ctx)
        _isBluetoothEnabled.value = adapter?.isEnabled == true
        _pairedDevices.value = BluetoothSppTransport.getPairedDevices(ctx)
    }

    fun connectToBluetoothDevice(device: PairedDeviceInfo) {
        viewModelScope.launch {
            connectionPrefs.saveSelectedDevice(device.address, device.name)
        }
        obdManager.connectBluetooth(device)
    }

    fun startSimulator() {
        obdManager.startSimulator()
    }

    fun disconnectObd() {
        _simIgnitionOnly.value = false
        obdManager.disconnect()
        if (recordingServiceActive) {
            ObdRecordingService.stop(getApplication())
            recordingServiceActive = false
        }
    }

    fun setAutoConnect(enabled: Boolean) {
        viewModelScope.launch { connectionPrefs.setAutoConnect(enabled) }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
        if (tab == AppTab.HISTORY) refreshStorageStats()
    }

    fun refreshPermissions() {
        refreshBluetoothDevices()
    }

    fun setCardOpacity(value: Float) {
        viewModelScope.launch { appearanceRepo.setCardOpacity(value) }
    }

    fun setBarOpacity(value: Float) {
        viewModelScope.launch { appearanceRepo.setBarOpacity(value) }
    }

    fun setBackgroundDim(value: Float) {
        viewModelScope.launch { appearanceRepo.setBackgroundDim(value) }
    }

    fun setNightMode(enabled: Boolean) {
        viewModelScope.launch { appearanceRepo.setNightMode(enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { appearanceRepo.setKeepScreenOn(enabled) }
    }

    fun saveBackgroundPhoto(uri: Uri) {
        _photoError.value = false
        viewModelScope.launch {
            val result = appearanceRepo.saveBackgroundPhoto(uri)
            if (result.isFailure) {
                _photoError.value = true
            }
        }
    }

    fun clearBackgroundPhoto() {
        _photoError.value = false
        viewModelScope.launch { appearanceRepo.clearBackgroundPhoto() }
    }

    fun resetAppearance() {
        _photoError.value = false
        viewModelScope.launch { appearanceRepo.resetAppearance() }
    }

    override fun onCleared() {
        obdManager.disconnect()
        ObdRecordingService.stop(getApplication())
        super.onCleared()
    }
}
