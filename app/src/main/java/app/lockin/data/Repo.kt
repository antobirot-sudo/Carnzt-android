package app.lockin.data

import androidx.room.withTransaction
import java.time.LocalDate

/** Écritures métier : une opération = une transaction. Les lectures passent par les Flow des DAO. */
class Repo(private val db: Db, val prefs: Prefs, val photos: Photos) {
    val arcs = db.arcs()
    val goals = db.goals()
    val plan = db.plan()
    val sessions = db.sessions()
    val challenges = db.challenges()
    val memories = db.memories()

    suspend fun resolved(day: LocalDate): List<Block> = Planner.blocksFor(
        day, prefs.current(), plan.blockList(), plan.slotList(), plan.customDayList().map { it.day }.toSet(),
    )

    /** Modifie une seule date. Une journée type est d'abord copiée : le modèle reste intact. */
    suspend fun editDay(day: LocalDate, change: (List<Block>) -> List<Block>) {
        val epoch = day.toEpochDay()
        val settings = prefs.current()
        db.withTransaction {
            val current = Planner.blocksFor(day, settings, plan.blockList(), plan.slotList(), plan.customDayList().map { it.day }.toSet())
            val updated = change(current).map { if (it.day == epoch) it else it.copy(id = 0, day = epoch, templateId = null) }
            plan.deleteBlocksOn(epoch)
            plan.putBlocks(updated)
            plan.putCustomDay(CustomDay(epoch))
        }
    }

    /** Fige la date et renvoie l'activité correspondante, avec son identifiant définitif. */
    suspend fun pin(day: LocalDate, block: Block): Block {
        if (block.day == day.toEpochDay()) return block
        editDay(day) { it }
        return plan.blocksOn(day.toEpochDay()).firstOrNull { it.title == block.title && it.startMin == block.startMin } ?: block
    }

    suspend fun resetDay(day: LocalDate) = db.withTransaction {
        plan.deleteBlocksOn(day.toEpochDay())
        plan.deleteCustomDay(day.toEpochDay())
    }

    suspend fun deleteTemplate(id: Long) = db.withTransaction {
        plan.deleteBlocksOf(id)
        plan.deleteSlotsOf(id)
        plan.deleteTemplate(id)
    }

    suspend fun copyTemplate(id: Long, name: String): Long = db.withTransaction {
        val copy = plan.putTemplate(DayTemplate(name = name))
        plan.putBlocks(plan.blocksOf(id).map { it.copy(id = 0, templateId = copy) })
        copy
    }

    suspend fun saveGoal(goal: Goal): Long = db.withTransaction {
        if (goal.id == 0L) goals.insert(goal.copy(position = goals.list().size)) else {
            goals.upsert(goal); goal.id
        }
    }

    suspend fun deleteGoal(goal: Goal) = db.withTransaction {
        goals.deleteProgressOf(goal.id)
        plan.unlinkGoal(goal.id)
        goals.delete(goal.id)
    }

    /** La première mesure fixe aussi le point de départ quand il était inconnu. */
    suspend fun addProgress(goal: Goal, value: Double, note: String, photo: String?, at: Long) = db.withTransaction {
        goals.addProgress(Progress(goalId = goal.id, value = value, note = note, photo = photo, createdAt = at))
        if (goal.startValue == null) goals.upsert(goal.copy(startValue = value))
    }

    suspend fun completeChallenge(week: WeekChallenge, at: Long) = db.withTransaction {
        challenges.putWeek(week.copy(doneAt = at))
        challenges.list().firstOrNull { it.id == week.challengeId }?.let { challenges.put(it.copy(doneCount = it.doneCount + 1)) }
    }

    suspend fun deleteMemory(m: Memory) {
        memories.delete(m.id)
        photos.delete(m.photo)
    }

    /** Écrit tout ce que la première ouverture a recueilli. */
    suspend fun onboard(settings: Settings, arc: Arc, goalList: List<Goal>) {
        db.withTransaction {
            arcs.clear(); goals.clear(); goals.clearProgress()
            plan.clearBlocks(); plan.clearSlots(); plan.clearTemplates(); plan.clearCustomDays()
            val arcId = arcs.put(arc)
            val ids = HashMap<String, Long>()
            goalList.forEachIndexed { i, g -> ids[g.category] = goals.insert(g.copy(id = 0, position = i)) }
            Seeds.week(settings).forEachIndexed { i, (name, blocks) ->
                val t = plan.putTemplate(DayTemplate(name = name))
                plan.putBlocks(blocks.map { it.copy(templateId = t, goalId = ids[it.category]) })
                plan.putSlot(WeekSlot("A", i + 1, t))
                plan.putSlot(WeekSlot("B", i + 1, t))
            }
            if (challenges.list().isEmpty()) challenges.putAll(Seeds.challenges)
            prefs.update { settings.copy(activeArcId = arcId, weekARef = Planner.monday(LocalDate.now()).toEpochDay()) }
        }
        prefs.setOnboarded(true)
    }

    suspend fun snapshot() = Backup(
        settings = prefs.current(), arcs = arcs.list(), goals = goals.list(), progress = goals.progressList(),
        templates = plan.templateList(), slots = plan.slotList(), blocks = plan.blockList(), customDays = plan.customDayList(),
        sessions = sessions.list(), challenges = challenges.list(), weeks = challenges.weekList(), memories = memories.list(),
    )

    suspend fun restore(b: Backup) {
        db.withTransaction {
            arcs.clear(); goals.clear(); goals.clearProgress(); sessions.clear(); memories.clear()
            plan.clearBlocks(); plan.clearSlots(); plan.clearTemplates(); plan.clearCustomDays()
            challenges.clear(); challenges.clearWeeks()
            b.arcs.forEach { arcs.put(it) }
            b.goals.forEach { goals.insert(it) }
            b.progress.forEach { goals.addProgress(it) }
            b.templates.forEach { plan.putTemplate(it) }
            b.slots.forEach { plan.putSlot(it) }
            plan.putBlocks(b.blocks)
            b.customDays.forEach { plan.putCustomDay(it) }
            b.sessions.forEach { sessions.put(it) }
            challenges.putAll(b.challenges)
            b.weeks.forEach { challenges.putWeek(it) }
            b.memories.forEach { memories.put(it) }
        }
        prefs.update { b.settings }
        prefs.setOnboarded(true)
    }
}
