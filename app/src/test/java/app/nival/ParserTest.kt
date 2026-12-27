package app.nival

import app.nival.assist.Ask
import app.nival.assist.Named
import app.nival.assist.Parser
import app.nival.assist.Relay
import app.nival.assist.Vessel
import app.nival.data.Seeds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserTest {
    private fun p(s: String) = Parser.parse(s, Seeds.sports.map { Named(it.id, it.name) }, Seeds.exercises.map { it.id to it.name }, Seeds.containers.map { Vessel(it.name, it.ml) })

    @Test fun `les phrases du cahier des charges sont comprises`() {
        assertEquals(Ask.Water(250), p("Ajoute 250 ml d’eau"))
        assertEquals(Ask.Night(22 * 60, 6 * 60 + 30), p("J’ai dormi de 22 h à 6 h 30"))
        assertEquals(Ask.Log("natation", 30, null), p("Enregistre ma séance de natation de 30 minutes"))
        assertEquals(Ask.Progress(1), p("Montre ma progression au développé couché"))
        assertEquals(Ask.CompareWeeks, p("Compare mes deux dernières semaines"))
        assertEquals(Ask.SleepAverage(30, "sur 30 jours"), p("Quelle est ma durée moyenne de sommeil ce mois-ci ?"))
        assertEquals(Ask.WeekSummary, p("Prépare un résumé de ma semaine")); assertEquals(Ask.WeekSummary, p("Fais le résumé de ma semaine"))
    }

    @Test fun `les variantes courantes aussi`() {
        assertEquals(Ask.Water(500), p("j'ai bu 0,5 L")); assertEquals(Ask.Water(330), p("note 33 cl")); assertEquals(Ask.Water(500, "Verre"), p("j'ai bu deux verres")); assertEquals(Ask.Water(500, "Gourde"), p("ajoute une gourde"))
        assertEquals(Ask.Night(23 * 60 + 15, 7 * 60), p("couché à 23h15, levé à 7h")); assertEquals(Ask.Log("course", 31, 6.2), p("course de 31 min, 6,2 km")); assertEquals(Ask.Log("velo", 90, null), p("1h30 de vélo"))
        assertEquals(Ask.Start("course", null), p("lance une course")); assertEquals(Ask.Undo, p("annule")); assertEquals(Ask.WaterToday, p("combien j'ai bu aujourd'hui ?")); assertEquals(Ask.LastNight, p("combien de temps j'ai dormi ?"))
    }

    @Test fun `une demande impossible n'enregistre rien`() {
        for (s in listOf("ajoute 9 litres d'eau", "j'ai dormi de 8 h à 7 h", "j'ai dormi de 27 h à 6 h", "natation", "raconte une blague", "ma progression")) assertTrue(s, p(s) is Ask.Unknown)
    }

    @Test fun `le relais n'accepte qu'une adresse chiffree`() { assertTrue(Relay.valid("https://exemple.fr/ia")); assertFalse(Relay.valid("http://exemple.fr")); assertFalse(Relay.valid("")); assertFalse(Relay.valid("https://")) }
}
