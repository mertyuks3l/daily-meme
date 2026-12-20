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

/** Reads the meme folder the user picked (pictures, GIFs and videos at its top level). */
object MemeFolder {

    fun list(context: Context, tree: Uri): List<Meme> {
        val treeId = DocumentsContract.getTreeDocumentId(tree)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME)
        val memes = mutableListOf<Meme>()
        context.contentResolver.query(children, columns, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val mime = c.getString(1) ?: continue
                val name = c.getString(2) ?: ""
                if (mime.startsWith("image/") || mime.startsWith("video/")) {
                    memes += Meme(id, DocumentsContract.buildDocumentUriUsingTree(tree, id), mime, name)
                }
            }
        }
        return memes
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

    fun find(context: Context, prefs: Prefs, id: String): Meme? =
        listOrNull(context, prefs)?.firstOrNull { it.id == id }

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
