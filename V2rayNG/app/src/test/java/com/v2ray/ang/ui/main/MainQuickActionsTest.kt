package com.v2ray.ang.ui.main

import android.app.Application
import androidx.lifecycle.ViewModelStore
import com.v2ray.ang.dto.TestServiceMessage
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.enums.EConfigType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test
import org.mockito.kotlin.*

class MainQuickActionsTest {
    @Test fun arrowMenuStartsWithFullListThenMciIrancellAndAllOperators() {
        assertEquals(
            listOf(OperatorFilter.ALL, OperatorFilter.MCI, OperatorFilter.IRANCELL, OperatorFilter.ALL_OPERATORS),
            operatorMenuOptions().map { it.first }
        )
        assertEquals(4, operatorMenuOptions().map { it.first }.distinct().size)
    }

    // Same pinned coroutine-test boundary as the action-ordering test below.
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun automaticRefreshEventReloadsOpenListWithoutChangingFilterOrSelectedGuid() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val events = MutableSharedFlow<MainServiceEvent>(extraBufferCapacity = 1)
            val source = mock<MainDataSource>()
            whenever(source.mainServiceEvent).thenReturn(events)
            whenever(source.getSelectedSubscriptionId()).thenReturn("sub")
            whenever(source.getSelectServer()).thenReturn("old")
            whenever(source.getSubscriptions()).thenReturn(
                listOf(SubscriptionCache("sub", SubscriptionItem(remarks = "Subscription")))
            )
            whenever(source.getServerGuidList("sub")).thenReturn(listOf("old"))
            val profile = ProfileItem.create(EConfigType.VLESS).apply {
                remarks = "ایرانسل"; subscriptionId = "sub"
            }
            whenever(source.decodeServerConfig("old")).thenReturn(profile)
            whenever(source.decodeServerConfig("new")).thenReturn(profile)
            val vm = MainViewModel(mock<Application>(), source, dispatcher, dispatcher, dispatcher)
            store.put("main", vm)
            advanceUntilIdle()
            vm.onAction(MainAction.SelectOperatorFilter(OperatorFilter.IRANCELL))
            advanceUntilIdle()
            assertEquals(listOf("old"), vm.serverGroupState("sub").value.servers.map { it.guid })
            whenever(source.getServerGuidList("sub")).thenReturn(listOf("old", "new"))
            events.emit(MainServiceEvent.SubscriptionUpdated("sub"))
            advanceUntilIdle()
            assertEquals(listOf("old", "new"), vm.serverGroupState("sub").value.servers.map { it.guid })
            assertEquals("old", vm.uiState.value.selectedGuid)
            assertEquals(OperatorFilter.IRANCELL, vm.uiState.value.operatorFilter)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    // The coroutine-test dispatcher is needed to assert debounce and action ordering
    // without real sleeps. Reevaluate this opt-in when its scheduling API is stable.
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun filtersKeepGuidIdentityAndRealPingOnlyUsesVisibleServers() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = ViewModelStore()
        try {
            val source = mock<MainDataSource>()
            whenever(source.mainServiceEvent).thenReturn(emptyFlow())
            whenever(source.getSelectedSubscriptionId()).thenReturn("sub")
            whenever(source.getSelectServer()).thenReturn("mci")
            whenever(source.getIranDirectEnabled()).thenReturn(true)
            whenever(source.getSubscriptions()).thenReturn(
                listOf(SubscriptionCache("sub", SubscriptionItem(remarks = "Subscription")))
            )
            whenever(source.getServerGuidList("sub")).thenReturn(listOf("mci", "irancell", "all"))
            listOf(
                "mci" to "هلند_همراه_اول",
                "irancell" to "ترکیه_ایرانسل",
                "all" to "نروژ_همه_اپراتورها"
            ).forEach { (guid, remark) ->
                whenever(source.decodeServerConfig(guid)).thenReturn(
                    ProfileItem.create(EConfigType.VLESS).apply { remarks = remark; subscriptionId = "sub" }
                )
            }
            val vm = MainViewModel(mock<Application>(), source, dispatcher, dispatcher, dispatcher)
            store.put("main", vm)
            advanceUntilIdle()
            assertEquals(OperatorFilter.ALL, vm.uiState.value.operatorFilter)
            assertEquals(listOf("mci", "irancell", "all"), vm.serverGroupState("sub").value.servers.map { it.guid })
            vm.onAction(MainAction.SelectOperatorFilter(OperatorFilter.IRANCELL))
            advanceUntilIdle()
            assertEquals(listOf("irancell"), vm.serverGroupState("sub").value.servers.map { it.guid })
            assertEquals("mci", vm.uiState.value.selectedGuid)
            vm.onAction(MainAction.Search("["))
            advanceUntilIdle()
            assertEquals(listOf("irancell"), vm.serverGroupState("sub").value.servers.map { it.guid })
            vm.onAction(MainAction.TestRealAllServers)
            advanceUntilIdle()
            val request = argumentCaptor<TestServiceMessage>()
            verify(source).sendMsg2TestService(request.capture())
            assertEquals(listOf("irancell"), request.firstValue.serverGuids)
            assertFalse(request.firstValue.onlyTcp)
            vm.onAction(MainAction.CancelTesting)
            assertFalse(vm.uiState.value.isTesting)
            vm.onAction(MainAction.Search("no matching server"))
            advanceUntilIdle()
            assertTrue(vm.serverGroupState("sub").value.servers.isEmpty())
            clearInvocations(source)
            vm.onAction(MainAction.TestRealAllServers)
            advanceUntilIdle()
            verify(source, never()).sendMsg2TestService(any())
            vm.onAction(MainAction.Search(""))
            vm.onAction(MainAction.SelectOperatorFilter(OperatorFilter.ALL))
            advanceUntilIdle()
            assertEquals(listOf("mci", "irancell", "all"), vm.serverGroupState("sub").value.servers.map { it.guid })
            vm.onAction(MainAction.ToggleIranDirect)
            assertFalse(vm.uiState.value.iranDirectEnabled)
            verify(source).setIranDirectEnabled(false)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }
}
