package com.codepotro.borno.feature.ime.action

import com.codepotro.borno.feature.ime.ui.textedit.TextAction

/**
 * Central registry mapping shortcut/action tokens to TextAction.
 * Single source of truth for all long-press quick actions across layouts.
 */
object ShortcutRegistry {

    data class ShortcutAction(
        val tokens: Set<String>,
        val action: TextAction,
        val label: String
    )

    private val actions = listOf(
        ShortcutAction(
            tokens = setOf("ACTION_SELECT_ALL", "action:select_all", "SELECT_ALL"),
            action = TextAction.SELECT_ALL,
            label = "Select All"
        ),
        ShortcutAction(
            tokens = setOf("ACTION_CUT", "action:cut", "CUT"),
            action = TextAction.CUT,
            label = "Cut"
        ),
        ShortcutAction(
            tokens = setOf("ACTION_COPY", "action:copy", "COPY"),
            action = TextAction.COPY,
            label = "Copy"
        ),
        ShortcutAction(
            tokens = setOf("ACTION_PASTE", "action:paste", "PASTE"),
            action = TextAction.PASTE,
            label = "Paste"
        ),
        ShortcutAction(
            tokens = setOf("ACTION_UNDO", "action:undo", "UNDO"),
            action = TextAction.UNDO,
            label = "Undo"
        ),
        ShortcutAction(
            tokens = setOf("ACTION_REDO", "action:redo", "REDO"),
            action = TextAction.REDO,
            label = "Redo"
        )
    )

    private val tokenMap: Map<String, ShortcutAction> = actions.flatMap { sa ->
        sa.tokens.map { it to sa }
    }.toMap()

    /** Returns the TextAction for a token, or null if not a known shortcut. */
    fun resolve(token: String): TextAction? = tokenMap[token]?.action

    /** Returns the label for a token, or null if not a known shortcut. */
    fun labelFor(token: String): String? = tokenMap[token]?.label

    /** Returns true if the token is a known shortcut action. */
    fun isShortcutToken(token: String): Boolean = token in tokenMap

    /** All known shortcut tokens. */
    fun allTokens(): Set<String> = tokenMap.keys
}
