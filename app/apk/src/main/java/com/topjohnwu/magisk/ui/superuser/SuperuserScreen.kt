package com.topjohnwu.magisk.ui.superuser

import com.topjohnwu.magisk.ui.SettingsGearAction
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.topjohnwu.magisk.ui.component.DialogTone
import com.topjohnwu.magisk.ui.component.MagiskDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import com.topjohnwu.magisk.ui.component.onlyHorizontal
import com.topjohnwu.magisk.ui.component.rememberBiometricAuth
import com.topjohnwu.magisk.ui.component.verticalScrollbar
import com.topjohnwu.magisk.ui.navigation.LocalNavigator
import com.topjohnwu.magisk.ui.navigation.Route
import com.topjohnwu.magisk.core.R as CoreR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperuserScreen(
    viewModel: SuperuserViewModel,
    isFabAtBottom: Boolean,
    modifier: Modifier = Modifier,
    onRegisterFab: (((() -> Unit)?) -> Unit)? = null,
    contentFocusRequester: FocusRequester? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val navigator = LocalNavigator.current
    val requireAuth = rememberBiometricAuth()
    // Drop taps while a screen transition runs, so a quick second tap can't open another screen
    val openGrant = dropUnlessResumed { navigator.push(Route.SuperuserGrant) }

    DisposableEffect(onRegisterFab) {
        onRegisterFab?.invoke(openGrant)
        onDispose {
            onRegisterFab?.invoke(null)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(CoreR.string.superuser)) },
                actions = {
                    SettingsGearAction()
                    // Always reachable, independent of the floating button
                    IconButton(onClick = openGrant) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(CoreR.string.superuser_grant),
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            if (onRegisterFab == null) {
                FloatingActionButton(
                    onClick = openGrant,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    content = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(CoreR.string.superuser_grant),
                            modifier = Modifier.size(28.dp),
                        )
                    },
                )
            }
        }
    ) { padding ->
        val suListEnabled by viewModel.suListEnabled.collectAsStateWithLifecycle()
        var pendingMode by remember { mutableStateOf<Boolean?>(null) }
        pendingMode?.let { target ->
            SwitchModeDialog(
                toSuList = target,
                onConfirm = {
                    viewModel.setSuListMode(target)
                    pendingMode = null
                },
                onDismiss = { pendingMode = null },
            )
        }
        val openHide = dropUnlessResumed {
            navigator.push(if (suListEnabled) Route.SuList else Route.DenyList)
        }

        if (uiState.loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val listBottomPadding = padding.calculateBottomPadding() + if (isFabAtBottom) 92.dp else 12.dp
        val scrollbarBottomPadding = padding.calculateBottomPadding() + if (isFabAtBottom) 80.dp else 12.dp

        val gridState = rememberLazyGridState()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(320.dp),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .consumeWindowInsets(padding)
                .padding(padding.onlyHorizontal())
                .verticalScrollbar(
                    gridState,
                    contentPadding = PaddingValues(
                        top = padding.calculateTopPadding() + 4.dp,
                        bottom = scrollbarBottomPadding,
                    ),
                ),
            contentPadding = PaddingValues(
                start = 12.dp,
                top = padding.calculateTopPadding() + 12.dp,
                end = 12.dp,
                bottom = listBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "mode", span = { GridItemSpan(maxLineSpan) }) {
                ModeSwitcher(
                    suList = suListEnabled,
                    onSelect = { toSuList -> if (toSuList != suListEnabled) pendingMode = toSuList },
                )
            }
            item(key = "actions", span = { GridItemSpan(maxLineSpan) }) {
                GrantHideBar(onGrant = openGrant, onHide = openHide)
            }
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(CoreR.string.su_root_permissions),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp)
                )
            }
            if (uiState.policies.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(CoreR.string.superuser_policy_none),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp)
                    )
                }
            }
            items(
                items = uiState.policies,
                key = { "${it.uid}_${it.packageName}" },
                contentType = { "PolicyCard" }
            ) { item ->
                val isLast = item == uiState.policies.lastOrNull()
                PolicyCard(
                    item = item,
                    onToggle = {
                        requireAuth {
                            viewModel.togglePolicy(item)
                        }
                    },
                    onDetail = dropUnlessResumed { navigator.push(Route.SuperuserDetail(item.uid)) },
                    modifier = if (isLast && contentFocusRequester != null) {
                        Modifier.focusRequester(contentFocusRequester)
                    } else Modifier,
                )
            }
        }
    }
}

@Composable
private fun ModeSwitcher(
    suList: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(6.dp)
    ) {
        ModeSegment(
            label = stringResource(CoreR.string.denylist),
            icon = Icons.Default.VisibilityOff,
            selected = !suList,
            onClick = { onSelect(false) },
            modifier = Modifier.weight(1f),
        )
        ModeSegment(
            label = "SuList",
            icon = Icons.Default.Security,
            selected = suList,
            onClick = { onSelect(true) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ModeSegment(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
            )
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GrantHideBar(
    onGrant: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onGrant)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(CoreR.string.grant),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Box(
            Modifier
                .width(1.dp)
                .height(28.dp)
                .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.3f))
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onHide)
        ) {
            Icon(
                imageVector = Icons.Default.VisibilityOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(CoreR.string.hide),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun SwitchModeDialog(
    toSuList: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    MagiskDialog(
        onDismissRequest = onDismiss,
        iconTone = DialogTone.Warning,
        icon = { Icon(imageVector = Icons.Default.Warning, contentDescription = null) },
        title = stringResource(CoreR.string.su_switch_mode_title),
        confirmText = stringResource(CoreR.string.su_confirm),
        onConfirm = onConfirm,
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = onDismiss,
    ) {
        Text(
            text = stringResource(
                if (toSuList) CoreR.string.su_switch_to_sulist_msg
                else CoreR.string.su_switch_to_denylist_msg
            )
        )
    }
}

@Composable
private fun PolicyCard(
    item: PolicyItem,
    onToggle: () -> Unit,
    onDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    SuperuserAppCard(
        packageName = item.packageName,
        title = item.title,
        isSharedUid = item.isSharedUid,
        onClick = onDetail,
        contentDescription = item.appName,
        modifier = modifier.alpha(if (item.isEnabled) 1f else 0.5f),
        trailingContent = {
            Switch(
                checked = item.isEnabled,
                onCheckedChange = { onToggle() }
            )
        }
    )
}
