package com.topjohnwu.magisk.ui.home

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.topjohnwu.magisk.core.Config
import com.topjohnwu.magisk.core.Info
import com.topjohnwu.magisk.core.di.ServiceLocator
import com.topjohnwu.magisk.core.model.module.LocalModule
import com.topjohnwu.magisk.ui.LocalNavigateToTab
import com.topjohnwu.magisk.ui.Tab
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.topjohnwu.magisk.core.R as CoreR

/** Two big counters: installed modules and apps with a superuser policy. */
@Composable
internal fun HomeCountCards(modifier: Modifier = Modifier) {
    val navigate = LocalNavigateToTab.current
    val modules by produceState(0) {
        value = if (Info.env.isActive) {
            runCatching { LocalModule.installed().size }.getOrDefault(0)
        } else 0
    }
    val grants by produceState(0) {
        value = if (Info.isRooted) {
            runCatching { ServiceLocator.policyDB.fetchAll().size }.getOrDefault(0)
        } else 0
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CountCard(
            count = modules,
            label = stringResource(CoreR.string.modules),
            icon = Icons.Default.Extension,
            onClick = { navigate(Tab.MODULES) },
            modifier = Modifier.weight(1f),
        )
        CountCard(
            count = grants,
            label = stringResource(CoreR.string.superuser),
            icon = Icons.Default.AdminPanelSettings,
            onClick = { navigate(Tab.SUPERUSER) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CountCard(
    count: Int,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Collapsible device and daemon details. */
@Composable
internal fun SystemInfoCard(modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(true) }
    val selinux by produceState("…") {
        value = withContext(Dispatchers.IO) {
            runCatching { Shell.cmd("getenforce").exec().out.firstOrNull() }.getOrNull() ?: "?"
        }
    }
    val tiles = listOf(
        InfoTile(stringResource(CoreR.string.home_info_android), "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", Icons.Default.Android),
        InfoTile(stringResource(CoreR.string.home_info_device), "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}", Icons.Default.PhoneAndroid),
        InfoTile(
            stringResource(CoreR.string.home_info_selinux), selinux, Icons.Default.Security,
            valueColor = if (selinux.equals("Enforcing", true)) Color(0xFF4CAF50) else null,
        ),
        InfoTile(stringResource(CoreR.string.home_info_abi), Build.SUPPORTED_ABIS.firstOrNull() ?: "?", Icons.Default.Memory),
        InfoTile(stringResource(CoreR.string.home_info_kernel), System.getProperty("os.version") ?: "?", Icons.Default.Terminal),
        InfoTile(stringResource(CoreR.string.home_info_daemon), if (Info.env.isActive) Info.env.versionString else "N/A", Icons.Default.Hub),
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { expanded = !expanded },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape),
                ) {
                    Icon(Icons.Default.PhoneAndroid, null, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(CoreR.string.home_system_info),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tiles.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { tile ->
                                InfoTileView(tile, Modifier.weight(1f))
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private class InfoTile(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val valueColor: Color? = null,
)

@Composable
private fun InfoTileView(tile: InfoTile, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp),
        ) {
            Icon(
                imageVector = tile.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = tile.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = tile.value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = tile.valueColor ?: MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Zygisk / SuList / Ramdisk pills with an on/off dot. */
@Composable
internal fun FeatureChips(modifier: Modifier = Modifier) {
    val chips = listOf(
        stringResource(CoreR.string.zygisk) to Info.isZygiskAvailable,
        "SuList" to Config.sulist,
        stringResource(CoreR.string.ramdisk) to Info.ramdisk,
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        chips.forEach { (label, enabled) ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (enabled) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .height(44.dp)
                        .padding(horizontal = 12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (enabled) Color(0xFF4CAF50) else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(8.dp),
                    ) {}
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}
