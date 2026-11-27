package com.anto.fiches

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID

data class Deck(val id: String, val name: String, val color: Long)
data class Card(val id: String, val deck: String, val q: String, val a: String, val box: Int = 0, val due: Long = 0)

val DECK_COLORS = listOf(0xFF2F6BFFL, 0xFFFFD43BL, 0xFF3DDC97L, 0xFFFF7AB6L, 0xFF8B5CF6L, 0xFF22C3E6L)
private val INTERVALS = intArrayOf(0, 1, 3, 7, 14, 30, 60)

object Store {
    var decks by mutableStateOf(listOf<Deck>())
    var cards by mutableStateOf(listOf<Card>())
    var streak by mutableIntStateOf(0)
    var lastDay by mutableLongStateOf(-1L)
    private var file: File? = null
    private var app: Context? = null

    fun today(): Long = LocalDate.now().toEpochDay()
    fun shownStreak(): Int = if (lastDay >= today() - 1) streak else 0
    fun doneToday() = lastDay == today()
    fun due(deck: String? = null) = cards.filter { (deck == null || it.deck == deck) && it.due <= today() }
    fun deck(id: String) = decks.firstOrNull { it.id == id }

    fun load(c: Context) {
        val f = File(c.filesDir, "fiches.json"); file = f; app = c.applicationContext
        if (!f.exists()) { seed(); save(); return }
        runCatching {
            val o = JSONObject(f.readText())
            decks = o.getJSONArray("decks").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { d -> Deck(d.getString("id"), d.getString("name"), d.getLong("color")) } } }
            cards = o.getJSONArray("cards").let { a -> (0 until a.length()).map { a.getJSONObject(it).let { d -> Card(d.getString("id"), d.getString("deck"), d.getString("q"), d.getString("a"), d.optInt("box"), d.optLong("due")) } } }
            streak = o.optInt("streak"); lastDay = o.optLong("lastDay", -1L)
        }.onFailure { seed() }
    }

    fun save() {
        val f = file ?: return
        val o = JSONObject()
            .put("decks", JSONArray().apply { decks.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("color", it.color)) } })
            .put("cards", JSONArray().apply { cards.forEach { put(JSONObject().put("id", it.id).put("deck", it.deck).put("q", it.q).put("a", it.a).put("box", it.box).put("due", it.due)) } })
            .put("streak", streak).put("lastDay", lastDay)
        runCatching { f.writeText(o.toString()) }
        app?.let { ctx -> CoroutineScope(Dispatchers.Default).launch { runCatching { FichesWidget().updateAll(ctx) } } }
    }

    private fun seed() {
        val d = Deck("pc", "Physique-chimie · Solutions", DECK_COLORS[0])
        decks = listOf(d)
        cards = listOf(
            "Formule de la concentration en masse ?" to "Cm = m(soluté) / V(solution), en g/L",
            "Formule de la solubilité ?" to "s = m(max) / V(solvant), à une température donnée",
            "C’est quoi une solution saturée ?" to "Une solution où on ne peut plus dissoudre de soluté",
            "Facteur de dilution F ?" to "F = Cm(mère) / Cm(fille) = V(fille) / V(mère)",
            "On dilue 10 fois. Que devient Cm ?" to "Elle est divisée par 10",
            "Volume de solution mère à prélever ?" to "V(mère) = Cm(fille) × V(fille) / Cm(mère)",
            "Formule de la masse volumique ?" to "ρ = m / V, en g/mL ou kg/L",
            "Qu’est-ce qui se conserve lors d’une dilution ?" to "La masse de soluté",
        ).map { Card(UUID.randomUUID().toString(), d.id, it.first, it.second) }
    }

    fun grade(card: Card, ok: Boolean) {
        val box = if (ok) (card.box + 1).coerceAtMost(INTERVALS.size - 1) else 0
        val nd = today() + if (ok) INTERVALS[box] else 0
        cards = cards.map { if (it.id == card.id) it.copy(box = box, due = nd) else it }
        save()
    }

    fun finishSession() {
        val t = today()
        if (lastDay != t) { streak = if (lastDay == t - 1) streak + 1 else 1; lastDay = t; save() }
    }

    fun addDeck(name: String): String {
        val id = UUID.randomUUID().toString()
        decks = decks + Deck(id, name.trim().ifEmpty { "Nouveau paquet" }, DECK_COLORS[decks.size % DECK_COLORS.size])
        save(); return id
    }

    fun deleteDeck(id: String) { decks = decks.filter { it.id != id }; cards = cards.filter { it.deck != id }; save() }

    fun addCards(deck: String, list: List<Pair<String, String>>) {
        cards = cards + list.filter { it.first.isNotBlank() && it.second.isNotBlank() }.map { Card(UUID.randomUUID().toString(), deck, it.first.trim(), it.second.trim()) }
        save()
    }

    fun deleteCard(id: String) { cards = cards.filter { it.id != id }; save() }

    /** Lit des lignes « question :: réponse » (accepte aussi | et tabulation). */
    fun parse(text: String): List<Pair<String, String>> = text.lines().mapNotNull { raw ->
        val l = raw.trim().trimStart('-', '•', '*', ' ').replace(Regex("^\\d+[.)]\\s*"), "")
        val sep = listOf("::", " | ", "\t", " — ", " => ").firstOrNull { l.contains(it) } ?: return@mapNotNull null
        val i = l.indexOf(sep)
        val q = l.substring(0, i).trim().removePrefix("Q:").removePrefix("Q :").trim()
        val a = l.substring(i + sep.length).trim().removePrefix("R:").removePrefix("R :").trim()
        if (q.isEmpty() || a.isEmpty()) null else q to a
    }
}
