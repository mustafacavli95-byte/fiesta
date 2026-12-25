package com.example.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Build
import com.example.settings.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Classic Bluetooth (RFCOMM / SPP) transport for ELM327 adapters.
 */
class BluetoothSppTransport(
    private val context: Context,
    private val deviceAddress: String,
    override val displayName: String
) : ObdTransport {

    override val isSimulated: Boolean = false

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null

    override val isConnected: Boolean
        get() = socket?.isConnected == true

    @SuppressLint("MissingPermission")
    override suspend fun connect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!PermissionHelper.checkStatus(context).bluetoothGranted) {
                error("Bluetooth izni verilmedi.")
            }
            val adapter = getBluetoothAdapter(context)
                ?: error("Bu cihazda Bluetooth donanımı bulunamadı.")
            if (!adapter.isEnabled) {
                error("Bluetooth kapalı. Lütfen telefonun Bluetooth ayarını aç.")
            }
            val device: BluetoothDevice = adapter.getRemoteDevice(deviceAddress)
            // Cancel discovery so SPP handshake stays reliable on MIUI / clone adapters
            runCatching { adapter.cancelDiscovery() }

            val newSocket = try {
                device.createRfcommSocketToServiceRecord(SPP_UUID)
            } catch (e: IOException) {
                device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
            }

            try {
                newSocket.connect()
            } catch (firstFailure: IOException) {
                runCatching { newSocket.close() }
                // Fallback to insecure RFCOMM (common fix for cheap ELM327 clones)
                val insecure = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
                insecure.connect()
                socket = insecure
                inputStream = insecure.inputStream
                outputStream = insecure.outputStream
                return@runCatching
            }

            socket = newSocket
            inputStream = newSocket.inputStream
            outputStream = newSocket.outputStream
        }
    }

    override suspend fun sendCommand(command: String, timeoutMs: Long): ObdResponse =
        withContext(Dispatchers.IO) {
            val out = outputStream ?: return@withContext ObdResponse.Failure(
                ObdErrorType.DISCONNECTED,
                ""
            )
            val inp = inputStream ?: return@withContext ObdResponse.Failure(
                ObdErrorType.DISCONNECTED,
                ""
            )

            try {
                // Drain stale bytes if any remain from a slow clone adapter
                while (inp.available() > 0) {
                    inp.read()
                }
                val payload = (command.trim() + "\r").toByteArray(Charsets.US_ASCII)
                out.write(payload)
                out.flush()

                val buffer = StringBuilder()
                val temp = ByteArray(128)
                val deadline = System.currentTimeMillis() + timeoutMs

                while (System.currentTimeMillis() < deadline) {
                    val available = inp.available()
                    if (available > 0) {
                        val readCount = inp.read(temp, 0, minOf(available, temp.size))
                        if (readCount == -1) {
                            return@withContext ObdResponse.Failure(
                                ObdErrorType.DISCONNECTED,
                                buffer.toString()
                            )
                        }
                        val chunk = String(temp, 0, readCount, Charsets.US_ASCII)
                        buffer.append(chunk)
                        if (buffer.indexOf('>') >= 0) {
                            val raw = buffer.substring(0, buffer.indexOf('>'))
                            return@withContext ObdParser.classifyResponse(raw)
                        }
                    } else {
                        delay(15L)
                    }
                }
                ObdResponse.Failure(ObdErrorType.TIMEOUT, buffer.toString())
            } catch (e: IOException) {
                ObdResponse.Failure(ObdErrorType.DISCONNECTED, e.message.orEmpty())
            }
        }

    override suspend fun disconnect() = withContext(Dispatchers.IO) {
        runCatching { inputStream?.close() }
        runCatching { outputStream?.close() }
        runCatching { socket?.close() }
        inputStream = null
        outputStream = null
        socket = null
    }

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        fun getBluetoothAdapter(context: Context): BluetoothAdapter? {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                manager?.adapter
            } else {
                @Suppress("DEPRECATION")
                BluetoothAdapter.getDefaultAdapter()
            }
        }

        @SuppressLint("MissingPermission")
        fun getPairedDevices(context: Context): List<PairedDeviceInfo> {
            if (!PermissionHelper.checkStatus(context).bluetoothGranted) return emptyList()
            val adapter = getBluetoothAdapter(context) ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()
            return adapter.bondedDevices
                .orEmpty()
                .map { PairedDeviceInfo(name = it.name ?: "Bilinmeyen cihaz", address = it.address) }
                .sortedBy { it.name.lowercase() }
        }
    }
}
