package app.nival.assist

import app.nival.data.Json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pont facultatif vers une IA. L'app n'embarque aucune clé : elle parle à un relais choisi par l'utilisateur, qui garde
 * la clé de son côté. Contrat : POST {question, contexte} → {reponse}. Rien n'est appelé tant que l'adresse est vide.
 */
object Relay {
    @Serializable private data class Out(val question: String, val contexte: Map<String, String>)
    @Serializable private data class In(val reponse: String = "")

    fun valid(url: String) = runCatching { URL(url) }.getOrNull()?.let { it.protocol == "https" && it.host.isNotBlank() } == true

    suspend fun ask(url: String, question: String, context: Map<String, String>): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(valid(url)) { "L’adresse du relais doit commencer par https://" }
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"; c.connectTimeout = 10_000; c.readTimeout = 40_000; c.doOutput = true; c.instanceFollowRedirects = false
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(Json.encodeToString(Out(question.take(600), context)).toByteArray()) }
                check(c.responseCode == 200) { "Le relais a répondu ${c.responseCode}." }
                val text = c.inputStream.bufferedReader().use { r -> CharArray(20_000).let { b -> val n = r.read(b); if (n > 0) String(b, 0, n) else "" } }
                Json.decodeFromString<In>(text).reponse.ifBlank { error("Réponse vide.") }.take(4_000)
            } finally { c.disconnect() }
        }
    }
}
