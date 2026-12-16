package com.developersbreach.bassnoir.di

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LegacySessionJournalTest {

    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun importsOnlyUncertaintyAndNeverAuthorization() {
        val legacy = File(temporary.root, "spotify-home/uncertain")
        legacy.parentFile!!.mkdirs()
        legacy.writeText("42")
        val journal = legacySessionJournal(files = temporary.root)
        assertEquals("42|com.spotify.music", journal.readText())
        assertFalse(legacy.exists())
    }

    @Test
    fun malformedOrConflictingRecordsRemainBlockedAndPreserved() {
        val legacy = File(temporary.root, "spotify-home/uncertain")
        legacy.parentFile!!.mkdirs()
        legacy.writeText("invalid")
        assertEquals(legacy, legacySessionJournal(files = temporary.root))
        assertEquals("invalid", legacy.readText())
        legacy.writeText("42")
        File(temporary.root, "audio-session-uncertain").writeText("43|other.player")
        assertEquals(legacy, legacySessionJournal(files = temporary.root))
        assertTrue(legacy.exists())
    }
}
