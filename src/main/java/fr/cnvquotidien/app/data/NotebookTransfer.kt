package fr.cnvquotidien.app.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

/**
 * Export et import du carnet dans un fichier texte léger (JSON).
 * L'import ajoute les notes sans jamais effacer ni modifier celles qui existent déjà.
 * Un doublon (même identifiant, ou exactement le même contenu) n'est importé qu'une fois.
 */
object NotebookTransfer {
    class InvalidFileException : Exception()

    data class ImportResult(val added: Int, val skipped: Int)

    private const val FORMAT = "cnv-carnet"

    suspend fun export(db: CnvDatabase): String {
        val array = JSONArray()
        for (e in db.notebookDao().getAllOnce()) {
            array.put(
                JSONObject().apply {
                    put("uid", e.uid ?: "")
                    put("type", e.type)
                    put("title", e.title)
                    put("body", e.body)
                    put("observation", e.observation)
                    put("feeling", e.feeling)
                    put("need", e.need)
                    put("request", e.request)
                    put("category", e.category)
                    put("data", e.data ?: "")
                    put("exerciseId", e.exerciseId ?: "")
                    put("createdAt", e.createdAt)
                    put("updatedAt", e.updatedAt)
                },
            )
        }
        return JSONObject().apply {
            put("format", FORMAT)
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("notes", array)
        }.toString(2)
    }

    private fun contentKey(e: NotebookEntryEntity): String =
        listOf(e.type, e.title, e.body, e.observation, e.feeling, e.need, e.request, e.category, e.data.orEmpty())
            .joinToString("\u0001") { it.trim() }

    private fun isBlank(e: NotebookEntryEntity): Boolean =
        listOf(e.title, e.body, e.observation, e.feeling, e.need, e.request, e.data.orEmpty()).all { it.isBlank() }

    /** Le fichier est entièrement lu et vérifié avant la moindre écriture : tout ou rien. */
    suspend fun import(db: CnvDatabase, text: String): ImportResult {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw InvalidFileException()
        }
        if (root.optString("format") != FORMAT) throw InvalidFileException()
        val array = root.optJSONArray("notes") ?: throw InvalidFileException()

        val existing = db.notebookDao().getAllOnce()
        val knownUids = existing.mapNotNull { it.uid }.toMutableSet()
        val knownKeys = existing.map { contentKey(it) }.toMutableSet()
        val now = System.currentTimeMillis()

        val toInsert = ArrayList<NotebookEntryEntity>()
        var skipped = 0
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val entry = NotebookEntryEntity(
                type = when (o.optString("type")) {
                    "GUIDEE" -> "GUIDEE"
                    "DISCUSSION" -> "DISCUSSION"
                    else -> "LIBRE"
                },
                title = o.optString("title"),
                body = o.optString("body"),
                observation = o.optString("observation"),
                feeling = o.optString("feeling"),
                need = o.optString("need"),
                request = o.optString("request"),
                category = o.optString("category"),
                data = o.optString("data").ifBlank { null },
                exerciseId = o.optString("exerciseId").ifBlank { null },
                createdAt = o.optLong("createdAt", now),
                updatedAt = o.optLong("updatedAt", now),
                uid = o.optString("uid").ifBlank { null },
            )
            if (isBlank(entry)) continue
            val key = contentKey(entry)
            val uid = entry.uid
            if ((uid != null && uid in knownUids) || key in knownKeys) {
                skipped++
                continue
            }
            val finalUid = uid ?: UUID.randomUUID().toString()
            knownUids.add(finalUid)
            knownKeys.add(key)
            toInsert.add(entry.copy(uid = finalUid))
        }
        if (toInsert.isNotEmpty()) db.notebookDao().insertAll(toInsert)
        return ImportResult(added = toInsert.size, skipped = skipped)
    }
}
