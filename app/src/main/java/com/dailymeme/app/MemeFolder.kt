package com.dailymeme.app

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document

data class Meme(val id: String, val uri: Uri, val mime: String, val name: String)

sealed interface Pick {
    data object NoFolder : Pick
    data object EmptyFolder : Pick
    data object AllSent : Pick
    data class Found(val meme: Meme, val unsentLeft: Int) : Pick
}

/** Reads the meme folder the user picked: pictures, GIFs and videos, including subfolders. */
object MemeFolder {
    private const val MAX_DEPTH = 10

    fun list(context: Context, tree: Uri): List<Meme> {
        val memes = mutableListOf<Meme>()
        collect(context, tree, DocumentsContract.getTreeDocumentId(tree), memes, depth = 0)
        return memes
    }

    private fun collect(context: Context, tree: Uri, folderId: String, out: MutableList<Meme>, depth: Int) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId)
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME)
        val subfolders = mutableListOf<String>()
        context.contentResolver.query(children, columns, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val mime = c.getString(1) ?: continue
                val name = c.getString(2) ?: ""
                if (name.startsWith(".")) continue // hidden files, thumbnails, trashed items
                when {
                    mime == Document.MIME_TYPE_DIR -> subfolders += id
                    mime.startsWith("image/") || mime.startsWith("video/") ->
                        out += Meme(id, DocumentsContract.buildDocumentUriUsingTree(tree, id), mime, name)
                }
            }
        }
        if (depth < MAX_DEPTH) {
            for (sub in subfolders) collect(context, tree, sub, out, depth + 1)
        }
    }

    /** Lists the folder, or returns null if there is no folder or access was lost. */
    fun listOrNull(context: Context, prefs: Prefs): List<Meme>? {
        val tree = prefs.folderUri ?: return null
        return try {
            list(context, tree)
        } catch (e: Exception) {
            null
        }
    }

    /** Looks up one meme directly, without scanning the whole folder. Null if it's gone. */
    fun find(context: Context, prefs: Prefs, id: String): Meme? {
        val tree = prefs.folderUri ?: return null
        return try {
            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
            val columns = arrayOf(Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME)
            context.contentResolver.query(uri, columns, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return null
                val mime = c.getString(0) ?: return null
                Meme(id, uri, mime, c.getString(1) ?: "")
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Picks a random meme that hasn't been sent yet, avoiding [exclude] if possible. */
    fun pickRandom(context: Context, prefs: Prefs, exclude: String? = null): Pick {
        val all = listOrNull(context, prefs) ?: return Pick.NoFolder
        if (all.isEmpty()) return Pick.EmptyFolder
        val sent = prefs.sentIds
        val unsent = all.filter { it.id !in sent }
        if (unsent.isEmpty()) return Pick.AllSent
        val candidates = unsent.filter { it.id != exclude }.ifEmpty { unsent }
        return Pick.Found(candidates.random(), unsent.size)
    }

    /** Human-readable folder name, e.g. "Pictures/Memes". */
    fun displayName(tree: Uri): String = try {
        DocumentsContract.getTreeDocumentId(tree).substringAfter(':').ifEmpty { "Internal storage" }
    } catch (e: Exception) {
        tree.toString()
    }
}
