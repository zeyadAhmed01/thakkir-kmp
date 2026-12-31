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

    @Test fun rollbackSurvivesFormatUpgrade() = runBlocking {
        val original = Snapshot(13, Preferences(AppLanguage.Arabic))
        val rollback = original.exportJson().replace("\"version\":3", "\"version\":1")
        val dao = MemoryDao(SebhaRow(count = 40, rollback = rollback))
        val store = SebhaCounter(dao)
        assertTrue(store.ready().canUndo)
        assertTrue(store.applyReview(store.reviewUndo()))
        assertEquals(original, store.snapshot())
        assertNull(dao.row?.rollback)
        store.close()
    }

    @Test fun independentProgressSurvivesBurstAndReopen() = runBlocking {
        val dao = MemoryDao(SebhaRow(count = 12))
        val store = SebhaCounter(dao)
        store.ready()
        repeat(80) { store.practice { it.step("counter/7").step("2026-01-01/am/d3", 3) } }
        store.practice { it.toggle("2026-01-01/Fajr/done").toggle("2026-01-01/Fajr/done")
            .put("last", "114:5").toggle("bookmark/114:5").toggle("read/114:5") }
        store.close()
        val opened = SebhaCounter(dao)
        assertEquals(12L, opened.ready().count)
        val saved = opened.snapshot().preferences.practice
        assertEquals(80L, saved.count("counter/7"))
        assertEquals(3L, saved.count("2026-01-01/am/d3"))
        assertNull(saved["2026-01-01/Fajr/done"])
        assertEquals("1", saved["bookmark/114:5"])
        assertEquals("114:5", saved["last"])
        opened.close()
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
