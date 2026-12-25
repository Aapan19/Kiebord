package com.codepotro.borno.feature.ime.action

/**
 * Resolves quick-action overrides for long-press popup items.
 * Pure functions — no Android dependencies.
 */
object QuickActionResolver {

    /** Maps an action string (e.g. "ACTION_UNDO") to its short key (e.g. "undo"). */
    fun actionKeyFromString(action: String): String? = when (action.uppercase()) {
        "ACTION_EMOJI", "ACTION:EMOJI", "EMOJI" -> "emoji"
        "ACTION_UNDO", "ACTION:UNDO", "UNDO" -> "undo"
        "ACTION_REDO", "ACTION:REDO", "REDO" -> "redo"
        "ACTION_SETTINGS", "ACTION:SETTINGS", "SETTINGS" -> "settings"
        "ACTION_ONE_HANDED", "ACTION:ONE_HANDED", "ONE_HANDED" -> "one_handed"
        else -> null
    }

    /** Maps a short key back to the canonical ACTION_* string. */
    fun actionStringFromKey(key: String): String = when (key) {
        "emoji" -> "ACTION_EMOJI"
        "undo" -> "ACTION_UNDO"
        "redo" -> "ACTION_REDO"
        "settings" -> "ACTION_SETTINGS"
        "one_handed" -> "ACTION_ONE_HANDED"
        else -> key
    }

    /**
     * Resolves the effective action for a popup item given the overrides map.
     *
     * @param action The original action string (e.g. "ACTION_UNDO")
     * @param overrides Map of action key → replacement key, or null for disabled
     * @return The effective action string, or null if the action is disabled
     */
    fun resolve(
        action: String,
        overrides: Map<String, String?>
    ): String? {
        val key = actionKeyFromString(action) ?: return action // Not a known quick action
        if (!overrides.containsKey(key)) return action // No override
        val replacement = overrides[key] ?: return null // Disabled (null value)
        return actionStringFromKey(replacement)
    }

    /**
     * Filters a list of popup items, removing disabled actions and
     * replacing remapped ones. Returns null if all items are disabled.
     */
    fun resolveList(
        items: List<String>,
        overrides: Map<String, String?>
    ): List<String> {
        if (overrides.isEmpty()) return items
        return items.mapNotNull { item -> resolve(item, overrides) }
    }
}
