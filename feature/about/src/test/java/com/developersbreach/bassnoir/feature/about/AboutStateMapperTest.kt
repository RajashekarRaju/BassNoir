package com.developersbreach.bassnoir.feature.about

import com.developersbreach.bassnoir.core.ui.UiText
import org.junit.Assert.assertEquals
import org.junit.Test

class AboutStateMapperTest {

    @Test
    fun missingMetadataDoesNotFabricateAVersion() {
        assertEquals(UiText.External(value = "1.0"), AboutMetadata(version = "1.0").toAboutState().version)
        assertEquals(
            UiText.Resource(id = R.string.about_version_unavailable),
            AboutMetadata(version = null).toAboutState().version,
        )
    }
}
