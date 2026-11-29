package com.automsgforward.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Offers forwarding of 5G messages / RCS chat, which arrive in the Messages app but not as SMS.
 * They can only be read from the Messages app's notifications.
 */
@Composable
fun ChatMessagesSection(hasNotificationAccess: Boolean, onOpenNotificationAccess: () -> Unit) {
    if (hasNotificationAccess) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "✓  Also forwarding 5G messages / RCS chat, from the Messages app's notifications.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onOpenNotificationAccess) { Text("Settings") }
        }
        return
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Also forward 5G messages / RCS", style = MaterialTheme.typography.titleMedium)
            Text(
                "Some messages in the Messages app, such as 5G消息 and RCS chat, aren't SMS, so they " +
                    "aren't forwarded. Allow notification access and the app forwards them from the " +
                    "Messages app's notifications.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "If Android says it's a restricted setting: App info → ⋮ → Allow restricted settings, " +
                    "then try again.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = onOpenNotificationAccess) { Text("Allow notification access") }
        }
    }
}
