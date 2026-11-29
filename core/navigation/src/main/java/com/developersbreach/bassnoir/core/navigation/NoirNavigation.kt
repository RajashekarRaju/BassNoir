package com.developersbreach.bassnoir.core.navigation

object NoirNavigation {
    fun navigate(current: NoirRoute, target: NoirRoute): NoirRoute =
        if (target.parent == current) target else current

    fun back(current: NoirRoute): NoirRoute? = current.parent
}
