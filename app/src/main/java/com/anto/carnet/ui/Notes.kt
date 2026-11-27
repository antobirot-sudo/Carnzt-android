package com.anto.carnet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*

@Composable
fun NotesScreen(filter: String, onFilter: (String) -> Unit, onOpenNote: (String) -> Unit, onSettings: () -> Unit) {
    val s = Store.state
    var q by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("recent") }
    var organize by remember { mutableStateOf(false) }
    if (organize) OrganizeSheet { organize = false }
    val nq = norm(q)
    val list = s.notes.filter { (filter.isBlank() || it.f == filter) && (nq.isBlank() || norm(it.t + " " + it.x + " " + it.tags.joinToString(" ")).contains(nq)) }
        .let { l -> when (sort) { "az" -> l.sortedBy { norm(it.t) }; "folder" -> l.sortedWith(compareBy<Note> { it.f }.thenByDescending { it.u }); else -> l.sortedWith(compareByDescending<Note> { it.pin }.thenByDescending { it.u }) } }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp,
    ) {
        item(span = StaggeredGridItemSpan.FullLine) {
            Column {
                Header("${s.notes.size} notes", onSettings)
                BigTitle("Mes ", "notes", dot = false)
                PillField(q, { q = it }, "Chercher une idée", onDone = {}) { Icon(Icons.Default.Search, null, tint = C.muted, modifier = Modifier.size(18.dp)) }
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    item { Chip("Toutes", filter.isBlank()) { onFilter("") } }
                    items(s.folders.size) { i -> val f = s.folders[i]; Chip(f.n, filter == f.n, hex(f.c)) { onFilter(f.n) } }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Chip("Récentes", sort == "recent") { sort = "recent" }
                    Chip("Dossier", sort == "folder") { sort = "folder" }
                    Chip("A–Z", sort == "az") { sort = "az" }
                    Spacer(Modifier.weight(1f))
                    Btn("✦ Ranger", C.ink, C.cream) { organize = true }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (list.isEmpty()) item(span = StaggeredGridItemSpan.FullLine) { T("Aucune note ici. Touche + pour en créer une.", 15.sp, C.muted, modifier = Modifier.padding(24.dp)) }
        items(list.size, key = { list[it].id }) { i -> NoteCard(list[i], { onOpenNote(list[i].id) }) }
    }
}
