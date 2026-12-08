package com.asistentevoz.app

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File

data class Note(val id: Long, val text: String, val createdAt: Long)

/** Notas guardadas en un archivo JSON privado de la app (no salen del teléfono). */
class NotesRepository(context: Context) {
    private val file = File(context.filesDir, "notas.json")

    @Synchronized
    fun all(): List<Note> {
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText())
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                Note(o.getLong("id"), o.getString("text"), o.getLong("createdAt"))
            }
        } catch (e: JSONException) {
            // No perder las notas: se aparta el archivo dañado y se empieza uno nuevo.
            Log.e(TAG, "notas.json dañado; se guarda una copia", e)
            file.renameTo(File(file.parentFile, "notas-danado-${System.currentTimeMillis()}.json"))
            emptyList()
        }
    }

    @Synchronized
    fun add(text: String): Note {
        val current = all()
        val now = System.currentTimeMillis()
        val id = maxOf(now, (current.maxOfOrNull { it.id } ?: 0L) + 1)
        val note = Note(id, text, now)
        write(listOf(note) + current)
        return note
    }

    @Synchronized
    fun delete(id: Long) = write(all().filterNot { it.id == id })

    private fun write(notes: List<Note>) {
        val array = JSONArray()
        notes.forEach { array.put(JSONObject().put("id", it.id).put("text", it.text).put("createdAt", it.createdAt)) }
        val tmp = File(file.parentFile, "notas.json.tmp")
        tmp.writeText(array.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(array.toString())
            tmp.delete()
        }
    }

    private companion object {
        const val TAG = "NotesRepository"
    }
}
