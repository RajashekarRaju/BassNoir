package com.developersbreach.bassnoir.core.navigation

object NoirNavigation {

    fun navigate(
        current: NoirRoute,
        target: NoirRoute,
    ): NoirRoute {
        return when {
            current.onboarding -> if (target.parent == current) target else current

            target.onboarding -> current

            target == NoirRoute.ServiceStatus ||
                target == NoirRoute.About ||
                target == NoirRoute.Compatibility -> target

            target.parent == current -> target

            else -> current
        }
    }

    fun parse(
        value: String,
    ): NoirRoute? {
        return NoirRoute.entries.firstOrNull { it.name == value }
    }

    fun restore(
        saved: List<String>,
        onboardingComplete: Boolean,
    ): List<NoirRoute> {
        val root = if (onboardingComplete) NoirRoute.Home else NoirRoute.Welcome
        val parsed = saved.mapNotNull(::parse)
        if (parsed.firstOrNull() != root) {
            return listOf(root)
        }
        var restored = listOf(root)
        for (target in parsed.drop(1)) {
            val next = push(stack = restored, target = target)
            if (next == restored) break
            restored = next
        }
        return restored
    }

    fun push(
        stack: List<NoirRoute>,
        target: NoirRoute,
    ): List<NoirRoute> {
        if (stack.isEmpty()) return stack
        val accepted = navigate(current = stack.last(), target = target)
        if (accepted == stack.last()) return stack
        val existing = stack.indexOf(accepted)
        return if (existing >= 0) {
            stack.take(existing + 1)
        } else {
            stack + accepted
        }
    }

    fun back(
        current: NoirRoute,
    ): NoirRoute? {
        return current.parent
    }
}
