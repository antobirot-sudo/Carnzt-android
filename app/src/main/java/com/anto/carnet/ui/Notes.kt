package com.anto.carnet.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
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
fun NotesScreen(grid: LazyStaggeredGridState, filter: String, onFilter: (String) -> Unit, onOpenNote: (String) -> Unit, onMenu: (String) -> Unit) {
    val s = Store.state
    var q by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("recent") }
    var organize by remember { mutableStateOf(false) }
    if (organize) OrganizeSheet { organize = false }
    val nq = norm(q)
    val list = s.notes.filter { (filter.isBlank() || it.f == filter) && (nq.isBlank() || norm(it.t + " " + it.x + " " + it.tags.joinToString(" ")).contains(nq)) }
        .let { l -> when (sort) { "az" -> l.sortedBy { norm(it.t) }; "folder" -> l.sortedWith(compareBy<Note> { it.f }.thenByDescending { it.u }); else -> l.sortedWith(compareByDescending<Note> { it.pin }.thenByDescending { it.u }) } }

    LazyVerticalStaggeredGrid(
        state = grid,
        columns = StaggeredGridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomRoom()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp,
    ) {
        item(key = "head", span = StaggeredGridItemSpan.FullLine) {
            Column {
                Header("${s.notes.size} notes")
                BigTitle("Mes ", "notes", dot = false)
                // la recherche prend toute la largeur quand on écrit, et rend sa place à « Ranger » ensuite
                var typing by remember { mutableStateOf(false) }
                val fm = LocalFocusManager.current
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).onFocusChanged { typing = it.hasFocus }) { PillField(q, { q = it }, "Chercher une idée", onDone = { fm.clearFocus() }) { Icon(Icons.Default.Search, null, tint = if (typing) C.acc else C.muted, modifier = Modifier.size(18.dp)) } }
                    AnimatedVisibility(!typing && q.isBlank(), enter = fadeIn(tween(200, 80)) + expandHorizontally(Motion.springSpec()), exit = fadeOut(tween(90)) + shrinkHorizontally(Motion.springSpec())) {
                        Btn("✦ Ranger", C.ink, C.cream, Modifier.padding(start = 8.dp).height(50.dp)) { organize = true }
                    }
                    AnimatedVisibility(typing || q.isNotBlank(), enter = fadeIn(tween(200, 80)) + expandHorizontally(Motion.springSpec()), exit = fadeOut(tween(90)) + shrinkHorizontally(Motion.springSpec())) {
                        Box(Modifier.padding(start = 8.dp).size(50.dp).press { q = ""; fm.clearFocus() }, contentAlignment = Alignment.Center) { CloseGlyph(C.ink, 14.dp) }
                    }
                }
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
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (list.isEmpty()) item(key = "none", span = StaggeredGridItemSpan.FullLine) { T("Aucune note ici. Touche + pour en créer une.", 15.sp, C.muted, modifier = Modifier.padding(24.dp)) }
        items(list.size, key = { list[it].id }) { i -> val n = list[i]; NoteCard(n, { onOpenNote(n.id) }, Modifier.animateItem(tween(200), Motion.expandSpec(), tween(140)), "n:${n.id}", { onMenu(n.id) }) }
    }
}
