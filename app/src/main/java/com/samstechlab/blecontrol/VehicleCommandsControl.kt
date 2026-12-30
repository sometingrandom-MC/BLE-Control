package com.samstechlab.blecontrol

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun VehicleCommandsCard(car: Car, modifier: Modifier = Modifier) {
    val enabled = !car.isCommandCoolingDown()
    val lastStatus = car.getLastCommandStatus()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .glassEffect(cornerRadius = 24.dp, alpha = 0.1f),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Vehicle Commands",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            CommandPairRow(
                label = "Sunshade",
                leftText = "Up",
                rightText = "Down",
                enabled = enabled,
                onLeftClick = { car.sunshade.up() },
                onRightClick = { car.sunshade.down() }
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Rear Headrests",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { car.rearHeadrests.fold() },
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("Fold", fontWeight = FontWeight.SemiBold)
                }
            }

            CommandPairRow(
                label = "Airmatic Height",
                leftText = "Raise",
                rightText = "Lower",
                enabled = enabled,
                onLeftClick = { car.airmatic.raise() },
                onRightClick = { car.airmatic.lower() }
            )

            CommandPairRow(
                label = "Airmatic Damping",
                leftText = "Softer",
                rightText = "Firmer",
                enabled = enabled,
                onLeftClick = { car.airmatic.dampingSofter() },
                onRightClick = { car.airmatic.dampingFirmer() }
            )

            CommandPairRow(
                label = "Turn Signals",
                leftText = "Flash 1×",
                rightText = "Flash 3×",
                enabled = enabled,
                onLeftClick = { car.turnSignals.flashOnce() },
                onRightClick = { car.turnSignals.flashThreeTimes() }
            )

            if (lastStatus != null) {
                val isError = lastStatus.startsWith("ERR", ignoreCase = true)
                val isDone = lastStatus.startsWith("DONE", ignoreCase = true)
                Text(
                    text = lastStatus,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isError) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        isError -> MaterialTheme.colorScheme.error
                        isDone -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
            }
        }
    }
}

@Composable
private fun CommandPairRow(
    label: String,
    leftText: String,
    rightText: String,
    enabled: Boolean,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onLeftClick,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(leftText, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onRightClick,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(rightText, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun VehicleStatusCard(car: Car, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .glassEffect(cornerRadius = 24.dp, alpha = 0.1f),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Vehicle Status",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            StatusReadingRow(label = "Lights", value = car.lights.getStatusText())
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            StatusReadingRow(label = "Interior Lights", value = car.interiorLights.getStatusText())
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            StatusReadingRow(label = "Airmatic", value = car.airmatic.getStatusText())
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            StatusReadingRow(label = "Coolant Temp", value = car.coolant.getStatusText())
        }
    }
}

@Composable
private fun StatusReadingRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End
        )
    }
}
