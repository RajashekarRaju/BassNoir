package com.developersbreach.bassnoir.production.system

/** Tracks completed registrations so a partial start can be rolled back and retried. */
internal class RouteListenerRegistration(
    private val registerDevices: () -> Unit,
    private val unregisterDevices: () -> Unit,
    private val registerRouter: () -> Unit,
    private val unregisterRouter: () -> Unit,
) {

    private var devicesRegistered = false
    private var routerRegistered = false

    fun start() {
        if (devicesRegistered && routerRegistered) return
        stop()
        registerDevices()
        devicesRegistered = true
        try {
            registerRouter()
            routerRegistered = true
        } catch (error: RuntimeException) {
            try {
                stop()
            } catch (cleanup: RuntimeException) {
                error.addSuppressed(cleanup)
            }
            throw error
        }
    }

    fun stop() {
        try {
            if (routerRegistered) {
                unregisterRouter()
                routerRegistered = false
            }
        } finally {
            if (devicesRegistered) {
                unregisterDevices()
                devicesRegistered = false
            }
        }
    }
}
