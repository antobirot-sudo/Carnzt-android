package app.sobre;

/** Lit la barre d'adresse du navigateur. Java pur, testable. */
final class Web {
    static final int OTHER = 0, BLOCKED = 1, INSTAGRAM = 2, MESSAGES = 3;

    static int kind(String text) {
        if (text == null) return OTHER;
        String u = text.replaceAll("[\\u200e\\u200f\\u202a-\\u202e\\u2066-\\u2069]", "").trim().toLowerCase();
        if (u.indexOf(' ') >= 0) return OTHER;
        u = u.replaceFirst("^https?://", "").replaceFirst("^(www\\.|m\\.)", "");
        int cut = u.indexOf('/');
        String host = cut < 0 ? u : u.substring(0, cut);
        String path = cut < 0 ? "" : u.substring(cut + 1).split("[?#]", 2)[0];
        String first = path.split("/", 2)[0];
        if (host.equals("youtube.com")) return first.equals("shorts") ? BLOCKED : OTHER;
        if (!host.equals("instagram.com")) return OTHER;
        if (first.equals("reel") || first.equals("reels")) return BLOCKED;
        if (first.equals("explore") && !path.startsWith("explore/search")) return BLOCKED;
        return first.equals("direct") ? MESSAGES : INSTAGRAM;
    }
}
