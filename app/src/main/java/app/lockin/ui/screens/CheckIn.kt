package app.lockin.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.lockin.data.Photos
import app.lockin.data.Planner
import app.lockin.data.fr
import app.lockin.ui.AppVm
import app.lockin.ui.Clock
import app.lockin.ui.Ui
import app.lockin.ui.kit.Field
import app.lockin.ui.kit.Gauge
import app.lockin.ui.kit.HoldButton
import app.lockin.ui.kit.LocalChrome
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.number
import app.lockin.ui.theme.C
import app.lockin.ui.theme.T
import kotlinx.coroutines.delay

/**
 * Le point régulier. À l'ouverture, si l'intervalle est passé, l'app demande où en est chaque objectif. « Plus tard »
 * repousse à demain ; rien n'est enregistré sans l'appui long.
 */
@Composable
fun CheckIn(vm: AppVm, ui: Ui, covered: Boolean) {
    val chrome = LocalChrome.current
    var visit by remember { mutableStateOf(0) }
    var open by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { visit++ }
    val s = ui.settings
    LaunchedEffect(visit, s.lastCheck, s.checkEvery, covered, ui.goals.isEmpty()) {
        val today = Clock.now().toLocalDate().toEpochDay()
        if (ui.goals.isEmpty()) return@LaunchedEffect
        // Première fois : les valeurs viennent d'être saisies, le compte des jours part d'aujourd'hui.
        if (s.lastCheck == 0L) { vm.settings { if (it.lastCheck == 0L) it.copy(lastCheck = today) else it }; return@LaunchedEffect }
        if (!covered && !open && Planner.checkDue(today, s.lastCheck, s.checkEvery)) { delay(700); if (chrome.panels == 0) open = true }
    }
    LaunchedEffect(chrome.review) { if (chrome.review) { open = true; chrome.review = false } }
    if (!open) return

    val today = Clock.now().toLocalDate().toEpochDay()
    var saved by remember { mutableStateOf(false) }
    Sheet("Où en es-tu ?", {
        open = false
        if (!saved) vm.settings { if (Planner.checkDue(today, it.lastCheck, it.checkEvery)) it.copy(lastCheck = today - it.checkEvery + 1) else it }
    }) { close ->
        Txt("Mets à jour ce qui a changé. Le reste est déjà rempli.", T.Body, Modifier.padding(bottom = 6.dp), C.Soft)
        val typed = remember { mutableStateMapOf<Long, String>() }
        ui.goals.forEach { g ->
            val now = ui.current(g)
            val text = typed[g.id] ?: now?.fr().orEmpty()
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Photo(g.photo ?: Photos.vignette(g.cat), Modifier.size(62.dp).clip(RoundedCornerShape(21.dp)))
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Txt(g.title, T.Value, maxLines = 2)
                    Gauge(Planner.fraction(g, text.number() ?: now), Modifier.padding(top = 8.dp), 11.dp)
                }
                Field(if (now == null) "À mesurer" else "Aujourd'hui", text, Modifier.width(104.dp), hint = "0", number = true, suffix = g.unit) { typed[g.id] = it }
            }
        }
        Spacer(Modifier.height(14.dp))
        HoldButton("Enregistrer", holdMs = 900, gold = true) {
            saved = true
            val at = System.currentTimeMillis()
            // Une valeur confirmée est une vraie mesure : elle compte dans la courbe, même identique.
            val points = ui.goals.mapNotNull { g -> (typed[g.id]?.number() ?: ui.current(g))?.let { g to it } }
            vm.go { points.forEach { (g, v) -> vm.repo.addProgress(g, v, "", null, at) }; vm.repo.prefs.update { it.copy(lastCheck = today) } }
            close()
        }
        Quiet("Plus tard", Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp)) { close() }
    }
}
