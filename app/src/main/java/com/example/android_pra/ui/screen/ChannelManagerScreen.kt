package com.example.android_pra.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.android_pra.R
import com.example.android_pra.ui.components.DragClickChannelContent
import com.example.android_pra.ui.theme.DragClickViewTheme
import com.example.android_pra.ui.theme.WarningContainerDark
import com.example.android_pra.ui.theme.WarningContainerLight
import com.example.android_pra.ui.theme.WarningContentDark
import com.example.android_pra.ui.theme.WarningContentLight
import com.example.android_pra.viewmodel.ChannelUiState
import com.example.android_pra.viewmodel.ChannelViewModel
import kotlinx.coroutines.delay

@Composable
fun ChannelManagerRoute(
    viewModel: ChannelViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.warningTriggerCount, uiState.showMinSubscribedWarning) {
        if (uiState.showMinSubscribedWarning) {
            delay(2500L)
            viewModel.dismissWarning()
        }
    }

    ChannelManagerScreen(
        uiState = uiState,
        onReorderSubscribed = viewModel::reorderSubscribed,
        onUnsubscribeChannel = viewModel::unsubscribeChannel,
        onSubscribeChannel = viewModel::subscribeChannel,
        onMinSubscribedViolation = viewModel::triggerMinSubscribedWarning,
        onResetDefaults = viewModel::resetDefaults,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelManagerScreen(
    uiState: ChannelUiState,
    onReorderSubscribed: (fromIndex: Int, toIndex: Int) -> Unit,
    onUnsubscribeChannel: (channelId: String) -> Unit,
    onSubscribeChannel: (channelId: String) -> Unit,
    onMinSubscribedViolation: () -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val darkTheme = isSystemInDarkTheme()
    val warningBg = if (darkTheme) WarningContainerDark else WarningContainerLight
    val warningFg = if (darkTheme) WarningContentDark else WarningContentLight

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.screen_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                actions = {
                    IconButton(onClick = onResetDefaults) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_reset),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            AnimatedVisibility(
                visible = uiState.showMinSubscribedWarning,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = warningBg,
                    contentColor = warningFg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.min_subscribed_warning),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            DragClickChannelContent(
                subscribedChannels = uiState.subscribedChannels,
                unsubscribedChannels = uiState.unsubscribedChannels,
                canUnsubscribe = uiState.canUnsubscribe,
                onReorderSubscribed = onReorderSubscribed,
                onUnsubscribeChannel = onUnsubscribeChannel,
                onSubscribeChannel = onSubscribeChannel,
                onMinSubscribedViolation = onMinSubscribedViolation,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ChannelManagerScreenPreview() {
    DragClickViewTheme {
        ChannelManagerScreen(
            uiState = ChannelUiState(),
            onReorderSubscribed = { _, _ -> },
            onUnsubscribeChannel = {},
            onSubscribeChannel = {},
            onMinSubscribedViolation = {},
            onResetDefaults = {},
        )
    }
}
