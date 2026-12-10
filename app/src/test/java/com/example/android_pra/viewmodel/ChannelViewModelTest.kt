package com.example.android_pra.viewmodel

import com.example.android_pra.model.ChannelItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelViewModelTest {

    @Test
    fun initialState_containsLegacyChannelsAndValidCounts() {
        val viewModel = ChannelViewModel()
        val state = viewModel.uiState.value

        assertEquals(7, state.subscribedChannels.size)
        assertEquals(5, state.unsubscribedChannels.size)
        assertTrue(state.subscribedChannels.any { it.name == "car" })
        assertTrue(state.subscribedChannels.any { it.name == "train" })
        assertTrue(state.subscribedChannels.any { it.name == "boat" && it.isSelected })
        assertTrue(state.canUnsubscribe)
    }

    @Test
    fun unsubscribeAndSubscribe_movesItemAcrossSections() {
        val viewModel = ChannelViewModel()

        val removed = viewModel.unsubscribeChannel("3")
        assertTrue(removed)
        assertEquals(6, viewModel.uiState.value.subscribedChannels.size)
        assertEquals(6, viewModel.uiState.value.unsubscribedChannels.size)
        assertEquals("3", viewModel.uiState.value.unsubscribedChannels.last().id)
        assertFalse(viewModel.uiState.value.unsubscribedChannels.last().isSelected)

        val addedBack = viewModel.subscribeChannel("3")
        assertTrue(addedBack)
        assertEquals(7, viewModel.uiState.value.subscribedChannels.size)
        assertEquals("3", viewModel.uiState.value.subscribedChannels.last().id)
    }

    @Test
    fun unsubscribeLastChannel_isBlockedAndShowsWarning() {
        val singleState = ChannelUiState(
            subscribedChannels = listOf(ChannelItem(id = "1", name = "car", isSelected = true)),
            unsubscribedChannels = listOf(ChannelItem(id = "2", name = "train")),
        )
        val viewModel = ChannelViewModel(initialState = singleState)

        assertFalse(viewModel.uiState.value.canUnsubscribe)
        val result = viewModel.unsubscribeChannel("1")

        assertFalse(result)
        assertEquals(1, viewModel.uiState.value.subscribedChannels.size)
        assertTrue(viewModel.uiState.value.showMinSubscribedWarning)
        assertEquals(1, viewModel.uiState.value.warningTriggerCount)
    }

    @Test
    fun reorderSubscribed_movesItemAccuratelyAcrossRowsAndGuardsBounds() {
        val viewModel = ChannelViewModel()

        // 模拟 3 列网格中，第 0 项跨行拖拽到第 5 项（第 2 行第 3 列）
        val movedForward = viewModel.reorderSubscribed(fromIndex = 0, toIndex = 5)
        assertTrue(movedForward)
        assertEquals(
            listOf("2", "3", "4", "5", "6", "1", "7"),
            viewModel.uiState.value.subscribedChannels.map { it.id },
        )

        // 反向跨行拖拽回第 1 项
        val movedBackward = viewModel.reorderSubscribed(fromIndex = 5, toIndex = 1)
        assertTrue(movedBackward)
        assertEquals(
            listOf("2", "1", "3", "4", "5", "6", "7"),
            viewModel.uiState.value.subscribedChannels.map { it.id },
        )

        // 越界与同索引保护
        assertFalse(viewModel.reorderSubscribed(-1, 2))
        assertFalse(viewModel.reorderSubscribed(0, 99))
        assertFalse(viewModel.reorderSubscribed(2, 2))
    }

    @Test
    fun resetDefaults_restoresOriginalOrderAndClearsWarning() {
        val viewModel = ChannelViewModel()
        viewModel.unsubscribeChannel("1")
        viewModel.reorderSubscribed(0, 3)
        viewModel.triggerMinSubscribedWarning()

        viewModel.resetDefaults()
        val state = viewModel.uiState.value
        assertEquals(ChannelUiState.defaultSubscribedChannels(), state.subscribedChannels)
        assertEquals(ChannelUiState.defaultUnsubscribedChannels(), state.unsubscribedChannels)
        assertFalse(state.showMinSubscribedWarning)
    }
}
