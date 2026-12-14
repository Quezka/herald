package io.github.quezka.herald.infra.llm

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.github.quezka.herald.application.ModelImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** copy picked `.task` file -> `filesDir/models/` ; ~0.5-3 GB -> slow */
class FileModelImporter(private val context: Context) : ModelImporter {
    override suspend fun import(uri: String): String = withContext(Dispatchers.IO) {
        val u = Uri.parse(uri)
        val name = context.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }?.replace(Regex("[^A-Za-z0-9._-]"), "_") ?: "model.task"
        val dir = File(context.filesDir, "models").apply { mkdirs() }
        // one model kept <- disk
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, name)
        context.contentResolver.openInputStream(u).use { input ->
            requireNotNull(input) { "cannot open file" }
            out.outputStream().use { input.copyTo(it, 1 shl 20) }
        }
        out.absolutePath
    }
}
