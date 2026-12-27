package app.nival.assist

import java.text.Normalizer

/** Ce que l'on a compris d'une phrase. Rien n'est enregistré ici : l'exécution est ailleurs, et réversible. */
sealed interface Ask {
    data class Water(val ml: Int, val container: String = "") : Ask
    data class Night(val bedMin: Int, val wakeMin: Int, val nap: Boolean = false) : Ask
    data class Log(val sportId: String, val minutes: Int, val km: Double?) : Ask
    data class Start(val sportId: String, val minutes: Int?) : Ask
    data class Progress(val exerciseId: Long) : Ask
    data class SleepAverage(val days: Int, val label: String) : Ask
    data object WaterToday : Ask
    data object CompareWeeks : Ask
    data object WeekSummary : Ask
    data object LastNight : Ask
    data object Undo : Ask
    data object Help : Ask
    data class Unknown(val reason: String) : Ask
}

data class Named(val id: String, val name: String)
data class Vessel(val name: String, val ml: Int)

object Parser {
    fun plain(s: String): String = Normalizer.normalize(s.lowercase().replace('’', '\''), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace("œ", "oe").replace(Regex("\\s+"), " ").trim()

    private val NUM = mapOf(
        "un quart" to 0.25, "un demi" to 0.5, "une demi" to 0.5, "demi" to 0.5, "une" to 1.0, "un" to 1.0, "deux" to 2.0, "trois" to 3.0,
        "quatre" to 4.0, "cinq" to 5.0, "dix" to 10.0, "quinze" to 15.0, "vingt" to 20.0, "trente" to 30.0, "quarante-cinq" to 45.0, "quarante" to 40.0,
    )
    private val ALIAS = mapOf(
        "course" to listOf("course", "couru", "footing", "jogging", "running", "courir"), "muscu" to listOf("musculation", "muscu"),
        "natation" to listOf("natation", "nage", "piscine", "nager"), "velo" to listOf("velo", "cyclisme", "roule"), "escalade" to listOf("escalade", "grimpe", "bloc"),
        "boxe" to listOf("boxe"), "ski" to listOf("ski", "skie"), "marche" to listOf("marche", "rando", "randonnee", "marcher"), "mobilite" to listOf("mobilite", "etirement", "etirements", "souplesse"),
    )
    /** « 22 h », « 22h30 », « 22:30 », « 6 heures 30 ». */
    private const val HOUR = "(\\d{1,2})\\s*(?:h(?:eures?)?|:)\\s*(\\d{2})?"

    fun parse(text: String, sports: List<Named>, exercises: List<Pair<Long, String>>, vessels: List<Vessel>): Ask {
        val t = plain(text)
        if (t.isBlank()) return Ask.Help
        if (Regex("^(annule|annuler|retire ca|efface ca|supprime ca)").containsMatchIn(t)) return Ask.Undo
        if (Regex("\\b(aide|que peux-tu|que sais-tu|quoi faire)\\b").containsMatchIn(t)) return Ask.Help

        night(t)?.let { return it }
        val asking = Regex("^(quel|quelle|combien|est-ce|montre|compare|affiche|donne|prepare|resume)").containsMatchIn(t) || t.endsWith("?")

        if (Regex("\\bprogres(sion|se|ser)?\\b").containsMatchIn(t)) {
            val e = exercises.map { it.first to plain(it.second) }.filter { (_, n) -> matches(t, n) }.maxByOrNull { it.second.length }
            return if (e != null) Ask.Progress(e.first) else Ask.Unknown("De quel exercice veux-tu voir la progression ? Par exemple « ma progression au développé couché ».")
        }
        if (t.contains("compar") && t.contains("semaine")) return Ask.CompareWeeks
        if (Regex("\\b(resume|bilan)\\b").containsMatchIn(t)) return Ask.WeekSummary
        if (Regex("\\b(sommeil|dormi|dors|nuits?)\\b").containsMatchIn(t) && asking) return when {
            Regex("mois|30 jours|trente jours").containsMatchIn(t) -> Ask.SleepAverage(30, "sur 30 jours")
            t.contains("90") || t.contains("trimestre") || t.contains("3 mois") -> Ask.SleepAverage(90, "sur 90 jours")
            t.contains("14") || t.contains("deux semaines") || t.contains("quinze") -> Ask.SleepAverage(14, "sur 14 jours")
            t.contains("semaine") || t.contains("moyenne") || t.contains("7 jours") -> Ask.SleepAverage(7, "sur 7 jours")
            else -> Ask.LastNight
        }
        if (asking && Regex("\\b(eau|bu|hydrat|boire)").containsMatchIn(t)) return Ask.WaterToday
        water(t, vessels)?.let { return it }

        val sport = sports.firstOrNull { s -> (ALIAS[s.id].orEmpty() + plain(s.name)).any { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(t) } }
        val min = minutes(t)
        val km = Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:km|kilometres?)\\b").find(t)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
        if (sport != null) {
            if (Regex("^(lance|demarre|commence|c'est parti|on part)").containsMatchIn(t)) return Ask.Start(sport.id, min)
            if (min != null && min in 1..1440) return Ask.Log(sport.id, min, km)
            if (!asking) return Ask.Unknown("Combien de temps a duré la séance de ${sport.name.lowercase()} ?")
        }
        return Ask.Unknown("Je n'ai pas compris cette demande.")
    }

    private fun matches(t: String, name: String): Boolean = t.contains(name) || name.split(" ").filter { it.length > 3 }.let { w -> w.isNotEmpty() && w.all { t.contains(it) } }

    private fun night(t: String): Ask? {
        val nap = t.contains("sieste")
        if (!nap && !Regex("dormi|couche|dodo|sommeil|nuit").containsMatchIn(t)) return null
        val m = Regex("(?:de|a|vers|entre)\\s*$HOUR.*?(?:a|jusqu'a|et|reveil\\w*|leve\\w*)\\s*(?:a\\s*)?$HOUR").find(t) ?: return null
        val (h1, m1, h2, m2) = m.destructured
        val a = h1.toInt() * 60 + (m1.toIntOrNull() ?: 0); val b = h2.toInt() * 60 + (m2.toIntOrNull() ?: 0)
        if (a >= 1440 || b >= 1440 || m1.toIntOrNull().let { it != null && it > 59 } || m2.toIntOrNull().let { it != null && it > 59 }) return Ask.Unknown("Ces heures ne sont pas valides.")
        val span = (b - a + 1440) % 1440
        if (span == 0 || span > 16 * 60) return Ask.Unknown("Cette nuit durerait ${span / 60} h : vérifie les heures.")
        return Ask.Night(a, b, nap)
    }

    private fun water(t: String, vessels: List<Vessel>): Ask? {
        val about = Regex("\\b(eau|bu|bois|boire|hydrat\\w*|ajoute|note|verse)\\b").containsMatchIn(t)
        Regex("(\\d+(?:[.,]\\d+)?)\\s*(ml|millilitres?|cl|centilitres?|l|litres?)\\b").find(t)?.let {
            val v = it.groupValues[1].replace(',', '.').toDouble()
            val ml = when (it.groupValues[2][0]) { 'm' -> v; 'c' -> v * 10; else -> v * 1000 }.toInt()
            return if (ml in 10..3000) Ask.Water(ml) else Ask.Unknown("$ml ml en une fois, c'est hors des valeurs acceptées (10 à 3 000 ml).")
        }
        Regex("\\b(un demi|une demi|demi|un quart de)[- ]?litre").find(t)?.let { return Ask.Water(if (it.value.contains("quart")) 250 else 500) }
        if (!about) return null
        val v = vessels.map { it to plain(it.name) }.firstOrNull { (_, n) -> Regex("\\b${Regex.escape(n)}s?\\b").containsMatchIn(t) } ?: return null
        val n = Regex("(\\d+|un|une|deux|trois|quatre)\\s+${Regex.escape(v.second)}").find(t)?.groupValues?.get(1)?.let { it.toIntOrNull() ?: NUM[it]?.toInt() } ?: 1
        val ml = v.first.ml * n
        return if (ml <= 3000) Ask.Water(ml, v.first.name) else Ask.Unknown("$ml ml en une fois, c'est hors des valeurs acceptées (10 à 3 000 ml).")
    }

    fun minutes(t: String): Int? {
        Regex("(\\d+)\\s*h(?:eures?)?\\s*(\\d{1,2})?\\b").find(t)?.let { return it.groupValues[1].toInt() * 60 + (it.groupValues[2].toIntOrNull() ?: 0) }
        Regex("(\\d+)\\s*(?:min|minutes?|mn)\\b").find(t)?.let { return it.groupValues[1].toInt() }
        if (t.contains("heure et demie")) return 90
        if (Regex("\\b(demi|demie)[- ]heure").containsMatchIn(t)) return 30
        if (t.contains("trois quarts d'heure")) return 45
        if (t.contains("quart d'heure")) return 15
        if (t.contains("une heure")) return 60
        return NUM.entries.sortedByDescending { it.key.length }.firstOrNull { Regex("\\b${it.key} minutes?").containsMatchIn(t) }?.value?.toInt()
    }
}
