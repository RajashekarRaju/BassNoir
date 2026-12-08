package com.developersbreach.bassnoir.core.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/** Owned by the activity ViewModel store so destination instances survive configuration changes. */
class DestinationModels : ViewModel() {

    private val destinations = mutableMapOf<NoirRoute, ViewModelStoreOwner>()

    fun owner(
        route: NoirRoute,
    ): ViewModelStoreOwner {
        return destinations.getOrPut(route) {
            object : ViewModelStoreOwner {

                override val viewModelStore = ViewModelStore()
            }
        }
    }

    fun pop(
        route: NoirRoute,
    ) {
        destinations
            .remove(route)
            ?.viewModelStore
            ?.clear()
    }

    override fun onCleared() {
        destinations.values.forEach { it.viewModelStore.clear() }
        destinations.clear()
    }
}
