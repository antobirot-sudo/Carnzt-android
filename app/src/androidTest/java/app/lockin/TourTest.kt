package app.lockin

import android.content.Intent
import android.graphics.Rect
import android.net.Uri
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
import app.lockin.data.Arc
import app.lockin.data.Memory
import app.lockin.data.Seeds
import app.lockin.data.Settings
import app.lockin.data.Photos
import app.lockin.data.Status
import app.lockin.timer.Phase
import app.lockin.ui.kit.Ic
import app.lockin.ui.screens.lastNudge
import app.lockin.widget.Face
import app.lockin.widget.Frame
import app.lockin.widget.Painter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TestName
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File
import java.time.LocalDate

/** Parcours réel, à travers l'interface, sur émulateur. Chaque test continue l'état laissé par le précédent. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class TourTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val d = UiDevice.getInstance(inst)
    private val app get() = inst.targetContext.applicationContext as LockIn
    private val dir by lazy { File(inst.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() } }
    private val today = LocalDate.now()
    @get:Rule val name = TestName()

    @Before fun setup() {
        Configurator.getInstance().waitForIdleTimeout = 300
        inst.uiAutomation.grantRuntimePermission("app.lockin", "android.permission.POST_NOTIFICATIONS")
        // Chaque groupe tourne sur son émulateur : les suivants partent d'une première ouverture déjà faite.
        if (!name.methodName.startsWith("t01")) runBlocking {
            if (!app.repo.prefs.onboarded.first()) app.repo.onboard(
                Settings(firstName = "Alex"),
                Arc(name = "Kaizen Arc", startDay = LocalDate.of(2027, 1, 1).toEpochDay(), endDay = LocalDate.of(2027, 3, 31).toEpochDay(), photo = "asset:hero"),
                Seeds.goals.take(3).map {
                    when (it.category) {
                        "ECOLE" -> it.copy(startValue = 12.0, steps = "13; 14", motivation = "Garder toutes les portes ouvertes.")
                        "BOUTIQUE" -> it.copy(target = 1000.0)
                        else -> it
                    }
                },
            )
        }
    }

    private fun launch(fresh: Boolean = false) {
        val i = Intent(inst.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (fresh) i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        inst.targetContext.startActivity(i)
        d.wait(Until.hasObject(By.pkg("app.lockin").depth(0)), 20_000)
        pause(3000)
        // Le lanceur de l'émulateur se fige parfois : son message n'a rien à voir avec l'app.
        d.findObject(By.text("Wait"))?.click()
        pause(300)
    }

    private fun hideKeyboard() {
        if (d.executeShellCommand("dumpsys input_method").contains("mInputShown=true")) d.pressBack()
        pause(500)
    }
    private fun pause(ms: Long) = SystemClock.sleep(ms)
    private fun shot(name: String) { d.takeScreenshot(File(dir, "$name.png")) }

    /** Coordonnées écrites pour 1080 x 2340, ramenées à la définition de l'émulateur. */
    private val k get() = d.displayWidth / 1080f
    private fun drag(x0: Int, y0: Int, x1: Int, y1: Int, steps: Int) = d.swipe((x0 * k).toInt(), (y0 * k).toInt(), (x1 * k).toInt(), (y1 * k).toInt(), steps)
    private fun click(x: Int, y: Int) = d.click((x * k).toInt(), (y * k).toInt())
    private fun await(text: String, ms: Long = 20_000) {
        val end = SystemClock.elapsedRealtime() + ms
        while (!has(text) && SystemClock.elapsedRealtime() < end) pause(300)
        if (!has(text)) { shot("absent-" + text.filter { it.isLetterOrDigit() }); throw AssertionError("Jamais affiché : $text") }
        pause(1500)
    }

    private fun find(text: String, wait: Long = 15_000): UiObject2 {
        val end = SystemClock.elapsedRealtime() + wait
        while (true) {
            inst.uiAutomation.clearCache()
            (d.findObject(By.text(text)) ?: d.findObject(By.descContains(text)) ?: d.findObject(By.textContains(text)))?.let { return it }
            if (SystemClock.elapsedRealtime() > end) break
            pause(250)
        }
        shot("echec-" + text.filter { it.isLetterOrDigit() }); d.dumpWindowHierarchy(File(dir, "arbre-" + text.filter { it.isLetterOrDigit() } + ".xml"))
        throw AssertionError("Introuvable : $text")
    }

    private fun tap(text: String) { val c = find(text).visibleCenter; d.click(c.x, c.y); pause(700) }
    private fun has(text: String) = inst.uiAutomation.clearCache().let { d.hasObject(By.textContains(text)) || d.hasObject(By.descContains(text)) }
    private fun up(n: Int = 1) = repeat(n) { drag(540, 1650, 540, 800, 18); pause(500) }
    /** Ouvre un objectif, remplit un champ, garde. */
    private fun fill(goal: String, field: String, value: String) {
        tap(goal); pause(900)
        var tries = 0
        while (d.findObjects(By.clazz("android.widget.EditText")).size < 3 && tries++ < 20) { pause(500); inst.uiAutomation.clearCache() }
        val o = d.findObject(By.clazz("android.widget.EditText").desc(field)) ?: d.findObjects(By.clazz("android.widget.EditText")).let { it[if (field == "Cible") 2 else 1] }
        o.text = value; pause(400); hideKeyboard()
        var n = 0
        while (!d.hasObject(By.text("Garder")) && n++ < 6) up()
        up(); tap("Garder"); pause(900)
    }

    /** Appui immobile. L'heure des événements fait foi, même si l'émulateur saccade. */
    private fun hold(text: String, ms: Long) {
        val c = find(text).visibleCenter
        val t = SystemClock.uptimeMillis()
        fun send(action: Int) = MotionEvent.obtain(t, SystemClock.uptimeMillis(), action, c.x.toFloat(), c.y.toFloat(), 0)
            .apply { source = InputDevice.SOURCE_TOUCHSCREEN }.let { inst.uiAutomation.injectInputEvent(it, false) }
        send(MotionEvent.ACTION_DOWN); pause(ms); send(MotionEvent.ACTION_UP)
    }

    @Test fun t01_ouverture() {
        launch(true); await("Bienvenue."); shot("01-bienvenue")
        val field = d.findObject(By.clazz("android.widget.EditText")); assertNotNull("champ prénom", field)
        field.text = "Alex"; pause(500); hideKeyboard()
        shot("02-prenom"); tap("Personnaliser"); await("Ton premier arc"); shot("03-arc")
        tap("Continuer"); await("Rembourser"); shot("04-objectifs")
        assertTrue("un objectif sans cible doit être signalé", has("Cible à renseigner"))
        fill("moyenne", "Valeur actuelle", "12"); shot("05-objectif-rempli")
        fill("Rembourser", "Cible", "1000"); pause(500); shot("05b-objectifs-prets")
        tap("Continuer"); await("Ton rythme"); shot("06-rythme")
        tap("Fin des cours"); pause(800); shot("07-heure"); d.pressBack(); pause(800)
        tap("Entrer dans Lock-in"); await("Bonsoir Alex"); pause(1200); shot("09-capsule"); pause(5000); shot("10-jour")
        runBlocking {
            assertEquals("Alex", app.repo.prefs.current().firstName)
            assertEquals(3, app.repo.goals.list().size)
            assertEquals("Kaizen Arc", app.repo.arcs.list().single().name)
        }
    }

    @Test fun t02_lancement() {
        launch(true); await("Lancer l'activité"); pause(6000)
        val dial = find("Durée").visibleBounds
        d.swipe(dial.centerX() + (200 * k).toInt(), dial.centerY(), dial.centerX() - (200 * k).toInt(), dial.centerY(), 40); pause(2500); shot("11-horloge")
        // Relâcher trop tôt ne lance rien ; tenir jusqu'au bout lance.
        hold("Lancer l'activité", 500); pause(900); assertNull("lancé trop tôt", app.timer.state.value)
        val c = find("Lancer l'activité").visibleCenter; val t = SystemClock.uptimeMillis()
        fun send(action: Int) = MotionEvent.obtain(t, SystemClock.uptimeMillis(), action, c.x.toFloat(), c.y.toFloat(), 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }.let { inst.uiAutomation.injectInputEvent(it, false) }
        send(MotionEvent.ACTION_DOWN); pause(800); shot("12-charge"); pause(2600); send(MotionEvent.ACTION_UP); shot("13-onde")
        pause(1500); assertEquals(Phase.RUNNING, app.timer.state.value?.phase)
        assertTrue("l'horloge doit avoir tourné", app.timer.state.value!!.totalMs > runBlocking { app.repo.prefs.current().sessionMin } * 60_000L); shot("14-lancee"); pause(5000); shot("20-minuteur")
        tap("Réduire"); pause(1500); shot("15-jour-en-cours")
        app.timer.close(false); pause(1500)
        up(); shot("16-ma-journee"); tap("Réorganiser"); await("Combien de temps"); pause(1500); shot("17-reprise")
        tap("Réorganiser"); pause(1500); shot("18-reorganiser"); d.pressBack(); pause(700)
        tap("Commencer"); await("Arrêter"); assertEquals(Phase.RUNNING, app.timer.state.value?.phase)
    }

    @Test fun t13_capsule() {
        lastNudge = 0L; launch(true); repeat(4) { shot("81-capsule-rappel-$it"); pause(400) }; pause(6000); assertTrue("la capsule doit s'être déployée", lastNudge > 0L); shot("82-capsule-repos")
        tap("Mon espace"); pause(2000); shot("83-capsule-panneau")
        tap("Choisir mon défi"); await("Choisir ce défi"); tap("Choisir ce défi"); pause(1500)
        tap("Jour"); pause(1500); tap("Mon espace"); pause(1800); shot("84-capsule-defi")
        tap("Réglages"); await("Prénom"); d.pressBack(); pause(900)
    }

    @Test fun t16_onde() {
        // Décor immobile : l'émulateur a assez d'images pour montrer la vague et l'onde de départ.
        app.timer.close(false); runBlocking { app.repo.prefs.update { it.copy(reduceMotion = true, lastCheck = today.toEpochDay()) } }
        launch(true); pause(9000)
        inst.uiAutomation.executeShellCommand("screenrecord --time-limit 12 --bit-rate 16000000 ${File(dir.parentFile, "lancement.mp4").path}"); pause(1500)
        hold("Lancer l'activité", 3000); pause(9000)
        assertEquals(Phase.RUNNING, app.timer.state.value?.phase)
        runBlocking { app.repo.prefs.update { it.copy(reduceMotion = false) } }
    }

    @Test fun t17_widget() {
        app.timer.close(false); runBlocking { app.repo.prefs.update { it.copy(lastCheck = today.toEpochDay(), sessionMin = 10) } }
        launch(true); pause(6000)
        tap("Mon espace"); pause(2000); tap("Réglages"); await("Prénom")
        var n = 0
        while (!has("Ajouter le widget minuteur") && n++ < 6) up()
        tap("Ajouter le widget minuteur"); pause(3500); shot("90-widget-ajout")
        (d.findObject(By.textContains("Add to home")) ?: d.findObject(By.textContains("Add automatically")) ?: d.findObject(By.text("Add")))!!.click(); pause(3000)
        d.pressHome(); pause(4000); shot("91-widget-pret")
        tap("Plus de temps"); pause(1500); tap("Plus de temps"); pause(2500); shot("92-widget-20")
        tap("Moins de temps"); pause(2500)
        assertEquals(15, runBlocking { app.repo.prefs.widgetMinutes.first() })
        assertNull(app.timer.state.value)
        tap("Lancer Réviser"); pause(4000); shot("93-widget-en-cours")
        assertEquals(Phase.RUNNING, app.timer.state.value?.phase); assertEquals(15 * 60_000L, app.timer.state.value?.totalMs)
        val before = d.findObject(By.clazz("android.widget.Chronometer"))?.text; pause(3000)
        val after = d.findObject(By.clazz("android.widget.Chronometer")).also { inst.uiAutomation.clearCache() }?.text
        File(dir, "widget-chrono.txt").writeText("$before -> $after")
        tap("Ajouter 5 minutes"); pause(2000); assertEquals(20 * 60_000L, app.timer.state.value?.totalMs)
        tap("Mettre en pause"); pause(3000); assertEquals(Phase.PAUSED, app.timer.state.value?.phase); shot("94-widget-pause")
        tap("Reprendre"); pause(2000); assertEquals(Phase.RUNNING, app.timer.state.value?.phase)
        app.timer.finishNow(); pause(3000); shot("95-widget-fini")
        tap("Valider la séance"); pause(5000); shot("96-widget-ouvre-app"); assertEquals("app.lockin", d.currentPackageName)
        app.timer.close(false); pause(1000); d.pressHome(); pause(3000); shot("97-widget-retour")
        // Toutes les tailles qu'un écran d'accueil peut lui donner.
        val brush = Painter(inst.targetContext)
        for ((w, h) in listOf(344 to 110, 250 to 110, 200 to 190, 344 to 190, 344 to 300)) {
            val f = Frame(w.toFloat(), h.toFloat())
            for ((n, face) in listOf("pret" to Face.Ready("Avancer sur la boutique", 25f), "actif" to Face.Active("Avancer sur la boutique", "Boutique  ·  jusqu'à 20 h 09", "Pause", Ic.PAUSE, "5 min", false)))
                File(dir, "98-taille-${w}x$h-$n.png").outputStream().use { brush.paint(face, f, 2f).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun t14_point() {
        // Trois jours ont passé depuis le dernier point : l'app le demande d'elle-même.
        runBlocking { app.repo.prefs.update { it.copy(lastCheck = today.minusDays(3).toEpochDay()) } }
        launch(true); await("Où en es-tu ?"); pause(1500); shot("85-point")
        tap("Plus tard"); pause(1500)
        runBlocking { assertEquals(today.minusDays(2).toEpochDay(), app.repo.prefs.current().lastCheck); assertTrue(app.repo.goals.progressList().isEmpty()) }
        runBlocking { app.repo.prefs.update { it.copy(lastCheck = today.minusDays(3).toEpochDay()) } }
        await("Où en es-tu ?")
        d.findObjects(By.clazz("android.widget.EditText"))[0].text = "13"; pause(500); hideKeyboard(); shot("86-point-rempli")
        hold("Enregistrer", 3000); pause(3000); shot("87-point-fait")
        runBlocking {
            assertEquals(today.toEpochDay(), app.repo.prefs.current().lastCheck)
            assertTrue(app.repo.goals.progressList().any { it.value == 13.0 })
        }
    }

    @Test fun t03_minuteur() {
        launch()
        if (app.timer.state.value == null) { app.timer.start("Réviser le français", "ECOLE", 10, null, null, null); await("Arrêter") }
        tap("Pause"); assertEquals(Phase.PAUSED, app.timer.state.value?.phase); shot("21-pause")
        tap("Reprendre"); assertEquals(Phase.RUNNING, app.timer.state.value?.phase)
        val before = app.timer.state.value!!.totalMs
        tap("5 min"); assertEquals(before + 300_000, app.timer.state.value!!.totalMs)
        tap("Plein écran"); pause(900); shot("22-plein-ecran"); click(540, 1500); pause(900)
        // Arrière-plan : le temps doit continuer et la notification rester visible.
        val a = app.timer.state.value!!.remainingMs(app.timer.now()); val clock = SystemClock.elapsedRealtime()
        d.pressHome(); pause(5000); d.openNotification(); pause(1500); shot("23-notification")
        assertTrue("notification", d.hasObject(By.textContains("5 min")) || d.hasObject(By.text("Pause")))
        d.pressBack(); launch()
        val b = app.timer.state.value!!.remainingMs(app.timer.now())
        val real = SystemClock.elapsedRealtime() - clock
        assertTrue("minuteur ${a - b} ms, horloge $real ms", kotlin.math.abs((a - b) - real) < 400)
        tap("Réduire"); pause(900); shot("24-reduit"); tap("Ouvrir le minuteur"); pause(900)
        tap("Arrêter"); pause(800); shot("25-arret"); tap("Reprendre"); pause(700)
        assertEquals(Phase.RUNNING, app.timer.state.value?.phase)
    }

    @Test fun t04_fin_de_seance() {
        app.timer.close(false); launch(); pause(800)
        // Une séance d'une minute, vécue écran d'accueil affiché : seule l'alarme système peut la terminer.
        app.timer.start("Réviser le français", "ECOLE", 1, null, null, null); pause(800)
        d.pressHome(); val t = SystemClock.elapsedRealtime()
        while (app.timer.state.value?.phase != Phase.FINISHED && SystemClock.elapsedRealtime() - t < 90_000) pause(250)
        val took = SystemClock.elapsedRealtime() - t
        assertEquals(Phase.FINISHED, app.timer.state.value?.phase); assertTrue("fin à $took ms", took in 57_000..66_000)
        File(dir, "precision.txt").writeText("Séance de 60 000 ms, alarme reçue après $took ms (dont 800 ms avant mesure)\n")
        launch(); await("Maintenir pour valider"); shot("26-fin")
        hold("Maintenir pour valider", 90); pause(500); assertNotNull("un appui court ne valide pas", app.timer.state.value)
        hold("Maintenir pour valider", 3000); pause(1800); assertNull("validée", app.timer.state.value)
        runBlocking { assertTrue(app.repo.sessions.list().any { it.completed }) }
    }

    @Test fun t05_navigation() {
        launch()
        val nav = find("Cap").visibleBounds
        inst.uiAutomation.executeShellCommand("screenrecord --time-limit 14 --bit-rate 16000000 ${File(dir.parentFile, "film.mp4").path}")
        pause(1500)
        listOf("Cap", "Défis", "Album", "Jour", "Album", "Cap").forEach { tap(it) }
        pause(600); tap("Cap"); pause(900) // second appui : onde, même page
        d.swipe(nav.centerX(), nav.centerY(), (950 * k).toInt(), nav.centerY(), 40); pause(900) // la goutte suit le doigt
        assertTrue("glisser mène à l'album", has("Album") && (has("Ta première page") || has("vécu")))
        pause(5000)
    }

    @Test fun t06_cap() {
        // Un vrai passé de mesures, pour juger la courbe et la projection.
        runBlocking {
            app.repo.prefs.update { it.copy(lastCheck = today.toEpochDay()) }
            val g = app.repo.goals.list().first { it.category == "ECOLE" }
            listOf(24 to 12.0, 18 to 12.4, 12 to 12.2, 6 to 12.9).forEach { (ago, v) -> app.repo.addProgress(g, v, "", null, System.currentTimeMillis() - ago * 86_400_000L) }
        }
        launch(true); await("Bonsoir"); tap("Cap"); pause(900); shot("30-cap-arrivee"); await("Historique"); pause(5000); shot("31-cap-ecole")
        tap("Boutique"); pause(700); shot("32-cap-transition"); pause(5500); shot("33-cap-boutique")
        tap("Sport"); pause(6000); shot("34-cap-sport")
        tap("École"); pause(5500)
        hold("Enregistrer", 300); pause(700); assertTrue("appui court", !has("Une note"))
        hold("Enregistrer", 2500); await("Une note")
        val f = d.findObjects(By.clazz("android.widget.EditText")); f[0].text = "13"; pause(400); f[1].text = "Commentaire réussi"; pause(400)
        hideKeyboard(); shot("35-progression")
        while (!d.hasObject(By.text("Enregistrer"))) up(); d.findObject(By.text("Enregistrer")).click(); pause(4500); shot("36-cap-apres")
        runBlocking { assertEquals(13.0, app.repo.goals.progressList().maxBy { it.createdAt }.value, 0.0) }
        tap("Suivi"); await("Cible"); shot("37-suivi"); d.pressBack(); pause(900)
        tap("Historique"); pause(1500); shot("38-historique"); d.pressBack(); pause(900)
        tap("Réviser le français"); await("Lancer l'activité"); pause(1000); shot("39-prochaine-action"); d.pressBack(); pause(900)
        up(); pause(800); shot("39b-cap-suite")
    }

    @Test fun t15_paysages() {
        runBlocking {
            app.repo.prefs.update { it.copy(lastCheck = today.toEpochDay()) }
            val l = app.repo.goals.list()
            listOf("PERSO", "AMIS", "SCOUT").forEachIndexed { i, c -> val g = l[i].copy(category = c, startValue = 0.0, target = 10.0, steps = ""); app.repo.saveGoal(g); app.repo.addProgress(g, 4.0, "", null, System.currentTimeMillis()) }
        }
        launch(true); tap("Cap"); pause(6500); shot("88-cap-projets"); tap("Amis"); pause(6500); shot("88-cap-amis"); tap("Scouts"); pause(6500); shot("88-cap-scouts")
    }

    @Test fun t07_semaine() {
        launch(true)
        up(); if (has("Réorganiser")) { runBlocking { app.repo.editDay(today) { l -> l.map { if (it.open && it.startMin < 19 * 60 + 50) it.copy(status = Status.DONE) else it } } }; pause(1500) }; tap("Ma semaine"); await("Ajouter une activité"); pause(2000); shot("40-semaine")
        drag(540, 1500, 540, 1000, 30); pause(1500); shot("41-semaine-plus-tard")
        assertTrue(has("Revenir à maintenant")); tap("Revenir à maintenant"); pause(1800)
        val rows = d.findObject(By.textContains("Dîner")); assertNotNull(rows)
        click(540, 1330); pause(1000); shot("42-activite"); d.pressBack(); pause(700)
        tap("Ajouter une activité"); await("Détail"); shot("43-nouvelle-activite")
        d.findObject(By.clazz("android.widget.EditText")).text = "Lecture"; pause(400); hideKeyboard()
        repeat(8) { if (!d.hasObject(By.text("Enregistrer"))) up() }; up(); tap("Enregistrer"); pause(2000)
        runBlocking {
            assertTrue("sur la date seulement", app.repo.resolved(today).any { it.title == "Lecture" })
            assertTrue(app.repo.resolved(today.plusDays(7)).none { it.title == "Lecture" })
        }
        tap("Retour"); pause(800)
    }

    @Test fun t08_defis() {
        launch(true); tap("Défis"); await("Défi de la semaine"); pause(1500); shot("50-defis")
        assertTrue(has("Défi 1 sur")); drag(820, 1000, 300, 1000, 40); pause(3500); shot("51-defis-suivant")
        assertTrue("la carte suivante doit passer devant", has("Défi 2 sur"))
        tap("Choisir ce défi"); pause(1600); shot("52-defi-choisi")
        tap("Planifier"); await("Quand ?"); shot("53-planifier"); tap("Planifier le défi"); pause(1600); shot("54-defi-planifie")
        runBlocking { assertNotNull(app.repo.challenges.weekList().single().day) }
        tap("Bibliothèque de défis"); await("Tous"); pause(2000); shot("55-bibliotheque"); d.pressBack(); pause(700)
        hold("Maintenir pour valider", 3000); pause(2200); shot("56-defi-vecu-souvenir")
        runBlocking { assertNotNull(app.repo.challenges.weekList().single().doneAt) }
        d.pressBack(); pause(1200); shot("57-defi-vecu")
    }

    @Test fun t09_album() {
        launch(true); tap("Album"); pause(1500); shot("60-album-vide")
        runBlocking {
            val names = listOf("cafe" to "Le café sous la pluie", "bike" to "Premier lever de soleil", "friends" to "Madrid d'en haut", "runners" to "Courir à deux", "journal" to "", "desk" to "Une soirée calme", "welcome" to "")
            names.forEachIndexed { i, (n, c) ->
                val src = Uri.parse("android.resource://app.lockin/" + Photos.assets.getValue(n))
                val s = app.repo.photos.import(src)!!
                app.repo.memories.put(Memory(photo = s.ref, caption = c, day = today.minusDays(i * 4L).toEpochDay(), ratio = s.ratio, createdAt = i.toLong()))
            }
        }
        pause(2500); shot("61-album"); up(); pause(700); shot("62-album-suite")
        launch(true); tap("Album"); pause(1500); drag(540, 1500, 540, 1000, 40); pause(1200); shot("63-avant-ouverture")
        tap("Le café sous la pluie"); pause(1500); shot("65-photo")
        drag(850, 1100, 200, 1100, 12); pause(1200); shot("66-photo-suivante")
        drag(540, 1000, 540, 1700, 10); pause(1500); shot("67-refermee")
        tap("Revivre"); pause(2500); shot("68-diaporama"); d.pressBack(); pause(800)
        tap("Par arc"); pause(1500); shot("69-par-arc")
    }

    @Test fun t10_reglages_et_sauvegarde() {
        launch(true); tap("Mon espace"); pause(1800); tap("Réglages"); await("Prénom"); shot("70-reglages"); up(2); pause(600); shot("71-reglages-suite"); up(2); pause(600); shot("72-reglages-fin")
        d.pressBack(); pause(700)
        val file = File(inst.targetContext.cacheDir, "essai.zip")
        runBlocking {
            listOf("cafe", "bike").forEachIndexed { i, n ->
                val p = app.repo.photos.import(Uri.parse("android.resource://app.lockin/" + Photos.assets.getValue(n)))!!
                app.repo.memories.put(Memory(photo = p.ref, caption = n, day = today.toEpochDay(), ratio = p.ratio, createdAt = i.toLong()))
            }
            val before = app.repo.snapshot()
            assertTrue(app.backup.export(Uri.fromFile(file))); assertTrue(file.length() > 100_000)
            app.repo.memories.clear(); app.repo.goals.clear()
            app.repo.photos.dir.listFiles()?.forEach { it.delete() }
            assertTrue(app.backup.import(Uri.fromFile(file)))
            val after = app.repo.snapshot()
            assertEquals(before, after)
            assertEquals(before.memories.map { it.photo }.toSet(), app.repo.photos.dir.listFiles()!!.map { "file:" + it.name }.toSet())
            // Un fichier quelconque ne doit rien casser.
            file.writeText("pas une archive"); assertTrue(!app.backup.import(Uri.fromFile(file))); assertEquals(after, app.repo.snapshot())
            assertTrue(app.repo.prefs.onboarded.first())
        }
    }

    @Test fun t11_galerie_android() {
        launch(true); tap("Album"); pause(1000); tap("Ajouter un souvenir"); pause(1000); shot("73-souvenir")
        await("Galerie"); tap("Galerie"); pause(5000); shot("74-selecteur")
        val item = d.findObject(By.descContains("Photo")) ?: d.findObject(By.descContains("photo"))
        if (item != null) { item.click(); pause(2500); d.findObject(By.textContains("Done"))?.click(); d.findObject(By.textContains("Terminé"))?.click(); pause(2000); shot("75-photo-choisie") }
        else { val b: Rect = Rect(0, 0, d.displayWidth, d.displayHeight); d.click(b.width() / 6, b.height() * 2 / 3); pause(2500); shot("75-photo-choisie") }
        if (d.currentPackageName != "app.lockin") d.pressBack()
    }

    @Test fun t12_statut() {
        runBlocking {
            val b = app.repo.resolved(today).first { it.open }
            app.repo.editDay(today) { l -> l.map { if (it.id == b.id) it.copy(status = Status.DONE) else it } }
            assertEquals(Status.DONE, app.repo.resolved(today).first { it.id == b.id }.status)
            assertTrue("la journée type reste intacte", app.repo.plan.blockList().filter { it.templateId != null }.all { it.open })
        }
        launch(true); pause(1200); shot("80-jour-final")
    }
}
