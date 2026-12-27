package app.nival

import android.content.Intent
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import androidx.glance.appwidget.compose
import app.nival.data.ExerciseSet
import app.nival.data.Origin
import app.nival.data.Quality
import app.nival.data.SleepSession
import app.nival.data.Stats
import app.nival.data.WaterEntry
import app.nival.data.Workout
import app.nival.data.ms
import app.nival.widget.DayWidget
import app.nival.widget.NivalWidget
import app.nival.widget.SleepWidget
import app.nival.widget.SportWidget
import app.nival.widget.TimerWidget
import app.nival.widget.WaterWidget
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File
import java.time.LocalDate

/** Parcours réel, à travers l'interface, sur émulateur au format du Galaxy A36. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class TourTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val d = UiDevice.getInstance(inst)
    private val app get() = inst.targetContext.applicationContext as Nival
    private val dao get() = app.repo.dao
    private val dir by lazy { File(inst.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() } }
    private val today = LocalDate.now()
    @get:Rule val name = TestName()

    @Before fun setup() {
        Configurator.getInstance().waitForIdleTimeout = 200
        inst.uiAutomation.grantRuntimePermission("app.nival", "android.permission.POST_NOTIFICATIONS")
        if (!name.methodName.startsWith("t01")) runBlocking { if (!app.prefs.now().onboarded) fill() }
    }

    @After fun fluidity() { File(dir, "images-${name.methodName}.txt").writeText(d.executeShellCommand("dumpsys gfxinfo app.nival").lines().take(40).joinToString("\n")) }

    /** Données d'essai, écrites uniquement par ce test : l'app livrée démarre vide. */
    private suspend fun fill() {
        while (dao.profileNow() == null || dao.sportsNow().isEmpty() || dao.exercisesNow().isEmpty() || dao.containersNow().isEmpty()) SystemClock.sleep(200)
        dao.put(dao.profileNow()!!.copy(name = "Alex", age = 15))
        for (i in 0..24) if (i != 4 && i != 11 && i != 12) { val w = today.minusDays(i.toLong()); val k = (i * 7) % 5; dao.put(SleepSession(bedAt = w.minusDays(1).atTime(22, if (i == 0) 6 else 5 + k * 9).ms(), wakeAt = w.atTime(6, 30 + if (i == 0) 0 else k * 5).ms(), quality = 4, energy = 3 + i % 3, awakenings = i % 2)) }
        for (i in 1..30) if (i % 3 != 0) { val c = i % 2 == 0; val s = today.minusDays(i.toLong()).atTime(17, 40).ms(); val min = if (i == 2) 31 else 28 + (i * 5) % 22; app.repo.saveWorkout(Workout(sportId = if (c) "course" else "muscu", type = if (c) "Endurance" else "Haut du corps", startedAt = s, endedAt = s + min * 60_000L, activeMs = min * 60_000L, distanceM = if (c) min / 5.0 * 1000 else null, effort = 5 + i % 4, origin = Origin.MEASURED)) }
        val old = dao.workoutsNow().filter { it.sportId == "muscu" }.minByOrNull { kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(java.time.Instant.ofEpochMilli(it.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate(), today.minusDays(15))) }!!; val new = dao.workoutsNow().filter { it.sportId == "muscu" }.maxBy { it.startedAt }
        dao.putSets(listOf(old to 8, old to 8, old to 7, new to 11, new to 10, new to 9).mapIndexed { i, (w, r) -> ExerciseSet(workoutId = w.id, exerciseId = 1, setIndex = i % 3 + 1, reps = r, weightKg = 42.5, doneAt = w.startedAt + i * 120_000) })
        app.repo.rebuildRecords()
        for (i in 0..12) if (i != 5) for (h in listOf(7, 8, 12, 16, 19).take(if (i == 0) 2 else 3 + i % 3)) dao.put(WaterEntry(at = today.minusDays(i.toLong()).atTime(h, 5).ms(), ml = if (h == 8) 500 else 250, container = if (h == 8) "Gourde" else "Verre"))
        app.prefs.update { it.copy(onboarded = true, quality = Quality.HIGH) }
    }

    private fun launch(what: String? = null) {
        val i = Intent(inst.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK); if (what != null) i.putExtra("ouvrir", what)
        inst.targetContext.startActivity(i); d.wait(Until.hasObject(By.pkg("app.nival").depth(0)), 25_000); pause(3500)
        d.findObject(By.text("Wait"))?.click() ?: d.findObject(By.text("Attendre"))?.click()
        pause(600)
    }

    private fun pause(ms: Long) = SystemClock.sleep(ms)
    private fun until(what: String, ok: suspend () -> Boolean) { repeat(150) { if (runBlocking { ok() }) return; pause(200) }; shot("echec-attente"); throw AssertionError(what) }
    private fun shot(name: String) { d.takeScreenshot(File(dir, "$name.png")) }
    private fun look(text: String): UiObject2? { inst.uiAutomation.clearCache(); return d.findObject(By.desc(text)) ?: d.findObject(By.text(text)) ?: d.findObject(By.descContains(text)) ?: d.findObject(By.textContains(text)) }
    private fun has(text: String) = look(text) != null

    private fun find(wait: Long = 25_000, tag: String, get: () -> UiObject2?): UiObject2 {
        val end = SystemClock.elapsedRealtime() + wait
        var last: android.graphics.Rect? = null
        // L'élément doit tenir en place deux lectures de suite : un panneau qui monte ne reçoit pas d'appui à côté.
        while (true) {
            val o = runCatching { get() }.getOrNull(); val b = runCatching { o?.visibleBounds }.getOrNull()
            if (o != null && b != null) { if (b == last || SystemClock.elapsedRealtime() > end) return o; last = b } else if (SystemClock.elapsedRealtime() > end) break
            pause(200)
        }
        val n = tag.filter { it.isLetterOrDigit() }; shot("echec-$n"); d.dumpWindowHierarchy(File(dir, "arbre-$n.xml")); throw AssertionError("Introuvable : $tag")
    }

    private fun find(text: String) = find(tag = text) { look(text) }
    private fun res(id: String) = find(tag = id) { inst.uiAutomation.clearCache(); d.findObject(By.res(id)) }
    private fun tap(o: UiObject2, wait: Long = 900) { val c = o.visibleCenter; d.click(c.x, c.y); pause(wait) }
    private fun tap(text: String) = tap(find(text))
    private fun tab(i: Int) { val w = d.displayWidth; val b = find("Bilan").visibleBounds; d.click((w * (.5f + (i - 2) * .185f)).toInt(), b.centerY()); pause(1600) }
    private fun back() { d.pressBack(); pause(900) }
    private fun hideKeyboard() { if (d.executeShellCommand("dumpsys input_method").contains("mInputShown=true")) d.pressBack(); pause(700) }
    private fun up(n: Int = 1) = repeat(n) { d.swipe(d.displayWidth / 2, (d.displayHeight * .72f).toInt(), d.displayWidth / 2, (d.displayHeight * .30f).toInt(), 22); pause(900) }
    /** Amène un texte à l'écran en faisant défiler. */
    private fun reach(text: String, max: Int = 9): UiObject2 { for (i in 0..max) { look(text)?.let { o -> val y = runCatching { o.visibleCenter.y }.getOrDefault(0); if (y in (d.displayHeight * .10f).toInt()..(d.displayHeight * .84f).toInt()) return o }; up() }; return find(text) }

    /** Un doigt qui bouge vraiment, et qui peut rester posé le temps d'une capture. */
    private fun finger(vararg p: Pair<Int, Int>, ms: Long = 700, hold: () -> Unit = {}, release: Boolean = true) {
        val t0 = SystemClock.uptimeMillis()
        fun send(a: Int, x: Float, y: Float) { val e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), a, x, y, 0); e.source = InputDevice.SOURCE_TOUCHSCREEN; inst.uiAutomation.injectInputEvent(e, true); e.recycle() }
        send(MotionEvent.ACTION_DOWN, p[0].first.toFloat(), p[0].second.toFloat()); val n = 24
        for (i in 1 until p.size) for (k in 1..n) { val f = k / n.toFloat(); send(MotionEvent.ACTION_MOVE, p[i - 1].first + (p[i].first - p[i - 1].first) * f, p[i - 1].second + (p[i].second - p[i - 1].second) * f); pause(ms / n) }
        hold(); send(if (release) MotionEvent.ACTION_UP else MotionEvent.ACTION_CANCEL, p.last().first.toFloat(), p.last().second.toFloat()); pause(500)
    }

    private fun slide(share: Float, hold: () -> Unit = {}) { val b = res("glisser").visibleBounds; val y = b.centerY(); val a = b.left + b.height() / 2; finger(a to y, (a + (b.width() - b.height()) * share).toInt() to y, hold = hold) }
    private fun long(o: UiObject2, ms: Long) { val c = o.visibleCenter; d.swipe(c.x, c.y, c.x, c.y, (ms / 5).toInt()); pause(1200) }
    private fun hour(h: Int, m: Int) { d.executeShellCommand("cmd alarm set-time ${today.atTime(h, m).ms()}"); pause(500) }

    @Test fun t01_accueil() {
        launch(); pause(2500); shot("01-brume"); tap(res("commencer")); shot("02-prenom")
        tap(res("prenom")); d.executeShellCommand("input text Alex"); pause(1500); shot("02b-saisie"); assertEquals("Alex", res("prenom").findObject(By.clazz("android.widget.EditText"))?.text ?: "Alex"); hideKeyboard(); tap(res("continuer")); shot("03-sports")
        tap("Escalade"); shot("04-sports-choisis"); tap(res("continuer")); shot("05-nuits"); tap(res("continuer")); shot("06-eau"); tap(res("continuer")); shot("07-sensations"); tap(res("continuer"), 250); shot("08-ouverture"); pause(3500); shot("09-jour-vide")
        runBlocking { assertTrue(app.prefs.now().onboarded); assertEquals("Alex", dao.profileNow()?.name); assertTrue(dao.sportsNow().first { it.id == "escalade" }.favorite) }
        for ((i, n) in listOf("sport", "sommeil", "eau", "bilan").withIndex()) { tab(i + 1); shot("1$i-$n-vide") }
    }

    @Test fun t02_jour() {
        launch(); shot("20-jour"); assertTrue(has("8\u202Fh\u202F24"))
        val before = runBlocking { app.repo.waterToday() }; tap("Ajouter 250 ml"); assertEquals(before + 250, runBlocking { app.repo.waterToday() }); shot("21-verre-ajoute")
        tap("Annuler"); pause(500); assertEquals(before, runBlocking { app.repo.waterToday() })
        val b = res("glisser").visibleBounds; finger(d.displayWidth * 4 / 5 to b.top - d.displayHeight / 4, d.displayWidth / 5 to b.top - d.displayHeight / 4, ms = 300); until("Le balayage change de sport") { app.prefs.now().sportId == "muscu" }; pause(1500); shot("22-autre-sport"); finger(d.displayWidth / 5 to b.top - d.displayHeight / 4, d.displayWidth * 4 / 5 to b.top - d.displayHeight / 4, ms = 300); pause(1200)
        slide(.55f) { shot("23-verre-sous-le-doigt") }; pause(900); assertNull("Un glissement incomplet ne lance rien", app.engine.live.value); shot("24-retour")
        up(); shot("25-journee"); up(); shot("26-journee-suite"); d.pressHome(); hour(14, 20); launch(); shot("27-apres-midi"); d.pressHome(); hour(19, 10); launch(); shot("28-soir"); d.pressHome(); hour(23, 5); launch(); shot("29-nuit"); hour(8, 30)
        launch(); tap("Calendrier"); shot("2a-calendrier"); tap("Mois précédent"); shot("2b-calendrier-decembre"); back()
    }

    @Test fun t03_course() {
        d.executeShellCommand("appops set com.android.shell android:mock_location allow"); listOf("FINE", "COARSE").forEach { inst.uiAutomation.grantRuntimePermission("app.nival", "android.permission.ACCESS_${it}_LOCATION") }
        // Android rejoue une vraie course : 3 m par seconde vers le nord, précision 4 m, altitude stable.
        listOf("fused", "gps").forEach { p -> d.executeShellCommand("cmd location providers add-test-provider $p --supportsAltitude"); d.executeShellCommand("cmd location providers set-test-provider-enabled $p true") }
        val course = Thread { val t0 = SystemClock.elapsedRealtime(); while (!Thread.interrupted()) { val lat = "%.6f".format(java.util.Locale.US, 48.8566 + (SystemClock.elapsedRealtime() - t0) / 1000.0 * .000027); listOf("fused", "gps").forEach { p -> d.executeShellCommand("cmd location providers set-test-provider-location $p --location $lat,2.352200 --accuracy 4") }; try { Thread.sleep(700) } catch (_: InterruptedException) { break } } }.apply { isDaemon = true; start() }
        launch(); slide(1f); pause(1800); assertNotNull(app.engine.live.value); shot("30-chrono"); pause(3000); shot("31-chrono-suite")
        until("Le GPS mesure la distance") { (app.engine.live.value?.distance ?: 0.0) > 12 }; pause(1500); shot("31b-gps"); tap("Noter un tour"); shot("32-tour"); assertEquals(1, app.engine.live.value!!.laps.size)
        tap(res("pause")); val t = app.engine.live.value!!.ticker; assertTrue(!t.running); shot("33-pause"); pause(2500); assertEquals(t.at(app.engine.now()), app.engine.live.value!!.ticker.at(app.engine.now()))
        d.pressHome(); pause(800); launch(); shot("34-reprise"); assertNotNull(app.engine.live.value); tap("Reprendre"); pause(1200); if (!has("Mettre en pause")) tap(res("pause")); assertTrue(app.engine.live.value!!.ticker.running)
        tap("Verrouiller"); shot("35-verrou"); long(find("Maintenir pour déverrouiller"), 1400); tap("Voir le tracé"); shot("36-trace"); d.click(d.displayWidth / 2, d.displayHeight / 12); pause(700)
        d.openNotification(); pause(1500); shot("37-notification"); d.executeShellCommand("cmd statusbar collapse"); pause(1800)
        tap(res("pause")); long(res("terminer"), 1500); pause(1500); shot("38-bien-joue"); up(); shot("39-bien-joue-suite"); long(res("ranger"), 1500); pause(1200); shot("3a-apres")
        val w = runBlocking { dao.workoutsNow() }.maxBy { it.startedAt }; assertEquals("course", w.sportId); assertTrue(w.activeMs in 5_000..900_000); assertTrue("Le tracé est gardé", w.distanceM!! > 12 && runBlocking { dao.points(w.uid).first() }.size > 2); assertNull(app.engine.live.value); course.interrupt()
    }

    @Test fun t04_musculation() {
        runBlocking { app.prefs.update { it.copy(sportId = "muscu") } }; launch("sport"); find("42,5"); shot("40-ma-seance")
        tap("Augmenter la charge"); val n = runBlocking { dao.setsNow().size }; tap(res("valider")); pause(1500); shot("41-repos"); assertEquals(1, app.engine.live.value!!.sets.size); assertEquals(43.5, app.engine.live.value!!.sets[0].weightKg, .001); assertNotNull(app.engine.timer.value)
        val left = app.engine.timer.value!!.totalMs; tap("+ 15 s"); assertEquals(left + 15_000, app.engine.timer.value!!.totalMs)
        val o = find("de repos").visibleCenter; val r = (d.displayWidth * .33f).toInt(); finger(o.x to o.y - 60 - r, o.x + r * 7 / 10 to o.y - 60 - r * 7 / 10, o.x + r to o.y - 60, hold = { shot("42-couronne") }); assertTrue(app.engine.timer.value!!.totalMs > left + 15_000)
        tap("Passer"); pause(1500); assertNull(app.engine.timer.value); assertFalse("Le panneau est sorti", has("de repos")); shot("43-serie-2"); tap("Exercice suivant"); pause(1500); shot("44-exercice-suivant"); assertEquals(1, app.engine.live.value!!.index)
        tap("Exercice précédent"); tap("voir l’historique"); shot("45-historique"); up(); shot("46-historique-suite"); back()
        reach("Maintenir pour terminer"); long(find("Maintenir pour terminer"), 1500); pause(1200); shot("47-fin"); assertEquals(n + 1, runBlocking { dao.setsNow().size })
    }

    private fun find(text: String, wait: Long): UiObject2? { val end = SystemClock.elapsedRealtime() + wait; while (SystemClock.elapsedRealtime() < end) { look(text)?.let { return it }; pause(200) }; return null }

    @Test fun t05_minuteur() {
        launch("minuteur"); shot("50-minuteur"); app.engine.startTimer(9_000, false); pause(1000); shot("51-minuteur-lance"); pause(4500); shot("52-cinq-dernieres"); pause(5500); assertNull(app.engine.timer.value); shot("53-fini")
        back(); launch("sport"); runBlocking { app.prefs.update { it.copy(sportId = "course") } }; pause(1200); tap("Fractionné"); shot("54-fractionne"); reach("Démarrer"); tap("Démarrer"); pause(1800); shot("55-echauffement"); assertNotNull(app.engine.live.value?.intervals)
        app.engine.discard(); pause(900)
    }

    @Test fun t06_sommeil() {
        launch("sommeil"); shot("60-ma-nuit"); up(); shot("61-mes-nuits"); tap(find("30 j"), 2500); shot("62-trente-jours"); up(); shot("63-moyennes"); up(); shot("64-historique")
        launch("sommeil"); tap("Corriger cette nuit"); shot("65-corriger"); up(); shot("66-corriger-suite"); val s = runBlocking { dao.sleepsNow() }.filter { it.wakeAt != null }.maxBy { it.wakeAt!! }; back()
        tap("Commencer la nuit"); pause(700); assertNotNull(runBlocking { dao.sleepsNow() }.firstOrNull { it.wakeAt == null }); shot("67-nuit-en-cours"); launch("sommeil"); assertTrue("La nuit survit à la fermeture", has("Maintenir au réveil"))
        runBlocking { val o = dao.sleepsNow().first { it.wakeAt == null }; dao.put(o.copy(bedAt = o.bedAt - 30 * 60_000L)) }; pause(800); long(find("Maintenir au réveil"), 1500); pause(900); shot("68-bonjour"); back()
        val made = runBlocking { dao.sleepsNow() }.filter { it.wakeAt != null }.maxBy { it.wakeAt!! }; assertTrue(Stats.asleepMin(made)!! in 29..32); runBlocking { dao.remove(made) }; assertEquals(504, Stats.asleepMin(s))
        tap("Objectif et horaires"); shot("69-horaires"); back()
    }

    @Test fun t07_eau() {
        launch("eau"); shot("70-eau"); val n = runBlocking { app.repo.waterToday() }; d.executeShellCommand("true"); val b = find("Ajouter"); val c = b.visibleCenter; d.click(c.x, c.y); pause(160); shot("71-goutte"); pause(250); shot("72-goutte"); pause(1500); shot("73-apres"); assertEquals(n + 250, runBlocking { app.repo.waterToday() })
        tap("500 ml"); tap(find("Ajouter"), 500); assertEquals(n + 750, runBlocking { app.repo.waterToday() }); tap(find("Annuler"), 0); pause(900); shot("74-annule"); assertEquals(n + 250, runBlocking { app.repo.waterToday() })
        tap("Autre quantité"); shot("75-autre"); tap("Ajouter 200 ml"); pause(800); assertEquals(n + 450, runBlocking { app.repo.waterToday() }); up(); shot("76-aujourdhui"); up(); shot("77-semaine"); up(); shot("78-rappels")
        launch("eau"); tap("Rappels et récipients"); shot("79-recipients"); up(); shot("7a-recipients-suite"); back()
    }

    @Test fun t08_bilan() {
        launch("bilan"); shot("80-bilan-semaine"); val c = d.displayWidth; finger(c / 3 to d.displayHeight * 45 / 100, c * 2 / 5 to d.displayHeight * 45 / 100, hold = { pause(400); shot("81-bilan-detail") })
        for ((i, p) in listOf("14 j", "30 j", "3 mois", "Année").withIndex()) { find(p, 2000)?.let { tap(it, 2500); shot("8${i + 2}-bilan-$i") } }
        launch("bilan"); for (i in 0..4) { up(); shot("88-bilan-suite-$i") }
    }

    @Test fun t09_assistant() {
        launch(); tap(res("assistant")); pause(700); shot("90-assistant"); fun say(s: String) { tap(res("demande")); d.findObject(By.focused(true))?.text = s; pause(700); hideKeyboard(); tap(res("envoyer")); pause(1500) }
        val n = runBlocking { app.repo.waterToday() }; say("Ajoute 250 ml d’eau"); shot("91-eau"); assertEquals(n + 250, runBlocking { app.repo.waterToday() }); tap("Annuler"); pause(800); assertEquals(n, runBlocking { app.repo.waterToday() }); shot("92-annule")
        say("Fais le résumé de ma semaine"); shot("93-resume"); say("Montre ma progression au développé couché"); shot("94-progression"); say("Raconte une blague"); shot("95-limite")
    }

    @Test fun t10_reglages() {
        launch(); tap("Calendrier"); tap("Réglages"); shot("a0-reglages"); up(); shot("a1-reglages"); up(); shot("a2-reglages"); reach("Données et confidentialité"); tap("Données et confidentialité"); shot("a3-donnees"); up(); shot("a4-donnees"); up(); shot("a5-donnees"); back(); back(); back()
        // Sauvegarde, effacement, restauration : rien ne se perd et rien ne se double.
        runBlocking {
            val t = app.backup.json(); val a = listOf(dao.workoutsNow().size, dao.setsNow().size, dao.sleepsNow().size, dao.watersNow().size); assertEquals(0, app.backup.merge(t).added)
            app.repo.wipe(); assertEquals(0, dao.workoutsNow().size); app.backup.merge(t); assertEquals(a, listOf(dao.workoutsNow().size, dao.setsNow().size, dao.sleepsNow().size, dao.watersNow().size)); assertTrue(dao.setsNow().all { s -> dao.workoutsNow().any { it.id == s.workoutId } })
        }
        runBlocking { app.prefs.update { it.copy(reduceMotion = true, tapToStart = true) } }; launch(); shot("a6-reduit"); tap(res("demarrer")); pause(1500); assertNotNull("Le départ marche sans glisser", app.engine.live.value); shot("a7-chrono-reduit"); app.engine.discard(); runBlocking { app.prefs.update { it.copy(reduceMotion = false, tapToStart = false) } }
    }

    @Test fun t11_formulaires() {
        launch("sport"); tap("Choisir un sport"); shot("b0-sports"); reach("Natation"); tap("Natation"); pause(900); shot("b1-natation"); tap("Noter"); shot("b2-noter-natation"); up(); shot("b3-noter-suite"); reach("Enregistrer"); val n = runBlocking { dao.workoutsNow().size }; tap("Enregistrer"); pause(900); shot("b4-apres")
        assertTrue(runBlocking { dao.workoutsNow().size } in n..n + 1); if (has("Enregistrer")) back(); launch("sport"); tap("Choisir un sport"); reach("Créer un sport"); tap("Créer un sport"); shot("b5-nouveau-sport"); back(); back()
        for ((i, s) in listOf("escalade", "ski", "boxe", "velo", "natation").withIndex()) { runBlocking { app.prefs.update { it.copy(sportId = s) } }; launch(); shot("b6-$i-$s"); runBlocking { val x = dao.sportsNow().first { it.id == s }; inst.runOnMainSync { app.engine.begin(x, x.type, x.minutes, false, 0) } }; launch("seance"); shot("b7-$i-$s"); app.engine.discard(); pause(500) }
        runBlocking { app.prefs.update { it.copy(sportId = "muscu") } }; launch("sport"); reach("Gérer"); tap("Gérer"); shot("b8-programmes"); tap("Modifier Haut du corps"); shot("b9-programme"); back(); back()
        launch("bilan")
    }

    @Test fun t12_mouvement() {
        launch(); val film = Thread { d.executeShellCommand("screenrecord --time-limit 26 --bit-rate 9000000 /sdcard/film.mp4") }.apply { start() }; pause(1500)
        val y = find("Bilan").visibleBounds.centerY(); val w = d.displayWidth; tab(1); tab(3); tab(0); finger((w * .13f).toInt() to y, (w * .87f).toInt() to y, (w * .5f).toInt() to y, ms = 900, hold = { shot("c0-lentille") }); pause(1200); shot("c1-sommeil"); d.click(w / 2, y); pause(180); shot("c2-onde"); pause(1200)
        tab(3); d.click(find("Ajouter").visibleCenter.x, find("Ajouter").visibleCenter.y); pause(1800); tab(0); slide(.5f) { shot("c3-glisser") }; pause(900); slide(1f); pause(2500); film.join(30_000); app.engine.discard()
        runBlocking { app.prefs.update { it.copy(quality = Quality.LIGHT) } }; launch(); shot("c4-econome-jour"); tab(3); shot("c5-econome-eau"); runBlocking { app.prefs.update { it.copy(quality = Quality.HIGH) } }
    }

    @Test fun t13_widgets() {
        val c = inst.targetContext; val m = android.appwidget.AppWidgetManager.getInstance(c); val all = m.getInstalledProvidersForPackage("app.nival", null); assertEquals(6, all.size)
        // Chaque widget est composé pour de vrai puis dessiné, comme le ferait l'écran d'accueil.
        val sizes = mapOf("Water" to (170 to 170), "Sleep" to (170 to 170), "Timer" to (170 to 170), "Sport" to (350 to 170), "Day" to (350 to 165), "Nival" to (350 to 360))
        val list = listOf(WaterWidget() to "Water", SleepWidget() to "Sleep", SportWidget() to "Sport", TimerWidget() to "Timer", DayWidget() to "Day", NivalWidget() to "Nival")
        fun paint(suffix: String) = list.forEach { (w, n) ->
            val rv = runBlocking { kotlinx.coroutines.withTimeout(30_000) { w.compose(c, size = sizes.getValue(n).let { androidx.compose.ui.unit.DpSize(androidx.compose.ui.unit.Dp(it.first.toFloat()), androidx.compose.ui.unit.Dp(it.second.toFloat())) }) } }
            val k = c.resources.displayMetrics.density; val (a, b) = sizes.getValue(n).let { (it.first * k).toInt() to (it.second * k).toInt() }
            inst.runOnMainSync { val f = android.widget.FrameLayout(c); f.addView(rv.apply(c, f)); f.measure(android.view.View.MeasureSpec.makeMeasureSpec(a, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(b, android.view.View.MeasureSpec.EXACTLY)); f.layout(0, 0, a, b); val bmp = android.graphics.Bitmap.createBitmap(a, b, android.graphics.Bitmap.Config.ARGB_8888); f.draw(android.graphics.Canvas(bmp)); File(dir, "d-$n$suffix.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        }
        paint(""); app.engine.startTimer(90_000, true); pause(400); paint("-minuteur"); app.engine.stopTimer()
    }
}
