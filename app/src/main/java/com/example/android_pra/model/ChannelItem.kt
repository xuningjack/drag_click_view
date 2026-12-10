package com.example.android_pra.model

import androidx.compose.runtime.Immutable
import java.io.Serializable

/**
 * 频道订阅项不可变数据模型（替代原 SubScribeBean）
 */
@Immutable
data class ChannelItem(
    val id: String,
    val name: String,
    val isSelected: Boolean = false,
) : Serializable
