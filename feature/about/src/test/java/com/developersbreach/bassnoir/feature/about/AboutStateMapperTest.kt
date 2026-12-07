package com.developersbreach.bassnoir.feature.about
import com.developersbreach.bassnoir.core.ui.UiText
import org.junit.Assert.*
import org.junit.Test
class AboutStateMapperTest {
    @Test fun missingMetadataDoesNotFabricateAVersion() {
        assertEquals(UiText.External("1.0"), AboutMetadata("1.0").toAboutState().version)
        assertEquals(UiText.Resource(R.string.about_version_unavailable), AboutMetadata(null).toAboutState().version)
    }
}
