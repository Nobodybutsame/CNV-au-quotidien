package fr.cnvquotidien.app.data

import org.json.JSONArray
import org.json.JSONObject

/** Une réplique d'une discussion, avec son guide (reformulation en CNV, ou mise à la place de l'autre). */
data class Turn(
    val me: Boolean,
    val text: String = "",
    // Mes répliques : comment j'aurais pu le dire en CNV
    val obs: String = "",
    val feel: String = "",
    val need: String = "",
    val req: String = "",
    val rewrite: String = "",
    // Les répliques de l'autre : me mettre à sa place
    val oFeel: String = "",
    val oNeed: String = "",
    val oReq: String = "",
) {
    fun isBlank(): Boolean =
        listOf(text, obs, feel, need, req, rewrite, oFeel, oNeed, oReq).all { it.isBlank() }
}

/** Les répliques sont enregistrées dans la colonne « data » de la note, au format JSON. */
object DiscussionData {
    fun parse(json: String?): List<Turn> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                Turn(
                    me = o.optBoolean("me", true),
                    text = o.optString("text"),
                    obs = o.optString("obs"),
                    feel = o.optString("feel"),
                    need = o.optString("need"),
                    req = o.optString("req"),
                    rewrite = o.optString("rewrite"),
                    oFeel = o.optString("oFeel"),
                    oNeed = o.optString("oNeed"),
                    oReq = o.optString("oReq"),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun format(turns: List<Turn>): String {
        val array = JSONArray()
        for (t in turns) {
            array.put(
                JSONObject().apply {
                    put("me", t.me)
                    put("text", t.text)
                    put("obs", t.obs)
                    put("feel", t.feel)
                    put("need", t.need)
                    put("req", t.req)
                    put("rewrite", t.rewrite)
                    put("oFeel", t.oFeel)
                    put("oNeed", t.oNeed)
                    put("oReq", t.oReq)
                },
            )
        }
        return array.toString()
    }
}
