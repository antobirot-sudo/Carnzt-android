package com.anto.carnet.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*

@Composable
fun TasksScreen(onOpenTask: (Task?) -> Unit, onSettings: () -> Unit) {
    val s = Store.state
    var quick by remember { mutableStateOf("") }
    val groups = s.tasks.sortedWith(Store.taskOrder).groupBy { it.sec() }
    val order = listOf(Sec.LATE, Sec.TODAY, Sec.TOMORROW, Sec.LATER, Sec.NONE, Sec.DONE)
    val hits = remember(quick) { parseTask(quick, s.folders).hits }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp)) {
        item { Header("${s.tasks.count { !it.d }} à faire", onSettings) }
        item { BigTitle("Mes ", "tâches", dot = false) }
        item {
            PillField(quick, { quick = it }, "Nouvelle tâche… vendredi 18h #maths", onDone = {
                val p = parseTask(quick, s.folders)
                if (p.t.isNotBlank()) Store.upsertTask(Task(t = p.t, f = p.f ?: s.folders.firstOrNull()?.n ?: "", due = p.due ?: "", time = p.time ?: "", p = p.p ?: 2))
                quick = ""
            }) { Icon(Icons.Default.Add, null, tint = C.acc, modifier = Modifier.size(20.dp)) }
            if (hits.isNotEmpty()) T(hits.joinToString("  ·  "), 12.sp, C.acc, androidx.compose.ui.text.font.FontWeight(700), modifier = Modifier.padding(start = 18.dp, top = 8.dp))
        }
        for (k in order) {
            val l = groups[k] ?: continue
            val shown = if (k == Sec.DONE) l.sortedByDescending { it.doneAt }.take(10) else l
            item(key = "h$k") { SectionHead(k.label, "${l.size}") }
            items(shown.size, key = { shown[it].id }) { i -> val t = shown[i]; TaskRow(t, true, { Store.toggle(t.id) }, { onOpenTask(t) }) }
        }
    }
}
