package com.samstechlab.blecontrol

import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(car: Car) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("ble_prefs", Context.MODE_PRIVATE) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val view = LocalView.current

    val activeItems = remember {
        mutableStateListOf<DashboardItemId>().apply {
            addAll(
                loadDashboardItems(
                    prefs = prefs,
                    orderKey = PREF_HOME_ITEMS_ORDER,
                    knownKey = PREF_HOME_ITEMS_KNOWN,
                    defaultItems = DefaultHomeItems
                )
            )
        }
    }
    var isEditMode by remember { mutableStateOf(false) }
    var draggingItemId by remember { mutableStateOf<DashboardItemId?>(null) }

    val saveOrder = {
        saveDashboardItems(
            prefs = prefs,
            orderKey = PREF_HOME_ITEMS_ORDER,
            knownKey = PREF_HOME_ITEMS_KNOWN,
            order = activeItems,
            defaultItems = DefaultHomeItems
        )
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        "BLE Control",
                        fontWeight = FontWeight.Bold,
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                )
            )
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState(), enabled = draggingItemId == null)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 160.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StaggeredEntrance(index = 0) {
                IntelligentCard(car)
            }

            StaggeredEntrance(index = 1) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Quick Settings",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        IconButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                isEditMode = !isEditMode
                                if (!isEditMode) {
                                    draggingItemId = null
                                    saveOrder()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isEditMode) Icons.Default.Check else Icons.Default.Edit,
                                contentDescription = if (isEditMode) "Done editing" else "Edit quick settings",
                                tint = if (isEditMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isEditMode,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = "Hold and drag widgets to reorder, or tap − to remove",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            ConfigurableWidgetGrid(
                car = car,
                activeItems = activeItems,
                isEditMode = isEditMode,
                draggingItemId = draggingItemId,
                onDraggingItemChange = { draggingItemId = it },
                onSave = saveOrder,
                emptyMessage = "No widgets shown. Tap edit to add widgets.",
                emptyEditMessage = "No widgets shown. Tap + below to add widgets.",
                screenName = "Home",
                preferFullWidthFirstInAddSection = false
            )
        }
    }
}
