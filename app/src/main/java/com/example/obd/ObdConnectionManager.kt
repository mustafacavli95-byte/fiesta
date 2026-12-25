package com.example.obd

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Manages active OBD transport, sequential command queue (> prompt via Mutex),
 * ELM327 init (ATZ..ATDPN), supported PID scan (0100/0120/0140/0160), VIN (0902),
 * priority polling (fast/medium/slow) querying ONLY supported PIDs,
 * and exponential backoff auto-reconnect.
 */
class ObdConnectionManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onProtocolDetected: suspend (ObdProtocolInfo) -> Unit,
    private val onLogEvent: (command: String, response: String, errorType: String?, isSimulated: Boolean) -> Unit = { _, _, _, _ -> }
) {

    private val commandMutex = Mutex()
    private var activeTransport: ObdTransport? = null
    private var sessionJob: Job? = null
    private var manualDisconnect = false

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _telemetry = MutableStateFlow(LiveTelemetry())
    val telemetry: StateFlow<LiveTelemetry> = _telemetry.asStateFlow()

    fun connectBluetooth(device: PairedDeviceInfo) {
        manualDisconnect = false
        startSession(
            targetName = device.name,
            isSimulated = false,
            factory = { BluetoothSppTransport(context, device.address, device.name) }
        )
    }

    fun startSimulator() {
        manualDisconnect = false
        startSession(
            targetName = "ELM327 Deneme Modu",
            isSimulated = true,
            factory = { SimulatorObdTransport() }
        )
    }

    fun disconnect() {
        manualDisconnect = true
        sessionJob?.cancel()
        sessionJob = null
        scope.launch {
            commandMutex.withLock {
                activeTransport?.disconnect()
                activeTransport = null
            }
            _connectionState.value = ConnectionState.Disconnected
            _telemetry.value = LiveTelemetry()
        }
    }

    fun setSimulatorIgnitionOnly(enabled: Boolean) {
        val transport = activeTransport
        if (transport is SimulatorObdTransport) {
            transport.setIgnitionOnlyMode(enabled)
        }
    }

    /**
     * Executes a single validated read-only Mode 01/09/22 query over the Mutex-guarded queue.
     * Blocks any write/clear/security/AT commands before touching the transport.
     */
    suspend fun probeReadOnlyCommand(
        rawCommand: String,
        timeoutMs: Long = 2_500L
    ): Result<Pair<CommandValidationResult.Valid, ObdResponse>> {
        val validation = CustomPidValidator.validateReadOnlyCommand(rawCommand)
        if (validation is CommandValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.reasonTr))
        }
        val valid = validation as CommandValidationResult.Valid
        val transport = activeTransport
            ?: return Result.failure(IllegalStateException("Önce adaptöre veya simülatöre bağlan."))
        if (!transport.isConnected) {
            return Result.failure(IllegalStateException("Adaptör bağlantısı aktif değil."))
        }
        val response = sendQueued(transport, valid.normalizedCommand, timeoutMs)
        return Result.success(valid to response)
    }

    suspend fun scanDtcs(): Result<ParsedDtcBatch> {
        val transport = activeTransport
            ?: return Result.failure(IllegalStateException("Adaptöre bağlı değil"))
        if (!transport.isConnected) {
            return Result.failure(IllegalStateException("Adaptör bağlantısı aktif değil"))
        }

        val resp03 = sendQueued(transport, "03", timeoutMs = 4_000L)
        val resp07 = sendQueued(transport, "07", timeoutMs = 4_000L)
        val resp0A = sendQueued(transport, "0A", timeoutMs = 4_000L)

        val responses = listOf(resp03, resp07, resp0A)
        val allDisconnected = responses.all {
            it is ObdResponse.Failure && it.type == ObdErrorType.DISCONNECTED
        }
        if (allDisconnected) {
            return Result.failure(IllegalStateException("Bağlantı koptu"))
        }
        val anyUsable = responses.any {
            it is ObdResponse.Success || (it is ObdResponse.Failure && it.type == ObdErrorType.NO_DATA)
        }
        if (!anyUsable) {
            val firstErr = responses.filterIsInstance<ObdResponse.Failure>().firstOrNull()?.type?.labelTr
                ?: "Yanıt alınamadı"
            return Result.failure(IllegalStateException(firstErr))
        }

        val stored = DtcCatalog.parseDtcResponse("43", resp03)
        val pending = DtcCatalog.parseDtcResponse("47", resp07)
        val permanent = DtcCatalog.parseDtcResponse("4A", resp0A)

        val freezeSummary = if (stored.isNotEmpty()) {
            readFreezeFrameSummary(transport)
        } else {
            null
        }

        return Result.success(
            ParsedDtcBatch(
                storedCodes = stored,
                pendingCodes = pending,
                permanentCodes = permanent,
                freezeFrameSummary = freezeSummary
            )
        )
    }

    private suspend fun readFreezeFrameSummary(transport: ObdTransport): String? {
        val parts = mutableListOf<String>()

        DtcCatalog.parseFreezeFrameByte("0C", sendQueued(transport, "020C", 2_500L), 2)?.let { (a, b) ->
            val rpm = ((a * 256) + b) / 4
            parts.add("$rpm dev/dk")
        }
        DtcCatalog.parseFreezeFrameByte("0D", sendQueued(transport, "020D", 2_500L), 1)?.let { (a) ->
            parts.add("$a km/sa")
        }
        DtcCatalog.parseFreezeFrameByte("04", sendQueued(transport, "0204", 2_500L), 1)?.let { (a) ->
            parts.add("Motor yükü %${(a * 100) / 255}")
        }
        DtcCatalog.parseFreezeFrameByte("05", sendQueued(transport, "0205", 2_500L), 1)?.let { (a) ->
            parts.add("Soğutma suyu ${a - 40}°C")
        }
        DtcCatalog.parseFreezeFrameByte("0B", sendQueued(transport, "020B", 2_500L), 1)?.let { (a) ->
            parts.add("Manifold basıncı $a kPa")
        }
        DtcCatalog.parseFreezeFrameByte("0F", sendQueued(transport, "020F", 2_500L), 1)?.let { (a) ->
            parts.add("Emme havası ${a - 40}°C")
        }
        DtcCatalog.parseFreezeFrameByte("10", sendQueued(transport, "0210", 2_500L), 2)?.let { (a, b) ->
            val maf = ((a * 256) + b) / 100f
            parts.add("Hava akışı %.1f g/sn".format(maf))
        }

        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    suspend fun clearDtcs(): Boolean {
        val transport = activeTransport ?: return false
        if (!transport.isConnected) return false
        val resp = sendQueued(transport, "04", timeoutMs = 5_000L)
        return resp is ObdResponse.Success &&
            resp.cleaned.replace(" ", "").uppercase().contains("44")
    }

    private fun startSession(
        targetName: String,
        isSimulated: Boolean,
        factory: () -> ObdTransport
    ) {
        sessionJob?.cancel()
        sessionJob = scope.launch {
            var attempt = 0
            while (isActive && !manualDisconnect) {
                attempt += 1
                _connectionState.value = ConnectionState.Connecting(targetName, isSimulated)
                val transport = factory()

                commandMutex.withLock {
                    activeTransport?.disconnect()
                    activeTransport = transport
                }

                val connectResult = transport.connect()
                if (connectResult.isFailure) {
                    val reason = connectResult.exceptionOrNull()?.message ?: "Bağlantı kurulamadı"
                    if (isSimulated || manualDisconnect) {
                        _connectionState.value = ConnectionState.Error(reason, ObdErrorType.DISCONNECTED)
                        _telemetry.value = LiveTelemetry()
                        return@launch
                    }
                    val waitSec = backoffSeconds(attempt)
                    _connectionState.value = ConnectionState.Reconnecting(attempt, waitSec, reason)
                    _telemetry.value = LiveTelemetry(lastError = ObdErrorType.DISCONNECTED)
                    delay(waitSec * 1_000L)
                    continue
                }

                attempt = 0

                val initResult = runInitSequence(transport, targetName, isSimulated)
                if (initResult == null) {
                    commandMutex.withLock {
                        transport.disconnect()
                        if (activeTransport === transport) activeTransport = null
                    }
                    if (isSimulated || manualDisconnect) return@launch
                    val waitSec = backoffSeconds(attempt + 1)
                    _connectionState.value = ConnectionState.Reconnecting(
                        attempt + 1,
                        waitSec,
                        "Adaptör başlatılamadı"
                    )
                    delay(waitSec * 1_000L)
                    continue
                }

                // Scan supported Mode 01 PIDs and read VIN once before entering live loop
                _connectionState.value = ConnectionState.Initializing(
                    "Desteklenen sensörler taranıyor...",
                    isSimulated
                )
                val supportedPids = scanSupportedPids(transport)
                val vinResp = sendQueued(transport, "0902", timeoutMs = 4_000L)
                val vin = ObdPidCatalog.parseVin(vinResp)

                _telemetry.value = LiveTelemetry(
                    isSimulated = isSimulated,
                    pidScanCompleted = true,
                    supportedPids = supportedPids,
                    vin = vin
                )
                _connectionState.value = initResult

                val dropped = runPriorityPollingLoop(transport, supportedPids, isSimulated)
                commandMutex.withLock {
                    transport.disconnect()
                    if (activeTransport === transport) activeTransport = null
                }

                if (!dropped || isSimulated || manualDisconnect) {
                    _connectionState.value = ConnectionState.Disconnected
                    _telemetry.value = LiveTelemetry()
                    return@launch
                }

                val waitSec = backoffSeconds(1)
                _connectionState.value = ConnectionState.Reconnecting(
                    attempt = 1,
                    nextRetrySeconds = waitSec,
                    reason = "Bağlantı koptu, yeniden deneniyor"
                )
                delay(waitSec * 1_000L)
            }
        }
    }

    private suspend fun runInitSequence(
        transport: ObdTransport,
        targetName: String,
        isSimulated: Boolean
    ): ConnectionState.Connected? {
        var adapterVersion: String? = null
        var protocolInfo: ObdProtocolInfo? = null

        val steps = listOf(
            "ATZ" to "Adaptör sıfırlanıyor…",
            "ATE0" to "Komut yankısı kapatılıyor…",
            "ATL0" to "Satır düzeni ayarlanıyor…",
            "ATS0" to "Yanıt boşlukları sadeleştiriliyor…",
            "ATH0" to "Mesaj başlıkları gizleniyor…",
            "ATSP0" to "İletişim protokolü otomatik seçiliyor…",
            "ATDPN" to "İletişim protokolü okunuyor…"
        )

        for ((cmd, label) in steps) {
            _connectionState.value = ConnectionState.Initializing(label, isSimulated)
            val timeout = if (cmd == "ATZ" || cmd == "ATSP0") 4_500L else 2_500L
            val response = sendQueued(transport, cmd, timeout)

            if (response is ObdResponse.Failure && response.type == ObdErrorType.DISCONNECTED) {
                return null
            }

            when (cmd) {
                "ATZ" -> {
                    if (response is ObdResponse.Success) {
                        adapterVersion = response.cleaned.take(40).ifBlank { null }
                    }
                    delay(if (isSimulated) 30L else 350L)
                }
                "ATDPN" -> {
                    protocolInfo = ObdParser.parseProtocol(response)
                    if (protocolInfo != null) {
                        onProtocolDetected(protocolInfo)
                    }
                }
                else -> Unit
            }
        }

        return ConnectionState.Connected(
            deviceName = targetName,
            isSimulated = isSimulated,
            adapterVersion = adapterVersion,
            protocol = protocolInfo
        )
    }

    /**
     * Queries 0100, and follows bit 0 chaining (0120, 0140, 0160) to build the exact
     * supported Mode 01 PID set reported by this vehicle's ECU.
     */
    private suspend fun scanSupportedPids(transport: ObdTransport): Set<String> {
        val supported = linkedSetOf<String>()
        val blocks = listOf("00", "20", "40", "60")
        for (block in blocks) {
            val resp = sendQueued(transport, "01$block", timeoutMs = 3_500L)
            val found = ObdPidCatalog.parseSupportedPids(block, resp)
            supported.addAll(found)
            val nextBlock = when (block) {
                "00" -> "20"
                "20" -> "40"
                "40" -> "60"
                else -> null
            }
            if (nextBlock == null || !found.contains(nextBlock)) {
                break
            }
        }
        return supported
    }

    /**
     * Priority polling scheduler:
     * - FAST (every cycle): 010C (RPM), 010D (Speed)
     * - MEDIUM (every 3 cycles): 0104, 010B, 0110, 0111, 0122/0123, 012C, 012D, 0149
     * - SLOW (every 8 cycles): 0105, 010F, 011F, 0121, 012F, 0133, 0146, 015C, 015E, ATRV
     * Queries strictly ONLY PIDs confirmed in [supportedPids] (plus ATRV adapter command).
     */
    private suspend fun runPriorityPollingLoop(
        transport: ObdTransport,
        supportedPids: Set<String>,
        isSimulated: Boolean
    ): Boolean {
        var cycle = 0
        var consecutiveHardFailures = 0

        try {
            while (scope.isActive && !manualDisconnect) {
                val loopStart = System.currentTimeMillis()
                var current = _telemetry.value
                var loopError: ObdErrorType? = null
                var gotAnyValue = false

                suspend fun queryIfSupported(
                    pid: String,
                    cmd: String = "01$pid",
                    onValue: (ObdResponse) -> Unit
                ): Boolean {
                    if (pid != "ATRV" && !supportedPids.contains(pid)) return false
                    val resp = sendQueued(transport, cmd, timeoutMs = 2_000L)
                    if (resp is ObdResponse.Failure) {
                        if (resp.type == ObdErrorType.DISCONNECTED) {
                            _telemetry.value = current.copy(lastError = ObdErrorType.DISCONNECTED)
                            return true // signal disconnect
                        }
                        loopError = resp.type
                    } else {
                        gotAnyValue = true
                        onValue(resp)
                    }
                    return false
                }

                // --- FAST ---
                if (queryIfSupported("0C") { r ->
                        ObdParser.parseRpm(r)?.let { current = current.copy(rpm = it) }
                    }
                ) return true
                if (queryIfSupported("0D") { r ->
                        ObdParser.parseSpeedKmh(r)?.let { current = current.copy(speedKmh = it) }
                    }
                ) return true

                // --- MEDIUM ---
                if (cycle % 3 == 0) {
                    if (queryIfSupported("04") { r ->
                            ObdPidCatalog.parseEngineLoadPct(r)?.let { current = current.copy(engineLoadPct = it) }
                        }
                    ) return true
                    if (queryIfSupported("0B") { r ->
                            ObdPidCatalog.parseMapKpa(r)?.let { current = current.copy(mapKpa = it) }
                        }
                    ) return true
                    if (queryIfSupported("10") { r ->
                            ObdPidCatalog.parseMafGps(r)?.let { current = current.copy(mafGps = it) }
                        }
                    ) return true
                    if (queryIfSupported("11") { r ->
                            ObdPidCatalog.parseThrottlePct(r)?.let { current = current.copy(throttlePct = it) }
                        }
                    ) return true
                    if (queryIfSupported("49") { r ->
                            ObdPidCatalog.parsePedalPct(r)?.let { current = current.copy(pedalPct = it) }
                        }
                    ) return true
                    if (supportedPids.contains("23")) {
                        if (queryIfSupported("23") { r ->
                                ObdPidCatalog.parseFuelRailGaugeBar(r)?.let {
                                    current = current.copy(fuelRailBar = it, fuelRailSourcePid = "0123")
                                }
                            }
                        ) return true
                    } else if (supportedPids.contains("22")) {
                        if (queryIfSupported("22") { r ->
                                ObdPidCatalog.parseFuelRailRelBar(r)?.let {
                                    current = current.copy(fuelRailBar = it, fuelRailSourcePid = "0122")
                                }
                            }
                        ) return true
                    }
                    if (queryIfSupported("2C") { r ->
                            ObdPidCatalog.parseEgrCommandedPct(r)?.let { current = current.copy(egrCommandedPct = it) }
                        }
                    ) return true
                    if (queryIfSupported("2D") { r ->
                            ObdPidCatalog.parseEgrErrorPct(r)?.let { current = current.copy(egrErrorPct = it) }
                        }
                    ) return true
                }

                // --- SLOW ---
                if (cycle % 8 == 0) {
                    if (queryIfSupported("05") { r ->
                            ObdPidCatalog.parseCoolantTempC(r)?.let { current = current.copy(coolantTempC = it) }
                        }
                    ) return true
                    if (queryIfSupported("0F") { r ->
                            ObdPidCatalog.parseIntakeAirTempC(r)?.let { current = current.copy(intakeAirTempC = it) }
                        }
                    ) return true
                    if (queryIfSupported("33") { r ->
                            ObdPidCatalog.parseBarometricKpa(r)?.let { current = current.copy(barometricKpa = it) }
                        }
                    ) return true
                    if (queryIfSupported("46") { r ->
                            ObdPidCatalog.parseAmbientTempC(r)?.let { current = current.copy(ambientTempC = it) }
                        }
                    ) return true
                    if (queryIfSupported("5C") { r ->
                            ObdPidCatalog.parseOilTempC(r)?.let { current = current.copy(oilTempC = it) }
                        }
                    ) return true
                    if (queryIfSupported("5E") { r ->
                            ObdPidCatalog.parseFuelRateLph(r)?.let { current = current.copy(fuelRateLph = it) }
                        }
                    ) return true
                    if (queryIfSupported("2F") { r ->
                            ObdPidCatalog.parseFuelLevelPct(r)?.let { current = current.copy(fuelLevelPct = it) }
                        }
                    ) return true
                    if (queryIfSupported("1F") { r ->
                            ObdPidCatalog.parseRunTimeSec(r)?.let { current = current.copy(engineRunTimeSec = it) }
                        }
                    ) return true
                    if (queryIfSupported("21") { r ->
                            ObdPidCatalog.parseDistanceWithMilKm(r)?.let { current = current.copy(distanceWithMilKm = it) }
                        }
                    ) return true
                    if (queryIfSupported("ATRV", cmd = "ATRV") { r ->
                            ObdPidCatalog.parseBatteryVoltage(r)?.let { current = current.copy(batteryVoltageV = it) }
                        }
                    ) return true
                }

                if (!gotAnyValue && loopError != null) {
                    consecutiveHardFailures += 1
                    if (!isSimulated && consecutiveHardFailures >= 6) {
                        _telemetry.value = current.copy(lastError = loopError)
                        return true
                    }
                } else {
                    consecutiveHardFailures = 0
                }

                val latency = System.currentTimeMillis() - loopStart
                _telemetry.value = current.copy(
                    isSimulated = isSimulated,
                    lastError = loopError,
                    lastCommandLatencyMs = latency
                )

                cycle += 1
                delay(if (isSimulated) 140L else 110L)
            }
            return false
        } catch (ce: CancellationException) {
            throw ce
        }
    }

    private suspend fun sendQueued(
        transport: ObdTransport,
        command: String,
        timeoutMs: Long
    ): ObdResponse = commandMutex.withLock {
        val resp = transport.sendCommand(command, timeoutMs)
        val shouldLog = resp is ObdResponse.Failure ||
            command.startsWith("AT") ||
            command == "03" || command == "04" || command == "07" || command == "0A" ||
            command.startsWith("09") || command.startsWith("02") || command.startsWith("22")
        if (shouldLog) {
            when (resp) {
                is ObdResponse.Success -> onLogEvent(command, resp.cleaned.take(120), null, transport.isSimulated)
                is ObdResponse.Failure -> onLogEvent(command, resp.raw.take(120), resp.type.name, transport.isSimulated)
            }
        }
        resp
    }

    private fun backoffSeconds(attempt: Int): Int = when {
        attempt <= 1 -> 2
        attempt == 2 -> 4
        attempt == 3 -> 8
        attempt == 4 -> 15
        else -> 30
    }
}
