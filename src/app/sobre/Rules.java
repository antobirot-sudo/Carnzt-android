package app.sobre;

/** Règles fixes. Pour les changer, il faut recompiler. */
final class Rules {
    static final int LIMIT = 30 * 60;   // secondes par jour, hors messages
    static final int BONUS = 5 * 60;    // une seule fois par jour
    static final int WAIT = 5 * 60;     // attente avant la rallonge
    private Rules() {}
}
