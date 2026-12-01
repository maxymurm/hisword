package com.adventdigital.hisword.ui.screens.subscription

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.billing.SubscriptionManager
import com.adventdigital.hisword.data.billing.SyncEntitlement
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * HisWord Paid Cloud Sync Paywall & Subscription Management Screen.
 *
 * Clearly communicates that all offline Bible reading and local annotations
 * remain 100% free forever, while real-time multi-device Firebase Cloud Sync
 * is unlocked via Google Play / App Store subscription.
 */
class SyncPaywallScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val subscriptionManager: SubscriptionManager = koinInject()
        val entitlement by subscriptionManager.entitlement.collectAsState()
        val activeProductId by subscriptionManager.activeProductId.collectAsState()
        val plans = remember { subscriptionManager.availablePlans() }
        val scope = rememberCoroutineScope()

        var selectedProductId by remember { mutableStateOf(plans.first().productId) }
        var isBusy by remember { mutableStateOf(false) }
        var feedback by remember { mutableStateOf<String?>(null) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("HisWord Cloud Sync") },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Text("\u2190", style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Status card
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (entitlement == SyncEntitlement.ACTIVE_SUBSCRIBER) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = when (entitlement) {
                                SyncEntitlement.ACTIVE_SUBSCRIBER -> "Cloud Sync Active"
                                SyncEntitlement.GRACE_PERIOD -> "Cloud Sync Active (Grace Period)"
                                SyncEntitlement.EXPIRED -> "Subscription Expired (Offline Mode)"
                                SyncEntitlement.FREE_OFFLINE -> "Free Offline Mode"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (entitlement == SyncEntitlement.ACTIVE_SUBSCRIBER) {
                                "Your bookmarks, highlights, notes, StudyPads, and pins sync automatically across all signed-in devices via Firebase (${activeProductId ?: "Active"})."
                            } else {
                                "All Bibles, SWORD modules, highlights, bookmarks, notes, and StudyPads stay 100% free offline on this device. Subscribe via ${subscriptionManager.storeDisplayName} to unlock multi-device Firebase Cloud Sync."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // What's included
                Text(
                    "Included with HisWord Sync Pro",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                listOf(
                    "\u2601\uFE0F Real-time Firebase sync across Android, iOS, Web & Desktop",
                    "\uD83D\uDD16 Sync Bookmarks, Full/Partial/Multi Highlights, Notes & Labels",
                    "\uD83D\uDCDD Sync StudyPads, 5 Pins & Reading Plan progress",
                    "\uD83D\uDD12 End-to-end authenticated & private to your account",
                    "\uD83D\uDCF4 Always offline-first — keep your local data even if you cancel",
                ).forEach { bullet ->
                    Text(bullet, style = MaterialTheme.typography.bodyMedium)
                }

                HorizontalDivider()

                // Plan cards
                plans.forEach { plan ->
                    val isSelected = selectedProductId == plan.productId
                    OutlinedCard(
                        onClick = { selectedProductId = plan.productId },
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedProductId = plan.productId },
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(plan.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    plan.badge?.let { badge ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            shape = MaterialTheme.shapes.extraSmall,
                                        ) {
                                            Text(
                                                text = badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${plan.displayPrice} ${plan.billingPeriodLabel} · Billed via ${subscriptionManager.storeDisplayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                feedback?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Button(
                    onClick = {
                        scope.launch {
                            isBusy = true
                            val result = subscriptionManager.purchase(selectedProductId)
                            feedback = if (result.success) {
                                "Cloud Sync unlocked!"
                            } else {
                                result.errorMessage ?: "Purchase could not be completed."
                            }
                            isBusy = false
                        }
                    },
                    enabled = !isBusy && entitlement != SyncEntitlement.ACTIVE_SUBSCRIBER,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (entitlement == SyncEntitlement.ACTIVE_SUBSCRIBER) {
                            "Subscribed"
                        } else {
                            "Subscribe via ${subscriptionManager.storeDisplayName}"
                        },
                    )
                }

                TextButton(
                    onClick = {
                        scope.launch {
                            isBusy = true
                            val result = subscriptionManager.restore()
                            feedback = if (result.success) {
                                "Subscription restored!"
                            } else {
                                result.errorMessage ?: "No active subscription found."
                            }
                            isBusy = false
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("Restore Purchases")
                }
            }
        }
    }
}
