// Pure Kotlin reference; adapt package and wire effects in the real app.
package bassnoir.reference

enum class Effect {
    OFF,
    STARTING,
    ACTIVE,
    WAITING,
    UNAVAILABLE,
    INTERRUPTED,
}

enum class Strength {
    UNKNOWN,
    ADJUSTABLE,
    FIXED,
}

enum class Permission {
    NOT_REQUIRED,
    NOT_ASKED,
    GRANTED,
    DENIED,
}

enum class Service {
    STOPPED,
    STARTING,
    RUNNING,
    FAILED,
}

sealed interface Route {
    data object Unknown : Route

    data object Multiple : Route

    data class Expected(
        val kind: String,
        val name: String?,
        val bluetooth: Boolean,
    ) : Route
}

data class Preferences(
    val rememberDepth: Boolean = true,
    val rememberRequest: Boolean = true,
    val startOnPlayback: Boolean = false,
    val showDepthInStatus: Boolean = true,
)

data class UiState(
    val requested: Boolean = false,
    val effect: Effect = Effect.OFF,
    val depth: Int = 65,
    val actualStrength: Int? = null,
    val strength: Strength = Strength.UNKNOWN,
    val route: Route = Route.Unknown,
    val notification: Permission = Permission.NOT_ASKED,
    val channelEnabled: Boolean = true,
    val service: Service = Service.STOPPED,
    val generation: Long = 0,
    val preferences: Preferences = Preferences(),
) {

    val hero: String get() =
        if (!requested) {
            "Dormant"
        } else {
            when (effect) {
                Effect.OFF, Effect.WAITING -> "Waiting"
                Effect.STARTING -> "Awakening"
                Effect.ACTIVE -> "Awakened"
                Effect.UNAVAILABLE -> "Unavailable"
                Effect.INTERRUPTED -> "Interrupted"
            }
        }
}

sealed interface Event {
    data object Toggle : Event

    data object Retry : Event

    data class Depth(
        val value: Int,
    ) : Event

    data class EffectReport(
        val generation: Long,
        val result: Effect,
        val roundedStrength: Int? = null,
    ) : Event

    data class RouteReport(
        val route: Route,
    ) : Event

    data class PermissionReport(
        val permission: Permission,
    ) : Event
}

// Reference reducer only. Controller must execute start/release/strength side effects,
// dispose stale handles, and reject unverified ACTIVE reports; no audio access here.
fun reduce(
    s: UiState,
    e: Event,
): UiState {
    return when (e) {
        Event.Toggle -> {
            if (s.requested) {
                s.copy(requested = false, effect = Effect.OFF, actualStrength = null, generation = s.generation + 1)
            } else {
                s.copy(requested = true, effect = Effect.STARTING, generation = s.generation + 1)
            }
        }

        Event.Retry -> {
            if (s.requested) {
                s.copy(effect = Effect.STARTING, actualStrength = null, generation = s.generation + 1)
            } else {
                s
            }
        }

        is Event.Depth -> {
            if (s.strength == Strength.FIXED) {
                s
            } else {
                s.copy(depth = e.value.coerceIn(0, 100))
            }
        }

        is Event.EffectReport -> {
            if (s.requested && s.generation == e.generation) {
                s.copy(
                    effect = e.result,
                    actualStrength = if (e.result == Effect.ACTIVE) {
                        e.roundedStrength
                    } else {
                        null
                    },
                )
            } else {
                s
            }
        }

        is Event.RouteReport -> {
            s.copy(route = e.route)
        }

        is Event.PermissionReport -> {
            s.copy(notification = e.permission)
        }
    }
}

fun requestedStrength(
    percent: Int,
): Short {
    return (
        percent.coerceIn(0, 100) * 10
    ).toShort()
}
