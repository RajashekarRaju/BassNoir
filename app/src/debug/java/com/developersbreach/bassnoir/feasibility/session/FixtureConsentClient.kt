package com.developersbreach.bassnoir.feasibility.session

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import com.developersbreach.bassnoir.feasibility.probe.ToneAmplitude
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val FIXTURE_PACKAGE = "com.developersbreach.bassnoir.sessionfixture"
private const val AUTHORITY = "$FIXTURE_PACKAGE.consent"

internal data class FixtureLease(
    val sessionId: Int,
    val uid: Int,
    val generation: String,
    val amplitude: ToneAmplitude,
    val signal: String = "PHASE_0_6",
)

internal class FixtureConsentClient(
    private val context: Context,
) {

    fun stillConsents(
        lease: FixtureLease,
    ): Boolean {
        val provider = context.packageManager.resolveContentProvider(AUTHORITY, 0) ?: return false
        if (provider.packageName != FIXTURE_PACKAGE || provider.applicationInfo.uid != lease.uid ||
            context.packageManager.checkSignatures(context.packageName, FIXTURE_PACKAGE) !=
            PackageManager.SIGNATURE_MATCH
        ) {
            return false
        }
        val nonce = UUID.randomUUID().toString()
        val response = context.contentResolver.call(
            Uri.parse("content://$AUTHORITY"),
            "current_consent",
            nonce,
            Bundle().apply {
                putInt("session", lease.sessionId)
            },
        ) ?: return false
        return response.getString("nonce") == nonce && response.getInt("session") == lease.sessionId &&
            response.getString("generation") == lease.generation
    }

    suspend fun confirm(
        candidate: SessionAnnouncement,
    ): FixtureLease? {
        return withContext(Dispatchers.IO) {
            val session = candidate.sessionId?.takeIf { it > 0 } ?: return@withContext null
            val provider = context.packageManager.resolveContentProvider(AUTHORITY, 0) ?: return@withContext null
            val uid = provider.applicationInfo.uid
            if (provider.packageName != FIXTURE_PACKAGE || uid != candidate.senderUid ||
                context.packageManager.checkSignatures(context.packageName, provider.packageName) !=
                PackageManager.SIGNATURE_MATCH
            ) {
                return@withContext null
            }
            val nonce = UUID.randomUUID().toString()
            val args = Bundle().apply {
                putInt("session", session)
            }
            val response = context.contentResolver.call(
                Uri.parse("content://$AUTHORITY"),
                "current_consent",
                nonce,
                args,
            )
                ?: return@withContext null
            if (response.getString("nonce") != nonce || response.getInt("session") != session) {
                return@withContext null
            }
            val generation = response
                .getString("generation")
                ?.takeIf { it.isNotBlank() } ?: return@withContext null
            val amplitude = ToneAmplitude.entries.firstOrNull {
                it.name == response.getString("amplitude")
            }
                ?: return@withContext null
            FixtureLease(
                sessionId = session,
                uid = uid,
                generation = generation,
                amplitude = amplitude,
                signal = response.getString("signal") ?: "PHASE_0_6",
            )
        }
    }
}
