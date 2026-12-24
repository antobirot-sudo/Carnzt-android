package app.lockin.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class Backup(
    val version: Int = 1,
    val settings: Settings,
    val arcs: List<Arc>,
    val goals: List<Goal>,
    val progress: List<Progress>,
    val templates: List<DayTemplate>,
    val slots: List<WeekSlot>,
    val blocks: List<Block>,
    val customDays: List<CustomDay>,
    val sessions: List<Session>,
    val challenges: List<Challenge>,
    val weeks: List<WeekChallenge>,
    val memories: List<Memory>,
)

/** Une sauvegarde = un fichier .zip : `lockin.json` et le dossier `photos/`. */
class BackupStore(private val context: Context, private val repo: Repo) {
    private val json = "lockin.json"

    suspend fun export(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val data = AppJson.encodeToString(repo.snapshot())
            context.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
                ZipOutputStream(out.buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry(json))
                    zip.write(data.toByteArray())
                    zip.closeEntry()
                    repo.photos.dir.listFiles().orEmpty().forEach { f ->
                        zip.putNextEntry(ZipEntry("photos/${f.name}"))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }.isSuccess
    }

    /** Lit et vérifie tout le fichier avant de toucher aux données actuelles. */
    suspend fun import(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val staging = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        val ok = runCatching {
            var data: Backup? = null
            context.contentResolver.openInputStream(uri)!!.use { input ->
                ZipInputStream(input.buffered()).use { zip ->
                    generateSequence { zip.nextEntry }.forEach { e ->
                        when {
                            e.name == json -> data = AppJson.decodeFromString<Backup>(zip.readBytes().decodeToString())
                            e.name.startsWith("photos/") && !e.isDirectory -> {
                                // Seul le nom est gardé : une archive ne peut pas écrire ailleurs.
                                val name = File(e.name).name
                                File(staging, name).outputStream().use { zip.copyTo(it) }
                            }
                        }
                    }
                }
            }
            val backup = requireNotNull(data) { "Sauvegarde illisible" }
            staging.listFiles().orEmpty().forEach { it.copyTo(File(repo.photos.dir, it.name), overwrite = true) }
            repo.restore(backup)
        }.isSuccess
        staging.deleteRecursively()
        ok
    }
}
