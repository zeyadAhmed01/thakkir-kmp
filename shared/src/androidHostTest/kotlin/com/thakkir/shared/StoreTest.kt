package com.thakkir.shared

import com.thakkir.shared.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.*

class StoreTest {
    private class MemoryDao(var row: SebhaRow? = null) : SebhaDao {
        var fail = false
        override suspend fun read() = row
        override suspend fun save(row: SebhaRow) {
            check(!fail)
            this.row = row
        }
        override suspend fun updateCount(value: Long): Int {
            check(!fail)
            row = row?.copy(count = value) ?: return 0
            return 1
        }
    }

    private suspend fun SebhaCounter.ready() = withTimeout(5000) {
        state.first { it is CounterState.Ready } as CounterState.Ready
    }

    @Test fun preExistingCounterKeepsItsLanguageAndSettings() = runBlocking {
        val dao = MemoryDao(SebhaRow(count = 41))
        val first = SebhaCounter(dao, Preferences(AppLanguage.Arabic))
        assertEquals(41L, first.ready().count)
        repeat(100) { first.increment() }
        first.theme(Theme.Dark)
        first.largeText(true)
        first.close()
        val second = SebhaCounter(dao)
        assertEquals(141L, second.ready().count)
        assertEquals(Preferences(AppLanguage.Arabic, Theme.Dark, true), second.snapshot().preferences)
        second.close()
    }

    @Test fun stalePreviewIsRejectedAndRollbackSurvivesReopen() = runBlocking {
        val dao = MemoryDao()
        val store = SebhaCounter(dao)
        val initial = store.ready().snapshot()
        val raw = """{"version":2,"state":{"sebhaProgress":{"3":72},"history":[]}}"""
        val stale = reviewBackup(raw, initial)
        store.increment()
        assertFalse(store.applyReview(stale))
        val before = store.snapshot()
        assertEquals(1L, before.count)
        assertTrue(store.applyReview(reviewBackup(raw, before)))
        assertEquals(72L, store.snapshot().count)
        store.close()
        val reopened = SebhaCounter(dao)
        assertTrue(reopened.ready().canUndo)
        assertEquals(raw, reopened.snapshot().legacy)
        assertTrue(reopened.applyReview(reopened.reviewUndo()))
        reopened.close()
        val final = SebhaCounter(dao)
        assertEquals(before, final.ready().snapshot())
        assertFalse(final.ready().canUndo)
        final.close()
    }

    @Test fun failedWriteLeavesStoredDataIntactAndRetryRecovers() = runBlocking {
        val dao = MemoryDao()
        val store = SebhaCounter(dao)
        val before = store.ready().snapshot()
        val original = dao.row
        dao.fail = true
        assertFalse(store.applyReview(reviewBackup("""{"sebhaProgress":{"3":100}}""", before)))
        assertEquals(CounterState.StorageError, store.state.value)
        assertEquals(original, dao.row)
        dao.fail = false
        store.retry()
        assertEquals(before, store.ready().snapshot())
        store.close()
    }
}
