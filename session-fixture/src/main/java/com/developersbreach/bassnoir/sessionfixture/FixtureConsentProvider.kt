package com.developersbreach.bassnoir.sessionfixture

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process

internal data class FixtureConsent(
    val session: Int,
    val generation: String,
    val amplitude: String,
    val signal: String = "PHASE_0_6",
)

class FixtureConsentProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        return true
    }

    override fun call(
        method: String,
        arg: String?,
        extras: Bundle?,
    ): Bundle? {
        val context = checkNotNull(context)
        check(
            callingPackage == CONTROLLER_PACKAGE &&
                context.packageManager.checkSignatures(Process.myUid(), Binder.getCallingUid()) ==
                PackageManager.SIGNATURE_MATCH,
        ) { "Only the matching Bass Noir debug build can inspect consent." }
        val consent = current ?: return null
        if (method != "current_consent" || arg.isNullOrEmpty() || arg.length > 64 ||
            extras?.getInt("session") != consent.session
        ) {
            return null
        }
        return Bundle().apply {
            putString("nonce", arg)
            putInt("session", consent.session)
            putString("generation", consent.generation)
            putString("amplitude", consent.amplitude)
            putString("signal", consent.signal)
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        return null
    }

    override fun getType(
        uri: Uri,
    ): String? {
        return null
    }

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? {
        return null
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        return 0
    }

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int {
        return 0
    }

    internal companion object {
        private const val CONTROLLER_PACKAGE = "com.developersbreach.bassnoir"

        // Published by the fixture activity, read atomically on the provider's Binder thread.
        @Volatile var current: FixtureConsent? = null
    }
}
