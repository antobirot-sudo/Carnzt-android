package app.nival.data

import kotlinx.serialization.encodeToString

/** Contenu de départ : des réglages modifiables, jamais de fausses données d'activité. */
object Seeds {
    val sports = listOf(
        Sport("course", "Course", SportKind.DISTANCE, "run", "chaussure", 0, true, "Endurance", 40, true),
        Sport("muscu", "Musculation", SportKind.STRENGTH, "dumbbell", "halteres", 1, true, "Haut du corps", 45),
        Sport("natation", "Natation", SportKind.SWIM, "swim", "natation", 2, false, "Technique", 30),
        Sport("velo", "Vélo", SportKind.DISTANCE, "bike", "velo", 3, false, "Sortie", 60, true),
        Sport("escalade", "Escalade", SportKind.CLIMB, "climb", "escalade", 4, false, "Bloc", 90),
        Sport("boxe", "Boxe", SportKind.ROUNDS, "box", "boxe", 5, false, "Technique", 45),
        Sport("ski", "Ski", SportKind.SKI, "ski", "ski", 6, false, "Piste", 120, true),
        Sport("marche", "Marche", SportKind.DISTANCE, "walk", "marche", 7, false, "Promenade", 45, true),
        Sport("mobilite", "Mobilité", SportKind.FREE, "stretch", "mobilite", 8, false, "Étirements", 15),
        Sport("perso", "Sport libre", SportKind.FREE, "star", "chrono", 9, false, "Séance libre", 30, custom = true),
    )

    private fun e(id: Long, name: String, muscle: String, art: String, reps: Int, kg: Double, rest: Int, step: Double = 1.0, body: Boolean = false, sets: Int = 4) =
        Exercise(id, name, muscle, art, sets, reps, kg, rest, stepKg = step, bodyweight = body)

    // Charges de départ à zéro ou à la barre : l'app ne suggère jamais un poids.
    val exercises = listOf(
        e(1, "Développé couché", "Pectoraux", "banc", 10, 20.0, 120, 1.0),
        e(2, "Développé haltères", "Pectoraux", "halteres", 10, 8.0, 90),
        e(3, "Pompes", "Pectoraux", "mobilite", 12, 0.0, 75, body = true),
        e(4, "Tractions", "Dos", "traction", 6, 0.0, 120, body = true),
        e(5, "Rowing haltère", "Dos", "halteres", 10, 10.0, 90),
        e(6, "Rowing barre", "Dos", "barre", 10, 20.0, 120),
        e(7, "Développé militaire", "Épaules", "barre", 8, 20.0, 120),
        e(8, "Élévations latérales", "Épaules", "halteres", 12, 4.0, 60),
        e(9, "Curl biceps", "Bras", "halteres", 12, 6.0, 60),
        e(10, "Extensions triceps", "Bras", "halteres", 12, 6.0, 60),
        e(11, "Squat", "Jambes", "barre", 8, 20.0, 150),
        e(12, "Soulevé de terre", "Chaîne postérieure", "barre", 6, 20.0, 150),
        e(13, "Fentes", "Jambes", "halteres", 10, 6.0, 90),
        e(14, "Squat gobelet", "Jambes", "kettlebell", 12, 8.0, 90),
        e(15, "Balancier kettlebell", "Chaîne postérieure", "kettlebell", 15, 8.0, 75),
        e(16, "Gainage", "Abdominaux", "mobilite", 45, 0.0, 60, body = true, sets = 3),
        e(17, "Relevés de jambes", "Abdominaux", "traction", 12, 0.0, 60, body = true, sets = 3),
        e(18, "Roue abdominale", "Abdominaux", "roue", 8, 0.0, 75, body = true, sets = 3),
    )

    private fun t(id: Long, name: String, vararg ids: Long) = WorkoutTemplate(
        id, "modele-$id", name,
        items = Json.encodeToString(ids.map { i -> exercises.first { it.id == i }.let { PlanItem(i, it.sets, it.reps, it.weightKg, it.restSec) } }),
        position = id.toInt(),
    )

    val templates = listOf(
        t(1, "Haut du corps", 1, 5, 7, 8, 9),
        t(2, "Bas du corps", 11, 13, 15, 14),
        t(3, "Full body", 14, 3, 5, 13, 16),
        t(4, "Abdominaux", 16, 17, 18),
    )

    val containers = listOf(
        WaterContainer(1, "Tasse", 150, "cup", 0),
        WaterContainer(2, "Verre", 250, "glass", 1),
        WaterContainer(3, "Gourde", 500, "flask", 2),
        WaterContainer(4, "Bouteille", 330, "bottle", 3),
    )

    val reminders = listOf(
        Reminder("eau1", "Boire un verre", 10 * 60 + 30, quietHours = 2),
        Reminder("eau2", "Boire un verre", 16 * 60, quietHours = 2),
        Reminder("coucher", "Préparer la nuit", 21 * 60 + 30),
        Reminder("sport", "Séance prévue", 17 * 60 + 30, days = 0b0101010),
    )
}
