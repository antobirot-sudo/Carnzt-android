package com.anto.carnet

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/* ================= Mise en page (Embellir) ================= */

data class Block(val type: String, val text: String = "", val term: String = "", val items: List<String> = emptyList())
data class Pretty(val title: String, val subtitle: String, val blocks: List<Block>, val byAi: Boolean)

fun localPretty(n: Note): Pretty {
    val out = mutableListOf<Block>()
    var list: MutableList<String>? = null
    var todo: MutableList<String>? = null
    fun flush() {
        list?.let { out += Block("list", items = it) }; todo?.let { out += Block("todo", items = it) }
        list = null; todo = null
    }
    for (raw in n.x.lines()) {
        val l = raw.trim()
        when {
            l.isEmpty() -> flush()
            Regex("^#{1,3}\\s").containsMatchIn(l) -> { flush(); out += Block("h", l.replace(Regex("^#+\\s"), "")) }
            Regex("^\\[ ?x?]\\s?", RegexOption.IGNORE_CASE).containsMatchIn(l) -> {
                list?.let { out += Block("list", items = it) }; list = null
                (todo ?: mutableListOf<String>().also { todo = it }).add(l.replace(Regex("^\\[ ?x?]\\s?", RegexOption.IGNORE_CASE), ""))
            }
            Regex("^[-•*]\\s").containsMatchIn(l) -> {
                todo?.let { out += Block("todo", items = it) }; todo = null
                (list ?: mutableListOf<String>().also { list = it }).add(l.replace(Regex("^[-•*]\\s"), ""))
            }
            else -> {
                flush()
                val i = l.indexOf(" : ")
                out += when {
                    l.startsWith("!") -> Block("key", l.removePrefix("!").trim())
                    l.startsWith(">") -> Block("quote", l.removePrefix(">").trim())
                    l.startsWith("=") -> Block("formula", l.removePrefix("=").trim())
                    i in 1..39 -> Block("def", l.substring(i + 3), l.substring(0, i))
                    else -> Block("p", l)
                }
            }
        }
    }
    flush()
    return Pretty(n.t.ifBlank { "Sans titre" }, "", out, false)
}

/* ================= Rangement (Organiser) ================= */

data class Move(val id: String, val folder: String, val why: String)
data class TagSug(val id: String, val tags: List<String>)
data class Merge(val a: String, val b: String, val why: String)
data class OrgResult(val moves: List<Move>, val tags: List<TagSug>, val merges: List<Merge>, val byAi: Boolean)

private val KW = listOf(
    "École" to Regex("physique|chimi|melange|masse volumique|densite|math|vecteur|fonction|equation|histoire|revolution|cours|exercice|exo |controle|bac|lycee|svt|philo|anglais|espagnol"),
    "Business" to Regex("webario|client|prospect|devis|site web|facture|ecom|vinted|vente|google ads"),
    "Sport" to Regex("sport|muscu|seance|gym|pompes|abdos|foot|entrainement"),
    "Course" to Regex("course|running|footing|km|fractionne|marathon|semi"),
)

fun localOrganize(s: AppState): OrgResult {
    val moves = mutableListOf<Move>(); val tags = mutableListOf<TagSug>(); val merges = mutableListOf<Merge>()
    for (n in s.notes) {
        val txt = norm(n.t + " " + n.x)
        KW.firstOrNull { it.second.containsMatchIn(txt) }?.let { (f, _) -> if (f != n.f) moves += Move(n.id, f, "Le contenu parle de ${f.lowercase()}") }
        val tg = mutableListOf<String>()
        if (Regex("exo|exercice").containsMatchIn(txt)) tg += "exercices"
        if (Regex("definition|retenir").containsMatchIn(txt) || n.x.contains(" : ")) tg += "cours"
        if (txt.contains("idee")) tg += "idées"
        if (n.x.contains("[]") || n.x.contains("[ ]")) tg += "à faire"
        if (n.x.lines().any { it.trim().startsWith("=") }) tg += "formules"
        val add = tg.filter { it !in n.tags }.take(3)
        if (add.isNotEmpty()) tags += TagSug(n.id, add)
    }
    fun words(n: Note) = norm(n.t).split(Regex("[^a-z0-9]+")).filter { it.length > 4 }.toSet()
    for (i in s.notes.indices) for (j in i + 1 until s.notes.size) {
        val a = s.notes[i]; val b = s.notes[j]
        val fa = moves.firstOrNull { it.id == a.id }?.folder ?: a.f; val fb = moves.firstOrNull { it.id == b.id }?.folder ?: b.f
        if (fa == fb && words(a).intersect(words(b)).isNotEmpty()) merges += Merge(a.id, b.id, "Même sujet")
    }
    return OrgResult(moves, tags, merges.take(3), false)
}

/* ================= Claude (clé API facultative) ================= */

object Ai {
    private const val MODEL = "claude-haiku-5-5"
    private fun prefs(c: Context) = c.getSharedPreferences("carnet", Context.MODE_PRIVATE)
    fun key(c: Context): String = prefs(c).getString("api_key", "") ?: ""
    fun setKey(c: Context, k: String) = prefs(c).edit().putString("api_key", k.trim()).apply()
    fun enabled(c: Context) = key(c).startsWith("sk-")

    class AiError(msg: String) : Exception(msg)

    suspend fun ask(c: Context, prompt: String, maxTokens: Int = 4000): String = withContext(Dispatchers.IO) {
        val con = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        con.requestMethod = "POST"; con.doOutput = true
        con.connectTimeout = 15000; con.readTimeout = 90000
        con.setRequestProperty("content-type", "application/json")
        con.setRequestProperty("x-api-key", key(c))
        con.setRequestProperty("anthropic-version", "2023-06-01")
        val body = JSONObject().put("model", MODEL).put("max_tokens", maxTokens)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        con.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = con.responseCode
        val txt = (if (code in 200..299) con.inputStream else con.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw AiError(when (code) { 401 -> "Clé API refusée"; 429 -> "Trop de demandes, réessaie"; 529, 503 -> "Claude est surchargé"; else -> "Erreur $code" })
        val arr = JSONObject(txt).getJSONArray("content")
        (0 until arr.length()).map { arr.getJSONObject(it) }.filter { it.optString("type") == "text" }.joinToString("") { it.optString("text") }
    }

    data class Msg(val user: Boolean, val text: String)

    /** Conversation sur une note, la réponse arrive morceau par morceau (onDelta). */
    suspend fun chat(c: Context, n: Note, history: List<Msg>, onDelta: (String) -> Unit) = withContext(Dispatchers.IO) {
        val con = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        con.requestMethod = "POST"; con.doOutput = true
        con.connectTimeout = 15000; con.readTimeout = 120000
        con.setRequestProperty("content-type", "application/json")
        con.setRequestProperty("x-api-key", key(c))
        con.setRequestProperty("anthropic-version", "2023-06-01")
        val sys = "Tu es Claude, intégré à Carnet, l’appli de notes et de tâches d’Antony. Il te parle d’une de ses notes. " +
            "Réponds en français, directement, sans préambule, en texte simple (listes avec « - » si utile, pas de titres markdown). " +
            "Si on te demande de réécrire la note, donne seulement le nouveau texte.\n\nNote « ${n.t} » (dossier ${n.f}) :\n${n.x}"
        val msgs = JSONArray()
        history.forEach { m -> msgs.put(JSONObject().put("role", if (m.user) "user" else "assistant").put("content", m.text)) }
        val body = JSONObject().put("model", MODEL).put("max_tokens", 2000).put("stream", true).put("system", sys).put("messages", msgs)
        con.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = con.responseCode
        if (code !in 200..299) throw AiError(when (code) { 401 -> "Clé API refusée"; 429 -> "Trop de demandes, réessaie"; 529, 503 -> "Claude est surchargé"; else -> "Erreur $code" })
        con.inputStream.bufferedReader().useLines { lines ->
            for (l in lines) {
                if (!l.startsWith("data:")) continue
                val o = runCatching { JSONObject(l.substring(5).trim()) }.getOrNull() ?: continue
                if (o.optString("type") == "content_block_delta") o.optJSONObject("delta")?.optString("text")?.takeIf { it.isNotEmpty() }?.let(onDelta)
                if (o.optString("type") == "message_stop") break
            }
        }
    }

    private fun json(t: String): JSONObject? = try { JSONObject(t.substring(t.indexOf('{'), t.lastIndexOf('}') + 1)) } catch (e: Exception) { null }

    suspend fun pretty(c: Context, n: Note): Pretty? {
        val prompt = """Tu mets en page une note pour qu'elle soit agréable à relire sur téléphone. Réponds UNIQUEMENT avec un objet JSON :
{"title": string, "subtitle": string (résumé en une phrase courte), "blocks": [...]}
Blocs autorisés : {"type":"h","text"}, {"type":"p","text"}, {"type":"def","term","text"}, {"type":"list","items":[string]}, {"type":"key","text"}, {"type":"formula","text"}, {"type":"todo","items":[string]}, {"type":"quote","text"}.
Règles : n'ajoute aucune information absente de la note, corrige l'orthographe, regroupe logiquement, français, texte brut sans markdown.

Note : ${JSONObject().put("titre", n.t).put("categorie", n.f).put("texte", n.x.take(8000))}"""
        val o = json(ask(c, prompt)) ?: return null
        val ok = setOf("h", "p", "def", "list", "key", "formula", "todo", "quote")
        val ba = o.optJSONArray("blocks") ?: return null
        val blocks = (0 until ba.length()).mapNotNull { i ->
            val b = ba.optJSONObject(i) ?: return@mapNotNull null
            val t = b.optString("type"); if (t !in ok) return@mapNotNull null
            val items = b.optJSONArray("items")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
            Block(t, b.optString("text"), b.optString("term"), items)
        }
        return if (blocks.isEmpty()) null else Pretty(o.optString("title", n.t), o.optString("subtitle"), blocks, true)
    }

    suspend fun organize(c: Context, s: AppState): OrgResult? {
        val notes = JSONArray().apply { s.notes.forEach { put(JSONObject().put("id", it.id).put("titre", it.t).put("categorie", it.f).put("tags", JSONArray(it.tags)).put("extrait", it.x.take(280))) } }
        val prompt = """Tu ranges les notes d'Anto. Catégories possibles (uniquement celles-ci) : ${JSONArray(CATS.map { it.n })}.
Notes : $notes
Réponds UNIQUEMENT en JSON : {"moves":[{"id","folder","why"}],"tags":[{"id","tags":[string]}],"merges":[{"a","b","why"}]}
moves : seulement les notes dans la mauvaise catégorie. tags : 1 à 3 étiquettes courtes en minuscules, utiles, seulement si elles manquent. merges : seulement deux notes qui traitent vraiment du même sujet. "why" : 8 mots maximum. Ne propose rien d'inutile."""
        val o = json(ask(c, prompt, 2000)) ?: return null
        val ids = s.notes.map { it.id }.toSet(); val cats = CATS.map { it.n }.toSet()
        fun arr(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
        return OrgResult(
            arr("moves").filter { it.optString("id") in ids && it.optString("folder") in cats && s.notes.first { n -> n.id == it.optString("id") }.f != it.optString("folder") }
                .map { Move(it.optString("id"), it.optString("folder"), it.optString("why")) },
            arr("tags").filter { it.optString("id") in ids }.map { t -> TagSug(t.optString("id"), t.optJSONArray("tags")?.let { a -> (0 until a.length()).map { a.optString(it).lowercase().removePrefix("#") } }?.filter { it.isNotBlank() }?.take(3) ?: emptyList()) }.filter { it.tags.isNotEmpty() },
            arr("merges").filter { it.optString("a") in ids && it.optString("b") in ids && it.optString("a") != it.optString("b") }.map { Merge(it.optString("a"), it.optString("b"), it.optString("why")) }.take(4),
            true,
        )
    }

    suspend fun edit(c: Context, n: Note, instruction: String): String {
        val prompt = """Tu modifies une note d'Anto selon sa consigne. Consigne : « $instruction »
Garde ce format simple : « ## » pour un intertitre, « - » pour une liste, « [] » pour une case à cocher, « ! » pour un point à retenir, « Mot : définition » pour une définition, « = » pour une formule.
Réponds UNIQUEMENT avec le nouveau texte de la note, sans titre, sans commentaire, sans balises de code.

Titre : ${n.t}
Texte actuel :
${n.x.take(10000)}"""
        return ask(c, prompt).trim().removePrefix("```").removeSuffix("```").trim()
    }

    fun editPromptForApp(n: Note, instruction: String) = """$instruction

Garde ce format : « ## » intertitre, « - » liste, « [] » case à cocher, « ! » à retenir, « Mot : définition », « = » formule. Réponds uniquement avec le nouveau texte de la note.

Titre : ${n.t}
${n.x}"""
}
