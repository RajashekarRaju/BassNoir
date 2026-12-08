package com.developersbreach.bassnoir.production.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.developersbreach.bassnoir.production.domain.ExpectedRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class RouteObservationFailure {
    Permission,
    Platform,
}

/** Expected media output only. Connected devices and other apps' actual routes are never inferred. */
internal class ExpectedMediaOutput(
    context: Context,
) {

    private val audio = context.getSystemService(AudioManager::class.java)
    private val router = context.getSystemService(MediaRouter::class.java)
    private val mutableRoute = MutableStateFlow<ExpectedRoute>(ExpectedRoute.Unknown)
    val route = mutableRoute.asStateFlow()
    private var listening = false
    private var clients = 0
    private val devices = object : AudioDeviceCallback() {

        override fun onAudioDevicesAdded(
            addedDevices: Array<out AudioDeviceInfo>,
        ) {
            refresh()
        }

        override fun onAudioDevicesRemoved(
            removedDevices: Array<out AudioDeviceInfo>,
        ) {
            refresh()
        }
    }
    private val routing = object : MediaRouter.SimpleCallback() {

        override fun onRouteSelected(
            router: MediaRouter?,
            type: Int,
            info: MediaRouter.RouteInfo?,
        ) {
            refresh()
        }

        override fun onRouteUnselected(
            router: MediaRouter?,
            type: Int,
            info: MediaRouter.RouteInfo?,
        ) {
            refresh()
        }

        override fun onRouteChanged(
            router: MediaRouter?,
            info: MediaRouter.RouteInfo?,
        ) {
            refresh()
        }
    }

    fun start() {
        clients++
        if (listening) {
            refresh()
            return
        }
        listening = true
        try {
            audio?.registerAudioDeviceCallback(devices, Handler(Looper.getMainLooper()))
            router?.addCallback(MediaRouter.ROUTE_TYPE_LIVE_AUDIO, routing, 0)
            refresh()
        } catch (
            _: SecurityException,
        ) {
            mutableRoute.value = failed(reason = RouteObservationFailure.Permission)
        } catch (
            _: IllegalStateException,
        ) {
            mutableRoute.value = failed(reason = RouteObservationFailure.Platform)
        }
    }

    fun stop() {
        clients = (clients - 1).coerceAtLeast(0)
        if (clients > 0) return
        listening = false
        try {
            try {
                audio?.unregisterAudioDeviceCallback(devices)
            } finally {
                router?.removeCallback(routing)
            }
        } catch (
            _: SecurityException,
        ) {
            failed(reason = RouteObservationFailure.Permission)
        } catch (
            _: IllegalStateException,
        ) {
            failed(reason = RouteObservationFailure.Platform)
        }
        mutableRoute.value = ExpectedRoute.Unknown
    }

    private fun refresh() {
        if (!listening || Build.VERSION.SDK_INT < 33) {
            mutableRoute.value = ExpectedRoute.Unknown
            return
        }
        mutableRoute.value = try {
            val outputs = audio
                ?.getAudioDevicesForAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                ).orEmpty()
            outputs
                .map {
                    ObservedOutput(type = it.type, name = it.productName?.toString())
                }.toExpectedRoute(Build.MODEL)
        } catch (
            _: SecurityException,
        ) {
            failed(reason = RouteObservationFailure.Permission)
        } catch (
            _: IllegalStateException,
        ) {
            failed(reason = RouteObservationFailure.Platform)
        }
    }

    private fun failed(
        reason: RouteObservationFailure,
    ): ExpectedRoute {
        Log.w("BassNoirRoute", "event=expected_route_unavailable reason=${reason.name}")
        return ExpectedRoute.Unknown
    }
}
