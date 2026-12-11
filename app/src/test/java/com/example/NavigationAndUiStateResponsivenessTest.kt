package com.example

import com.example.ui.components.VizmoFormFactor
import com.example.ui.components.resolveVizmoLayoutMetrics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NavigationAndUiStateResponsivenessTest {

    private fun <T> Flow<Result<T>>.withImmediateDefault(defaultValue: T): Flow<Result<T>> =
        onStart { emit(Result.success(defaultValue)) }
            .catch { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                emit(Result.failure(error))
            }

    @Test
    fun combineWithImmediateDefault_neverBlocksUiTabUpdatesWhenRemoteFlowStalls() = runBlocking {
        val activeTabFlow = MutableStateFlow("HOME")
        // Simulates a remote Firestore listener that never emits on an offline/stalled mobile connection
        val stalledRemoteFlow: Flow<Result<List<String>>> = flow {
            kotlinx.coroutines.awaitCancellation()
        }

        val combinedUiFlow = combine(
            activeTabFlow,
            stalledRemoteFlow.withImmediateDefault(emptyList())
        ) { tab, remote ->
            tab to remote.getOrDefault(emptyList())
        }

        assertEquals("HOME" to emptyList<String>(), withTimeout(1000L) { combinedUiFlow.first() })

        activeTabFlow.value = "SHORTS"
        assertEquals("SHORTS" to emptyList<String>(), withTimeout(1000L) { combinedUiFlow.first { it.first == "SHORTS" } })

        activeTabFlow.value = "CREATE"
        assertEquals("CREATE" to emptyList<String>(), withTimeout(1000L) { combinedUiFlow.first { it.first == "CREATE" } })

        activeTabFlow.value = "YOU"
        assertEquals("YOU" to emptyList<String>(), withTimeout(1000L) { combinedUiFlow.first { it.first == "YOU" } })
    }

    @Test
    fun mobileLayoutMetrics_usesBottomNavigationBar() {
        val metrics = resolveVizmoLayoutMetrics(widthDp = 412, isSidebarExpanded = false)
        assertEquals(VizmoFormFactor.MOBILE, metrics.formFactor)
        assertFalse(metrics.useSidebar)
        assertEquals(1, metrics.gridColumns)
    }
}
