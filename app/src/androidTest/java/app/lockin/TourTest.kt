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
import app.lockin.ui.kit.PhotoLab
import app.lockin.ui.screens.Lab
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
        inst.uiAutomation.clearCache()
        d.wait(Until.hasObject(By.text(text)), wait)?.let { d.findObject(By.text(text))?.let { o -> return o } }
        d.findObject(By.descContains(text))?.let { return it }
        d.findObject(By.textContains(text))?.let { return it }
        shot("echec-" + text.filter { it.isLetterOrDigit() }); d.dumpWindowHierarchy(File(dir, "arbre-" + text.filter { it.isLetterOrDigit() } + ".xml"))
        throw AssertionError("Introuvable : $text")
    }

    private fun tap(text: String) { val c = find(text).visibleCenter; d.click(c.x, c.y); pause(700) }
    private fun has(text: String) = inst.uiAutomation.clearCache().let { d.hasObject(By.textContains(text)) || d.hasObject(By.descContains(text)) }
    private fun up(n: Int = 1) = repeat(n) { drag(540, 1650, 540, 800, 18); pause(500) }
    /** Ouvre un objectif, remplit un champ, garde. */
    private fun fill(goal: String, field: String, value: String) {
        tap(goal); pause(900)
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
        tap("Entrer dans Lock-in"); await("Mes objectifs"); await("Ensuite"); pause(3000); shot("10-jour")
        runBlocking {
            assertEquals("Alex", app.repo.prefs.current().firstName)
            assertEquals(3, app.repo.goals.list().size)
            assertEquals("Kaizen Arc", app.repo.arcs.list().single().name)
        }
    }

    @Test fun t02_reprise() {
        launch(); await("La soirée reste à toi.")
        tap("Reprendre"); await("Combien de temps"); pause(1000); shot("11-reprise")
        drag(700, 1010, 380, 1010, 14); pause(1200); shot("12-reprise-molette")
        tap("Réorganiser"); pause(1300); shot("13-reorganiser"); d.pressBack(); pause(700)
        tap("Décaler"); pause(900); shot("14-decaler"); d.pressBack(); pause(700)
        tap("Commencer"); await("Arrêter"); pause(2500); shot("20-minuteur")
        assertEquals(Phase.RUNNING, app.timer.state.value?.phase)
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
        val a = app.timer.state.value!!.remainingMs(app.timer.now())
        d.pressHome(); pause(5000); d.openNotification(); pause(1500); shot("23-notification")
        assertTrue("notification", d.hasObject(By.textContains("5 min")) || d.hasObject(By.text("Pause")))
        d.pressBack(); launch()
        val b = app.timer.state.value!!.remainingMs(app.timer.now())
        assertTrue("écart ${a - b}", a - b in 5000..20_000)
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
        launch(true); await("Mes objectifs"); tap("Cap"); await("Ajouter une progression"); pause(4000); shot("30-cap-ecole")
        tap("Boutique"); pause(420); shot("31-cap-transition"); pause(3000); shot("32-cap-boutique")
        tap("Sport"); pause(3500); shot("33-cap-sport")
        tap("École"); pause(3000)
        tap("Ajouter une progression"); await("Une note")
        val f = d.findObjects(By.clazz("android.widget.EditText")); f[0].text = "13"; pause(400); f[1].text = "Commentaire réussi"; pause(400)
        hideKeyboard(); shot("34-progression")
        d.waitForIdle(); if (!has("Enregistrer")) up(); tap("Enregistrer"); pause(3500); shot("35-cap-apres")
        runBlocking { assertEquals(13.0, app.repo.goals.progressList().single().value, 0.0) }
        up(); pause(800); shot("36-cap-detail")
        tap("Historique"); pause(900); shot("37-cap-historique"); d.pressBack(); pause(600)
    }

    @Test fun t07_semaine() {
        launch(true)
        up(); tap("Ensuite"); await("Ma semaine"); pause(2000); shot("40-semaine")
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
        drag(820, 1000, 260, 1000, 12); pause(1300); shot("51-defis-suivant")
        tap("Choisir ce défi"); pause(1600); shot("52-defi-choisi")
        tap("Planifier"); await("Quand ?"); shot("53-planifier"); tap("Planifier le défi"); pause(1600); shot("54-defi-planifie")
        runBlocking { assertNotNull(app.repo.challenges.weekList().single().day) }
        tap("Bibliothèque de défis"); pause(1200); shot("55-bibliotheque"); d.pressBack(); pause(700)
        hold("Maintenir pour valider", 3000); pause(2200); shot("56-defi-vecu-souvenir")
        runBlocking { assertNotNull(app.repo.challenges.weekList().single().doneAt) }
        d.pressBack(); pause(1200); shot("57-defi-vecu")
    }

    private fun essaiDefis(nom: String) {
        launch(true); await("Mes objectifs"); tap("Défis"); await("Défi de la semaine"); pause(6000); shot("lab-$nom")
        drag(820, 1000, 260, 1000, 12); pause(4000); shot("lab-$nom-2")
    }
    @Test fun t20_sans_decor() { Lab.backdrop = false; essaiDefis("sans-decor") }
    @Test fun t21_sans_cartes() { Lab.deck = false; essaiDefis("sans-cartes") }
    @Test fun t22_sans_texte() { Lab.face = false; essaiDefis("sans-texte") }
    @Test fun t23_images_logicielles() { PhotoLab.hardware = false; essaiDefis("images-logicielles") }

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
        launch(true); tap("Réglages"); await("Prénom"); shot("70-reglages"); up(2); pause(600); shot("71-reglages-suite"); up(2); pause(600); shot("72-reglages-fin")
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
