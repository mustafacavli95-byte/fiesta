package com.example.obd

/**
 * Abstract OBD-II transport contract.
 * Classic Bluetooth (SPP) and Simulator are implemented in Stage 2.
 * Future transports (BLE, Wi-Fi TCP) implement this same interface without
 * modifying the protocol or UI layers.
 */
interface ObdTransport {
    val displayName: String
    val isSimulated: Boolean
    val isConnected: Boolean

    suspend fun connect(): Result<Unit>

    /**
     * Sends a single AT or OBD command (without trailing CR) and waits for the '>' prompt
     * or returns a typed [ObdResponse.Failure] on timeout/error.
     */
    suspend fun sendCommand(command: String, timeoutMs: Long = 2_500L): ObdResponse

    suspend fun disconnect()
}
