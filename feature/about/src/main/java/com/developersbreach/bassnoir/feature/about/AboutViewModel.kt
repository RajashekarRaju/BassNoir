package com.developersbreach.bassnoir.feature.about

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AboutViewModel(
    metadata: AboutMetadata,
) : ViewModel() {

    private val mutableState = MutableStateFlow(metadata.toAboutState())
    val state = mutableState.asStateFlow()
}
