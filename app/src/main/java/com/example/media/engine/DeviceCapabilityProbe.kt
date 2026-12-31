package com.example.media.engine

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import com.example.domain.model.DeviceCapabilities
import com.example.domain.model.VideoResolutionPreset

class DeviceCapabilityProbe(private val context: Context) {

    fun probe(): DeviceCapabilities {
        val pm = context.packageManager
        val hasCamera = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        val hasFront = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)
        val hasBack = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA)
        val hasMic = pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)

        val encoderProbe = probeVideoEncoders()
        val statFs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val availableBytes = statFs?.availableBytes ?: 0L
        val totalBytes = statFs?.totalBytes ?: 0L

        val batteryManager = context.getSystemService(BatteryManager::class.java)
        val batteryPct = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.coerceIn(0, 100) ?: -1

        val (thermalLabel, isThermalWarn) = probeThermalStatus()
        val headsetConnected = probeHeadsetConnected()

        return DeviceCapabilities(
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            apiLevel = Build.VERSION.SDK_INT,
            hasCamera = hasCamera,
            hasFrontCamera = hasFront,
            hasBackCamera = hasBack,
            hasMicrophone = hasMic,
            supportsSystemAudioCapture = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
            supportsHardwareH264 = encoderProbe.hasHardwareH264,
            supportsHardwareHevc = encoderProbe.hasHardwareHevc,
            supportedResolutions = encoderProbe.resolutions,
            supportedFps = encoderProbe.fpsOptions,
            encoderName = encoderProbe.primaryEncoderName,
            availableStorageBytes = availableBytes,
            totalStorageBytes = totalBytes,
            batteryPercent = batteryPct,
            thermalStatusLabel = thermalLabel,
            isThermalWarning = isThermalWarn,
            isHeadsetConnected = headsetConnected,
        )
    }

    private data class EncoderInfo(
        val hasHardwareH264: Boolean,
        val hasHardwareHevc: Boolean,
        val primaryEncoderName: String,
        val resolutions: List<VideoResolutionPreset>,
        val fpsOptions: List<Int>,
    )

    private fun probeVideoEncoders(): EncoderInfo {
        val list = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos }
            .getOrDefault(emptyArray())
        var hwH264Name: String? = null
        var swH264Name: String? = null
        var hasHwHevc = false
        var supports1080 = false
        var supports1440 = false
        var supports60 = false

        for (info in list) {
            if (!info.isEncoder) continue
            val isHardware = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated
            } else {
                !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                    !info.name.startsWith("c2.android.", ignoreCase = true)
            }
            for (type in info.supportedTypes) {
                if (type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true)) {
                    if (isHardware && hwH264Name == null) hwH264Name = info.name
                    if (!isHardware && swH264Name == null) swH264Name = info.name
                    runCatching {
                        val caps = info.getCapabilitiesForType(type).videoCapabilities
                        if (caps != null) {
                            if (caps.isSizeSupported(1920, 1080)) {
                                supports1080 = true
                                val fpsRange = caps.getSupportedFrameRatesFor(1920, 1080)
                                if (fpsRange.upper >= 59.0) supports60 = true
                            }
                            if (caps.isSizeSupported(2560, 1440)) supports1440 = true
                        }
                    }
                } else if (type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true) && isHardware) {
                    hasHwHevc = true
                }
            }
        }

        val resolutions = buildList {
            add(VideoResolutionPreset.HD_720P)
            if (supports1080 || hwH264Name == null) add(VideoResolutionPreset.FHD_1080P)
            if (supports1440) add(VideoResolutionPreset.QHD_1440P)
        }
        val fps = buildList {
            add(24)
            add(30)
            if (supports60) add(60)
        }

        return EncoderInfo(
            hasHardwareH264 = hwH264Name != null,
            hasHardwareHevc = hasHwHevc,
            primaryEncoderName = hwH264Name ?: swH264Name ?: "Unknown AVC Encoder",
            resolutions = resolutions,
            fpsOptions = fps,
        )
    }

    private fun probeThermalStatus(): Pair<String, Boolean> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "Normal (Legacy API)" to false
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return "Unknown" to false
        return when (powerManager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Nominal" to false
            PowerManager.THERMAL_STATUS_LIGHT -> "Light Load" to false
            PowerManager.THERMAL_STATUS_MODERATE -> "Warm" to true
            PowerManager.THERMAL_STATUS_SEVERE -> "High Temp" to true
            PowerManager.THERMAL_STATUS_CRITICAL -> "Critical Heat" to true
            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN,
            -> "Overheating" to true
            else -> "Nominal" to false
        }
    }

    fun probeHeadsetConnected(): Boolean {
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return false
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return outputs.any { dev ->
            dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                dev.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
    }
}
