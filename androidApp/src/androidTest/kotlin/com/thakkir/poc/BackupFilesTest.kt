package com.thakkir.poc

import android.content.ContentValues
import android.content.Intent
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.thakkir.shared.AppLanguage
import com.thakkir.shared.Transfer
import com.thakkir.shared.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class BackupFilesTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun picksLocalDocumentsWithoutStoragePermission() {
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, documentIntent(false).action)
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, documentIntent(true).action)
        for (export in listOf(false, true)) assertTrue(documentIntent(export).getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false))
        assertTrue(runCatching { byteArrayOf(0xC0.toByte(), 0x80.toByte()).inputStream().readBackup() }.isFailure)
        assertTrue(runCatching { ByteArray(MAX_BACKUP_BYTES + 1).inputStream().readBackup() }.isFailure)
    }

    @Test @SdkSuppress(minSdkVersion = 29)
    fun previewApplyReopenUndoAndExport() = runBlocking {
        val name = "restore-${UUID.randomUUID()}.db"
        val resolver = app.contentResolver
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.json")
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        var store = createSebhaCounter(app, name, Preferences(AppLanguage.Arabic))
        val legacy = """{"version":2,"state":{"sebhaProgress":{"3":47,"1":10},"tasks":[],"theme":"dark"}}"""
        fun write(text: String) = checkNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(text.toByteArray()) }
        suspend fun ready(count: Long) = withTimeout(10000) {
            store.state.first { it is CounterState.Ready && it.count == count }
        }
        suspend fun done(files: BackupFiles) = withTimeout(10000) { files.state.first { it != Transfer.Busy } }
        try {
            ready(0)
            store.increment()
            ready(1)
            val original = store.snapshot()
            val files = BackupFiles(resolver, store)
            write("broken")
            files.document(uri, false)
            assertEquals(Transfer.Result.Invalid, done(files))
            assertEquals(original, store.snapshot())
            write(legacy)
            files.document(uri, false)
            assertTrue(done(files) is Transfer.Preview)
            files.cancel()
            assertEquals(original, store.snapshot())
            files.document(uri, false)
            assertTrue(done(files) is Transfer.Preview)
            store.increment()
            ready(2)
            files.confirm()
            assertEquals(Transfer.Result.Changed, done(files))
            val before = store.snapshot()
            files.document(uri, false)
            assertTrue(done(files) is Transfer.Preview)
            files.confirm()
            assertEquals(Transfer.Result.Restored, done(files))
            assertEquals(47L, store.snapshot().count)
            assertEquals(Theme.Dark, store.snapshot().preferences.theme)
            assertEquals(legacy, store.snapshot().legacy)
            assertEquals(legacy, resolver.openInputStream(uri)!!.use { it.readBackup() })
            files.document(uri, true)
            assertEquals(Transfer.Result.Exported, done(files))
            val exported = resolver.openInputStream(uri)!!.use { it.readBackup() }
            assertEquals(store.snapshot(), reviewBackup(exported, before).after)
            store.close()
            store = createSebhaCounter(app, name)
            ready(47)
            val reopened = BackupFiles(resolver, store)
            reopened.undo()
            assertTrue(done(reopened) is Transfer.Preview)
            reopened.confirm()
            assertEquals(Transfer.Result.Reverted, done(reopened))
            assertEquals(before, store.snapshot())
            store.close()
            store = createSebhaCounter(app, name)
            ready(2)
            assertEquals(before, store.snapshot())
            assertFalse((store.state.value as CounterState.Ready).canUndo)
        } finally {
            store.close()
            app.deleteDatabase(name)
            app.getDatabasePath("$name.lck").delete()
            resolver.delete(uri, null, null)
        }
    }
}
