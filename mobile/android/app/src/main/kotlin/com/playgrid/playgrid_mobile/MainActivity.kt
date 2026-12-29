package com.playgrid.playgrid_mobile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.io.ByteArrayOutputStream

class MainActivity : FlutterActivity(), LocationListener {
    private var pending: MethodChannel.Result? = null
    private var picker: MethodChannel.Result? = null
    private val handler = Handler(Looper.getMainLooper())
    private val manager by lazy { getSystemService(LOCATION_SERVICE) as LocationManager }
    private val timeout = Runnable { finishReading(null) }

    override fun configureFlutterEngine(engine: FlutterEngine) {
        super.configureFlutterEngine(engine)
        MethodChannel(engine.dartExecutor.binaryMessenger, "playgrid/device").setMethodCallHandler { call, result ->
            when (call.method) {
                "checkIn" -> {
                    if (pending != null) result.error("BUSY", "Already checking", null)
                    else {
                        pending = result
                        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
                            requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION), 421)
                        else readOnce()
                    }
                }
                "photo" -> {
                    if (picker != null) result.error("BUSY", "Already selecting", null)
                    else {
                        picker = result
                        try {
                            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                type = "image/*"
                                addCategory(Intent.CATEGORY_OPENABLE)
                            }, 422)
                        } catch (e: Exception) {
                            picker = null
                            result.error("PHOTO", "Could not open photos", null)
                        }
                    }
                }
                else -> result.notImplemented()
            }
        }
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code == 421 && pending != null) readOnce()
    }

    @Suppress("DEPRECATION")
    private fun readOnce() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            finishReading(null)
            return
        }
        try {
            if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) return finishReading(null)
            handler.postDelayed(timeout, 20000)
            manager.requestSingleUpdate(LocationManager.GPS_PROVIDER, this, Looper.getMainLooper())
        } catch (e: Exception) { finishReading(null) }
    }

    private fun finishReading(value: Location?) {
        handler.removeCallbacks(timeout)
        runCatching { manager.removeUpdates(this) }
        val result = pending ?: return
        pending = null
        if (value == null || !value.hasAccuracy()) result.error("GPS", "Enable precise location and try outdoors or ask staff.", null)
        else result.success(mapOf("latitude" to value.latitude, "longitude" to value.longitude,
            "accuracy" to value.accuracy.toDouble(), "observedAt" to value.time))
    }

    override fun onLocationChanged(location: Location) = finishReading(location)
    override fun onProviderDisabled(provider: String) = finishReading(null)
    override fun onProviderEnabled(provider: String) {}
    @Deprecated("Legacy Android callback")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onStop() {
        if (pending != null) finishReading(null)
        super.onStop()
    }

    override fun onActivityResult(code: Int, status: Int, data: Intent?) {
        super.onActivityResult(code,status,data)
        if (code != 422) return
        val result = picker ?: return
        picker = null
        val uri = data?.data
        if (status != RESULT_OK || uri == null) return result.success(null)
        Thread {
            val image = runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it,null,opts) }
                require(opts.outWidth > 0 && opts.outHeight > 0)
                while (maxOf(opts.outWidth,opts.outHeight) / opts.inSampleSize > 1024) opts.inSampleSize *= 2
                opts.inJustDecodeBounds = false
                val bitmap = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it,null,opts) }!!
                val output = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG,80,output)
                bitmap.recycle()
                require(output.size() <= 524288)
                Base64.encodeToString(output.toByteArray(),Base64.NO_WRAP)
            }
            handler.post {
                image.fold({ result.success(it) }, { result.error("PHOTO","Choose a smaller photo.",null) })
            }
        }.start()
    }
}
