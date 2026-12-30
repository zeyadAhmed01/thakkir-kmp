package com.thakkir.poc

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import com.thakkir.shared.Transfer
import com.thakkir.shared.data.*
import java.io.InputStream
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal fun documentIntent(export: Boolean) =
    Intent(if (export) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT).apply {
        type = if (export) "application/json" else "*/*"
        addCategory(Intent.CATEGORY_OPENABLE)
        putExtra(Intent.EXTRA_LOCAL_ONLY, true)
        if (export) putExtra(Intent.EXTRA_TITLE, "thakkir-backup.json")
    }

internal fun InputStream.readBackup(): String {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val size = read(buffer)
        if (size < 0) break
        require(size > 0 && out.size() + size <= MAX_BACKUP_BYTES)
        out.write(buffer, 0, size)
    }
    return out.toByteArray().decodeToString(throwOnInvalidSequence = true)
}

// Application-owned so a rotation neither interrupts the write nor applies a preview twice.
internal class BackupFiles(
    private val resolver: ContentResolver,
    private val store: SebhaCounter,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val current = MutableStateFlow<Transfer>(Transfer.Idle)
    val state = current.asStateFlow()

    private fun perform(task: suspend () -> Transfer) {
        if (current.value == Transfer.Busy) return
        current.value = Transfer.Busy
        scope.launch {
            current.value = try {
                withContext(Dispatchers.IO) { task() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Transfer.Result.Failure
            }
        }
    }

    fun cancel() { if (current.value != Transfer.Busy) current.value = Transfer.Idle }
    fun failed() { current.value = Transfer.Result.Failure }

    fun document(uri: Uri?, export: Boolean) {
        if (uri == null) return cancel()
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return failed()
        perform {
            val original = store.snapshot()
            if (export) {
                val bytes = original.exportJson().encodeToByteArray()
                checkNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                Transfer.Result.Exported
            } else {
                val input = checkNotNull(resolver.openInputStream(uri))
                try {
                    val text = input.use { it.readBackup() }
                    Transfer.Preview(reviewBackup(text, original))
                } catch (_: IllegalArgumentException) {
                    Transfer.Result.Invalid
                } catch (_: NoSuchElementException) {
                    Transfer.Result.Invalid
                } catch (_: java.nio.charset.CharacterCodingException) {
                    Transfer.Result.Invalid
                }
            }
        }
    }

    fun undo() = perform { Transfer.Preview(store.reviewUndo()) }

    fun confirm() {
        val preview = current.value as? Transfer.Preview ?: return
        perform {
            when {
                !store.applyReview(preview.review) -> Transfer.Result.Changed
                preview.review.source == Source.Undo -> Transfer.Result.Reverted
                else -> Transfer.Result.Restored
            }
        }
    }
}
