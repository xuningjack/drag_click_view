package com.example.android_pra

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.android_pra.ui.screen.ChannelManagerRoute
import com.example.android_pra.ui.theme.DragClickViewTheme
import com.example.android_pra.viewmodel.ChannelViewModel

/**
 * 现代 Jetpack Compose 入口 Activity
 * 兼容 Android 7.0 (API 24) 至 Android 17 (API 37)，全面适配 Edge-to-Edge 与深色模式
 */
class MainActivity : ComponentActivity() {

    private val channelViewModel: ChannelViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DragClickViewTheme {
                ChannelManagerRoute(viewModel = channelViewModel)
            }
        }
    }
}
