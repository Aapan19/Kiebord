package com.codepotro.borno.kiebord.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.codepotro.borno.data.prefs.KiebordPreferences
import com.codepotro.borno.kiebord.R

data class QuickActionItem(
    val key: String,
    val labelRes: Int
)

val QuickActionItems = listOf(
    QuickActionItem("emoji", R.string.qa_emoji),
    QuickActionItem("undo", R.string.qa_undo),
    QuickActionItem("redo", R.string.qa_redo),
    QuickActionItem("settings", R.string.qa_settings),
    QuickActionItem("one_handed", R.string.qa_one_handed),
)

@Composable
fun QuickActionsSettingsScreen(
    preferences: KiebordPreferences,
    onOverrideChanged: (String, String?) -> Unit,
    onClearOverride: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.pref_quick_actions),
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = stringResource(R.string.pref_quick_actions_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        QuickActionItems.forEach { item ->
            QuickActionRow(
                item = item,
                currentOverride = preferences.quickActionOverrides[item.key],
                hasOverride = preferences.quickActionOverrides.containsKey(item.key),
                onOverrideChanged = { value -> onOverrideChanged(item.key, value) },
                onClearOverride = { onClearOverride(item.key) }
            )
        }
    }
}

@Composable
private fun QuickActionRow(
    item: QuickActionItem,
    currentOverride: String?,
    hasOverride: Boolean,
    onOverrideChanged: (String?) -> Unit,
    onClearOverride: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(
        stringResource(R.string.qa_default) to null,
        stringResource(R.string.qa_disabled) to "__disabled__",
        stringResource(R.string.qa_undo) to "undo",
        stringResource(R.string.qa_redo) to "redo",
        stringResource(R.string.qa_emoji) to "emoji",
        stringResource(R.string.qa_settings) to "settings",
        stringResource(R.string.qa_one_handed) to "one_handed",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(item.labelRes),
                style = MaterialTheme.typography.bodyLarge
            )
            Button(
                onClick = { expanded = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text(
                    text = when {
                        !hasOverride -> stringResource(R.string.qa_default)
                        currentOverride == null -> stringResource(R.string.qa_disabled)
                        else -> currentOverride ?: stringResource(R.string.qa_default)
                    }
                )
            }
        }

        if (expanded) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    options.forEach { (label, value) ->
                        TextButton(
                            onClick = {
                                if (value == null) {
                                    onClearOverride()
                                } else {
                                    onOverrideChanged(if (value == "__disabled__") null else value)
                                }
                                expanded = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(label)
                        }
                    }
                }
            }
        }
    }
}
