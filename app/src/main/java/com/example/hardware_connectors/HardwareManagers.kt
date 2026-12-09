package com.example.hardware_connectors

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.core.AppLogger
import com.example.security.InputValidator
import com.example.security.LocalCryptoManager
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class DiscoveredHardwareDevice(
    val id: String,
    val name: String,
    val transport: String, // USB OTG, Bluetooth, LAN TCP/IP
    val vendorOrMac: String,
    val category: String,
    val protocolHint: String,
    val hasPermission: Boolean,
    val isConnected: Boolean = false
)

data class InstrumentCommandResult(
    val success: Boolean,
    val rawResponse: String,
    val errorNote: String? = null
)

object UsbRfConnector {
    const val ACTION_USB_PERMISSION = "com.aistudio.zyantennalab.USB_PERMISSION"

    fun scanUsbDevices(context: Context): List<DiscoveredHardwareDevice> {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return emptyList()
        return usbManager.deviceList.values.map { dev ->
            val knownProfile = identifyUsbVendor(dev.vendorId, dev.productId, dev.productName)
            DiscoveredHardwareDevice(
                id = "usb_${dev.deviceId}",
                name = dev.productName ?: knownProfile.first,
                transport = "USB OTG",
                vendorOrMac = "VID:${dev.vendorId.toString(16)} PID:${dev.productId.toString(16)}",
                category = knownProfile.second,
                protocolHint = knownProfile.third,
                hasPermission = usbManager.hasPermission(dev),
                isConnected = usbManager.hasPermission(dev)
            )
        }
    }

    fun requestUsbPermission(context: Context, deviceId: Int) {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return
        val device = usbManager.deviceList.values.firstOrNull { it.deviceId == deviceId } ?: return
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pi = PendingIntent.getBroadcast(context, 0, Intent(ACTION_USB_PERMISSION), flags)
        usbManager.requestPermission(device, pi)
    }

    /** Sends an ASCII command over USB CDC-ACM bulk endpoint when device & permission are active */
    suspend fun sendCdcCommand(
        context: Context,
        deviceId: Int,
        command: String
    ): InstrumentCommandResult = withContext(Dispatchers.IO) {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            ?: return@withContext InstrumentCommandResult(false, "", "UsbManager no disponible")
        val device: UsbDevice = usbManager.deviceList.values.firstOrNull { it.deviceId == deviceId }
            ?: return@withContext InstrumentCommandResult(false, "", "Dispositivo USB desconectado")
        if (!usbManager.hasPermission(device)) {
            return@withContext InstrumentCommandResult(false, "", "Permiso USB pendiente")
        }

        val conn = usbManager.openDevice(device)
            ?: return@withContext InstrumentCommandResult(false, "", "No se pudo abrir interfaz USB")
        try {
            var dataIface = (0 until device.interfaceCount).map { device.getInterface(it) }
                .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_CDC_DATA }
                ?: device.getInterface(0)
            if (!conn.claimInterface(dataIface, true)) {
                return@withContext InstrumentCommandResult(false, "", "No se pudo reclamar interfaz CDC")
            }
            val outEp = (0 until dataIface.endpointCount).map { dataIface.getEndpoint(it) }
                .firstOrNull { it.direction == UsbConstants.USB_DIR_OUT && it.type == UsbConstants.USB_ENDPOINT_XFER_BULK }
            val inEp = (0 until dataIface.endpointCount).map { dataIface.getEndpoint(it) }
                .firstOrNull { it.direction == UsbConstants.USB_DIR_IN && it.type == UsbConstants.USB_ENDPOINT_XFER_BULK }
            if (outEp == null || inEp == null) {
                return@withContext InstrumentCommandResult(false, "", "Endpoints CDC Bulk no encontrados")
            }
            val tx = (command.trim() + "\r\n").toByteArray(StandardCharsets.US_ASCII)
            conn.bulkTransfer(outEp, tx, tx.size, 1500)
            val rxBuf = ByteArray(1024)
            val read = conn.bulkTransfer(inEp, rxBuf, rxBuf.size, 1500)
            val resp = if (read > 0) String(rxBuf, 0, read, StandardCharsets.US_ASCII) else ""
            InstrumentCommandResult(true, resp.trim())
        } catch (e: Exception) {
            AppLogger.error("UsbRfConnector", "USB CDC error: ${e.message}")
            InstrumentCommandResult(false, "", e.message)
        } finally {
            conn.close()
        }
    }

    private fun identifyUsbVendor(vid: Int, pid: Int, productName: String?): Triple<String, String, String> {
        return when (vid) {
            0x0483 -> Triple(productName ?: "NanoVNA / TinySA (STM32 CDC)", "VNA / Analizador RF", "CDC-ACM 115200 bps ASCII ('info', 'scan')")
            0x0403 -> Triple(productName ?: "Adaptador Serial FTDI", "Serial RF / Controlador", "UART 9600–115200 bps")
            0x10C4 -> Triple(productName ?: "Adaptador CP210x", "Serial / Módem / RigExpert", "UART 115200 bps")
            0x1A86 -> Triple(productName ?: "Adaptador CH340", "Serial USB-TTL", "UART 115200 bps")
            0x2C7C, 0x1199 -> Triple(productName ?: "Módem Celular 4G/5G", "Módem USB LTE/5G", "AT Commands (AT+CSQ, AT+QENG=\"servingcell\")")
            else -> Triple(productName ?: "Dispositivo USB Genérico", "Periférico USB Host", "Protocolo pendiente de perfil")
        }
    }
}

object BluetoothRfConnector {

    fun hasBluetoothPermissions(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun listPairedDevices(context: Context): List<DiscoveredHardwareDevice> {
        if (!hasBluetoothPermissions(context)) return emptyList()
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
        val adapter = bm.adapter ?: return emptyList()
        return try {
            adapter.bondedDevices.orEmpty().map { dev ->
                DiscoveredHardwareDevice(
                    id = "bt_${dev.address}",
                    name = dev.name ?: "Dispositivo Bluetooth",
                    transport = if (dev.type == android.bluetooth.BluetoothDevice.DEVICE_TYPE_LE) "Bluetooth LE" else "Bluetooth Clásico",
                    vendorOrMac = dev.address,
                    category = "Instrumento / Adaptador BT",
                    protocolHint = "RFCOMM SPP / GATT Serial",
                    hasPermission = true,
                    isConnected = false
                )
            }
        } catch (e: Exception) {
            AppLogger.warn("BluetoothRfConnector", "Error listando BT: ${e.message}")
            emptyList()
        }
    }
}

/**
 * Local LAN TCP/IP client for ZY ANTENNA LAB DESKTOP (Windows) and local SCPI instruments.
 * Strictly local network only (no Internet/cloud endpoints).
 */
object LocalLanClient {

    suspend fun pingDesktopAgent(
        host: String,
        port: Int,
        sharedPassphrase: String
    ): InstrumentCommandResult = withContext(Dispatchers.IO) {
        if (!InputValidator.validateLanHost(host) || !InputValidator.validatePort(port)) {
            return@withContext InstrumentCommandResult(false, "", "Host o puerto LAN inválido")
        }
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(host.trim(), port), 2000)
            socket.soTimeout = 2500
            val payload = JSONObject().apply {
                put("cmd", "PING")
                put("client", "ZY_ANTENNA_LAB_ANDROID")
                put("ts", System.currentTimeMillis())
            }.toString()
            val wire = if (sharedPassphrase.isNotBlank()) {
                val enc = LocalCryptoManager.encrypt(payload.toByteArray(StandardCharsets.UTF_8), sharedPassphrase)
                "ENC:" + android.util.Base64.encodeToString(enc, android.util.Base64.NO_WRAP)
            } else {
                payload
            }
            val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
            writer.write(wire + "\n")
            writer.flush()
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
            val reply = reader.readLine() ?: ""
            InstrumentCommandResult(true, reply)
        } catch (e: Exception) {
            InstrumentCommandResult(false, "", "Agente Windows no alcanzable en $host:$port (${e.message})")
        } finally {
            runCatching { socket.close() }
        }
    }

    suspend fun sendNec2JobToDesktop(
        host: String,
        port: Int,
        nec2Deck: String,
        sharedPassphrase: String
    ): InstrumentCommandResult = withContext(Dispatchers.IO) {
        if (!InputValidator.validateLanHost(host) || !InputValidator.validatePort(port)) {
            return@withContext InstrumentCommandResult(false, "", "Host o puerto LAN inválido")
        }
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(host.trim(), port), 2500)
            socket.soTimeout = 5000
            val payload = JSONObject().apply {
                put("cmd", "RUN_NEC2")
                put("deck", nec2Deck)
                put("ts", System.currentTimeMillis())
            }.toString()
            val wire = if (sharedPassphrase.isNotBlank()) {
                val enc = LocalCryptoManager.encrypt(payload.toByteArray(StandardCharsets.UTF_8), sharedPassphrase)
                "ENC:" + android.util.Base64.encodeToString(enc, android.util.Base64.NO_WRAP)
            } else payload
            val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
            writer.write(wire + "\n")
            writer.flush()
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
            val reply = reader.readLine() ?: ""
            InstrumentCommandResult(true, reply)
        } catch (e: Exception) {
            InstrumentCommandResult(false, "", "Error enviando simulación a $host:$port: ${e.message}")
        } finally {
            runCatching { socket.close() }
        }
    }
}
