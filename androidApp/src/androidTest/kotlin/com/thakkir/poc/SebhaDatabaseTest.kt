package com.thakkir.poc

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.thakkir.shared.data.CounterState
import com.thakkir.shared.data.SebhaCounter
import com.thakkir.shared.data.createSebhaCounter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SebhaDatabaseTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private suspend fun withStore(name: String, expected: Long, test: (SebhaCounter) -> Unit = {}) {
        val store = createSebhaCounter(context, name)
        try {
            val initial = withTimeout(15000) { store.state.first { it !is CounterState.Loading } }
            assertEquals(CounterState.Ready(expected), initial)
            test(store)
        } finally {
            store.close()
        }
    }

    @Test
    fun migratesV1AndDrainsQueuedActionsInOrder() = runBlocking {
        val name = "migration-${UUID.randomUUID()}.db"
        try {
            val asset = "com.thakkir.shared.data.SebhaDatabase/1.json"
            val v1 = instrumentation.context.assets.open(asset).bufferedReader().use {
                JSONObject(it.readText()).getJSONObject("database")
            }
            val table = v1.getJSONArray("entities").getJSONObject(0)
            val sql = table.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName"))
            val path = context.getDatabasePath(name)
            path.parentFile?.mkdirs()
            BundledSQLiteDriver().open(path.absolutePath).use { db ->
                db.execSQL(sql)
                val setup = v1.getJSONArray("setupQueries")
                for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
                db.execSQL("INSERT INTO counter (id, count) VALUES (1, 41)")
                db.execSQL("PRAGMA user_version = 1")
            }
            withStore(name, 41) { store -> repeat(100) { store.increment() } }
            withStore(name, 141) { store ->
                repeat(10) { store.increment() }
                store.reset()
                repeat(5) { store.increment() }
            }
            withStore(name, 5) { it.reset() }
            withStore(name, 0)
        } finally {
            context.deleteDatabase(name)
            context.getDatabasePath("$name.lck").delete()
        }
    }
}
