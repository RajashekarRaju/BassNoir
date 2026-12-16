package com.developersbreach.bassnoir.sessionfixture

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process
import android.util.Log
import com.developersbreach.bassnoir.ownership.CONTROLLER_PACKAGE
import com.developersbreach.bassnoir.ownership.OWNERSHIP_TAG

class IdleOwnershipProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        return true
    }

    override fun call(
        method: String,
        arg: String?,
        extras: Bundle?,
    ): Bundle? {
        val uid = Binder.getCallingUid()
        val packages = checkNotNull(context).packageManager
        check(
            uid != Process.myUid() && callingPackage == CONTROLLER_PACKAGE &&
                packages.checkSignatures(Process.myUid(), uid) == PackageManager.SIGNATURE_MATCH,
        ) {
            "Only the matching Bass Noir debug app can claim the idle fixture."
        }
        return try {
            IdleOwnershipRuns.call(method, arg, extras, uid)
        } catch (failure: RuntimeException) {
            Log.e(OWNERSHIP_TAG, "run=$arg actor=fixture failed_method=$method", failure)
            throw failure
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
}
