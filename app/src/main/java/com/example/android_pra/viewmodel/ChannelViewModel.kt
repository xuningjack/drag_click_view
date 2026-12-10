package com.example.android_pra.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.example.android_pra.model.ChannelItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 频道管理页不可变 UI 状态
 */
@Immutable
data class ChannelUiState(
    val subscribedChannels: List<ChannelItem> = defaultSubscribedChannels(),
    val unsubscribedChannels: List<ChannelItem> = defaultUnsubscribedChannels(),
    val showMinSubscribedWarning: Boolean = false,
    val warningTriggerCount: Int = 0,
) {
    val canUnsubscribe: Boolean
        get() = subscribedChannels.size > MIN_SUBSCRIBED_COUNT

    companion object {
        const val MIN_SUBSCRIBED_COUNT = 1

        fun defaultSubscribedChannels(): List<ChannelItem> = listOf(
            ChannelItem(id = "1", name = "car", isSelected = false),
            ChannelItem(id = "2", name = "train", isSelected = false),
            ChannelItem(id = "3", name = "boat", isSelected = true),
            ChannelItem(id = "4", name = "汽车资讯", isSelected = false),
            ChannelItem(id = "5", name = "高铁出行", isSelected = false),
            ChannelItem(id = "6", name = "航海探索", isSelected = false),
            ChannelItem(id = "7", name = "航空动态", isSelected = false),
        )

        fun defaultUnsubscribedChannels(): List<ChannelItem> = listOf(
            ChannelItem(id = "8", name = "骑行攻略", isSelected = false),
            ChannelItem(id = "9", name = "新能源", isSelected = false),
            ChannelItem(id = "10", name = "自驾游记", isSelected = false),
            ChannelItem(id = "11", name = "智能座舱", isSelected = false),
            ChannelItem(id = "12", name = "城市轨交", isSelected = false),
        )
    }
}

/**
 * 频道订阅与拖拽排序状态管理 ViewModel（单向数据流 UDF）
 */
class ChannelViewModel(
    initialState: ChannelUiState = ChannelUiState(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState)
    val uiState: StateFlow<ChannelUiState> = _uiState.asStateFlow()

    /**
     * 尝试触发最小订阅保护提示（当仅剩 1 个已订阅频道时调用）
     */
    fun triggerMinSubscribedWarning() {
        _uiState.update { state ->
            state.copy(
                showMinSubscribedWarning = true,
                warningTriggerCount = state.warningTriggerCount + 1,
            )
        }
    }

    /**
     * 将已订阅频道移至未订阅区
     * @return 是否成功移除（若仅剩 1 项则拦截并返回 false）
     */
    fun unsubscribeChannel(channelId: String): Boolean {
        val current = _uiState.value
        val target = current.subscribedChannels.firstOrNull { it.id == channelId } ?: return false
        if (!current.canUnsubscribe) {
            triggerMinSubscribedWarning()
            return false
        }
        _uiState.update { state ->
            val updatedSubscribed = state.subscribedChannels.filterNot { it.id == channelId }
            val movedItem = target.copy(isSelected = false)
            val updatedUnsubscribed = state.unsubscribedChannels + movedItem
            state.copy(
                subscribedChannels = updatedSubscribed,
                unsubscribedChannels = updatedUnsubscribed,
                showMinSubscribedWarning = false,
            )
        }
        return true
    }

    /**
     * 将未订阅频道添加至已订阅区末尾
     */
    fun subscribeChannel(channelId: String): Boolean {
        val current = _uiState.value
        val target = current.unsubscribedChannels.firstOrNull { it.id == channelId } ?: return false
        _uiState.update { state ->
            val updatedUnsubscribed = state.unsubscribedChannels.filterNot { it.id == channelId }
            val updatedSubscribed = state.subscribedChannels + target
            state.copy(
                subscribedChannels = updatedSubscribed,
                unsubscribedChannels = updatedUnsubscribed,
                showMinSubscribedWarning = false,
            )
        }
        return true
    }

    /**
     * 拖拽重排已订阅频道（与原 exchange 语义一致，具备严格边界保护）
     */
    fun reorderSubscribed(fromIndex: Int, toIndex: Int): Boolean {
        val currentList = _uiState.value.subscribedChannels
        if (fromIndex !in currentList.indices || toIndex !in currentList.indices || fromIndex == toIndex) {
            return false
        }
        _uiState.update { state ->
            val mutable = state.subscribedChannels.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            state.copy(
                subscribedChannels = mutable,
                showMinSubscribedWarning = false,
            )
        }
        return true
    }

    /**
     * 切换当前高亮选中的已订阅频道（对应原 setSelectedItem）
     */
    fun selectSubscribedChannel(channelId: String) {
        _uiState.update { state ->
            state.copy(
                subscribedChannels = state.subscribedChannels.map { item ->
                    item.copy(isSelected = item.id == channelId)
                },
            )
        }
    }

    /**
     * 清除警告提示
     */
    fun dismissWarning() {
        _uiState.update { it.copy(showMinSubscribedWarning = false) }
    }

    /**
     * 恢复默认频道列表与排序
     */
    fun resetDefaults() {
        _uiState.value = ChannelUiState()
    }
}
