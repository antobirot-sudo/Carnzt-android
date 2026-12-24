package app.lockin.data

/** Exemples proposés pendant la première configuration. Aucune donnée personnelle ici : elles se saisissent dans l'app. */
object Seeds {

    val goals = listOf(
        Goal(
            category = "ECOLE", title = "Faire monter ma moyenne", unit = "/20", startValue = null, target = 15.0,
            steps = "14; 14,5", nextAction = "Réviser le français", nextDetail = "Retrouver les trois axes du commentaire.",
        ),
        Goal(
            category = "BOUTIQUE", title = "Rembourser l'accompagnement", unit = "€", startValue = 0.0, target = 0.0,
            nextAction = "Avancer sur la boutique", nextDetail = "Une seule tâche qui rapproche d'une vente.",
        ),
        // Une valeur inconnue reste vide jusqu'à la première mesure.
        Goal(
            category = "SPORT", title = "Courir 10\u00A0km en moins de 50\u00A0min", unit = "min", startValue = null, target = 50.0,
            nextAction = "Sortie course", nextDetail = "Partir facile, finir en contrôle.",
        ),
        Goal(
            category = "PERSO", title = "Faire avancer un projet personnel", unit = "étapes", startValue = 0.0, target = 5.0,
            steps = "1; 2; 3; 4", nextAction = "Choisir le projet", nextDetail = "Écrire la première étape en une phrase.",
        ),
        Goal(
            category = "AMIS", title = "Vivre 12 vraies sorties entre amis", unit = "sorties", startValue = 0.0, target = 12.0,
            steps = "3; 6; 9", nextAction = "Proposer une sortie", nextDetail = "Un lieu, une heure, un message.",
        ),
        Goal(
            category = "SCOUT", title = "Mener mon projet scout", unit = "étapes", startValue = 0.0, target = 4.0,
            steps = "1; 2; 3", nextAction = "Préparer la prochaine réunion", nextDetail = "Lister ce qu'il manque.",
        ),
    )

    private fun b(start: Int, len: Int, title: String, cat: Category, photo: String, detail: String = "", fixed: Boolean = false) =
        Block(title = title, detail = detail, category = cat.name, startMin = start, durationMin = len, photo = "asset:$photo", fixed = fixed)

    private fun h(h: Int, m: Int = 0) = h * 60 + m

    /** Une journée type par jour de semaine, calée sur les horaires saisis. */
    fun week(s: Settings): List<Pair<String, List<Block>>> {
        val up = s.wakeWeek
        val from = s.courseStart
        val to = s.courseEnd
        val c = Category.COURS
        val wake = b(up, 30, "Réveil", Category.REPOS, "window", "Lumière, eau, pas d'écran.", true)
        val dinner = b(h(20), 40, "Dîner", Category.REPOS, "th_diner", fixed = true)
        val shop = "Une seule tâche qui rapproche d'une vente."
        return listOf(
            "Lundi" to listOf(
                wake, b(from, to - from, "Cours", c, "th_trajet", fixed = true),
                b(to + 15, 60, "CDI", Category.ECOLE, "th_carnet", "Finir les devoirs avant de rentrer."),
                b(to + 90, 60, "Piscine", Category.SPORT, "ridge", "Nager à ton rythme."),
                dinner, b(h(20, 45), 60, "Boutique", Category.BOUTIQUE, "th_boutique", shop),
            ),
            "Mardi" to listOf(
                wake, b(from, h(12, 30) - from, "Cours", c, "th_trajet", fixed = true),
                b(h(12, 30), 45, "Pause du midi", Category.PERSO, "cafe", "Libre : avancer, manger dehors ou souffler."),
                b(h(13, 30), to - h(13, 30), "Cours", c, "th_trajet", fixed = true),
                b(to + 15, 60, "Sport", Category.SPORT, "runner"),
                b(to + 80, 20, "Douche", Category.REPOS, "th_maison"),
                b(to + 105, 45, "Devoirs", Category.ECOLE, "th_carnet", "Commencer par la matière la plus proche."),
                dinner, b(h(20, 45), 60, "Boutique", Category.BOUTIQUE, "th_boutique", shop),
            ),
            "Mercredi" to listOf(
                wake, b(from, to + 45 - from, "Grosse journée de cours", c, "th_trajet", fixed = true),
                b(to + 90, 20, "Reprise simple", Category.ECOLE, "journal", "Juste ranger les cours et choisir une chose."),
                dinner, b(h(20, 45), 30, "Révisions", Category.ECOLE, "window", "Une notion, une fiche."),
            ),
            "Jeudi" to listOf(
                wake, b(from, to - from, "Cours", c, "th_trajet", fixed = true),
                b(to + 60, 60, "Devoirs", Category.ECOLE, "th_carnet", "Commencer par la matière la plus proche."),
                dinner, b(h(20, 45), 60, "Boutique", Category.BOUTIQUE, "th_boutique", shop),
            ),
            "Vendredi" to listOf(
                wake, b(from, to - 60 - from, "Cours", c, "th_trajet", fixed = true),
                b(to - 30, 20, "Devoirs", Category.ECOLE, "th_carnet", "20 minutes pour partir l'esprit libre."),
                b(to + 10, 90, "Sortie à vélo", Category.SPORT, "bike"),
                dinner, b(h(20, 45), 60, "Boutique", Category.BOUTIQUE, "th_boutique", shop),
            ),
            "Samedi" to listOf(
                b(s.wakeWeekend, 30, "Réveil", Category.REPOS, "window", fixed = true),
                b(s.wakeWeekend + 35, 60, "Sport au lever du soleil", Category.SPORT, "runner"),
                b(h(10, 30), 90, "Projets personnels", Category.PERSO, "journal", "Le projet qui t'enthousiasme le plus."),
                b(h(13), 60, "Déjeuner", Category.REPOS, "th_diner", fixed = true),
                b(h(15), 150, "Scouts", Category.SCOUT, "peaks"),
                b(h(19, 30), 150, "Amis", Category.AMIS, "friends"),
            ),
            "Dimanche" to listOf(
                b(s.wakeWeekend, 30, "Réveil", Category.REPOS, "window", fixed = true),
                b(s.wakeWeekend + 35, 60, "Sport au lever du soleil", Category.SPORT, "bike"),
                b(h(10, 30), 90, "Projets personnels", Category.PERSO, "cafe"),
                b(h(13), 60, "Déjeuner", Category.REPOS, "th_diner", fixed = true),
                b(h(17, 30), 45, "Préparer la semaine", Category.ECOLE, "window", "Cartable, agenda, une priorité."),
            ),
        )
    }

    private fun c(title: String, detail: String, theme: String, photo: String) =
        Challenge(title = title, detail = detail, theme = theme, photo = "asset:$photo")

    val challenges = listOf(
        c("Changer de décor", "Travailler 45 min dans un café.", "Travail", "cafe"),
        c("Courir à deux", "Une sortie avec quelqu'un, sans regarder l'allure.", "Sport", "runners"),
        c("Rouler vers le soleil", "Une sortie à vélo au lever du jour.", "Sport", "bike"),
        c("Voir la ville d'en haut", "Trouver un point de vue sur Madrid, au crépuscule.", "Ville", "friends"),
        c("Un bureau inconnu", "Réviser une heure dans un endroit où tu n'es jamais allé.", "Travail", "window"),
        c("Rassembler", "Organiser une sortie avec au moins trois amis.", "Amis", "friends"),
        c("Matin sans réseaux", "Aucun réseau social avant midi.", "Esprit", "journal"),
        c("Le grand pas", "L'action que tu repousses pour ta boutique, aujourd'hui.", "Boutique", "desk"),
        c("Plus loin que d'habitude", "Un défi sportif que tu n'as jamais tenté.", "Sport", "runner"),
        c("Nuit productive", "Une soirée lampe allumée, téléphone dans une autre pièce.", "Travail", "desk"),
        c("Café sous la pluie", "Une heure de lecture à une table près de la vitre.", "Esprit", "cafe_nuit"),
        c("Premier de cordée", "Une randonnée avec du vrai dénivelé.", "Nature", "land_ecole"),
        c("Route inconnue", "Rentrer par un chemin que tu n'as jamais pris.", "Ville", "welcome"),
        c("Trois pages", "Écrire trois pages à la main sur ton année.", "Esprit", "journal"),
        c("Quartier neuf", "Explorer un quartier de Madrid sans carte pendant une heure.", "Ville", "cafe"),
        c("Table d'amis", "Cuisiner un vrai repas pour quelqu'un.", "Amis", "cafe_nuit"),
        c("Avant tout le monde", "Te lever 45 min plus tôt et savourer le calme.", "Esprit", "ridge"),
        c("Dehors quoi qu'il arrive", "Une séance dehors, même s'il pleut.", "Sport", "welcome"),
        c("Appel de fond", "Appeler quelqu'un que tu n'as pas entendu depuis des mois.", "Amis", "friends"),
        c("Crête", "Voir un lever de soleil depuis une hauteur.", "Nature", "dusk_wide"),
        c("Un client, une question", "Demander un avis honnête à une vraie personne sur ton offre.", "Boutique", "cafe"),
        c("Musée d'une heure", "Entrer, choisir une seule œuvre, y rester dix minutes.", "Ville", "cafe_nuit"),
        c("Grand froid", "Une sortie en montagne ou en forêt en hiver.", "Nature", "peaks"),
        c("Rendre service", "Aider quelqu'un sans qu'il l'ait demandé.", "Amis", "window"),
    )

    /** Photos intégrées proposées comme ambiance. */
    val ambiances = listOf("hero", "dusk_wide", "land_ecole", "land_boutique", "land_scout", "land_perso", "land_amis", "peaks", "ridge", "land_sport", "welcome", "journal", "desk", "window",
        "cafe", "cafe_nuit", "runners", "runner", "bike", "friends")

    /** Petites images, assez nettes pour une activité mais pas pour un plein écran. */
    val vignettes = listOf("th_carnet", "th_boutique", "th_trajet", "th_maison", "th_diner")
}
