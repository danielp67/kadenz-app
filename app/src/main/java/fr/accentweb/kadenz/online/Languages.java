package fr.accentweb.kadenz.online;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Les 14 langues du jeu (les mêmes que Speed Math). Chaque langue est affichée dans sa propre langue :
 * un joueur qui s'est trompé de langue doit pouvoir la retrouver.
 */
public final class Languages {

    public static final class Lang {
        public final String tag, name;
        Lang(String tag, String name) { this.tag = tag; this.name = name; }
    }

    public static final List<Lang> ALL;
    static {
        List<Lang> l = new ArrayList<>();
        l.add(new Lang("en-US", "English (United States)"));
        l.add(new Lang("en-AU", "English (Australia)"));
        l.add(new Lang("en-GB", "English (United Kingdom)"));
        l.add(new Lang("fr-FR", "Français (France)"));
        l.add(new Lang("fr-CA", "Français (Canada)"));
        l.add(new Lang("es-ES", "Español (España)"));
        l.add(new Lang("es-419", "Español (Latinoamérica)"));
        l.add(new Lang("es-US", "Español (Estados Unidos)"));
        l.add(new Lang("it", "Italiano"));
        l.add(new Lang("pt-BR", "Português (Brasil)"));
        l.add(new Lang("pt-PT", "Português (Portugal)"));
        l.add(new Lang("ru", "Русский"));
        l.add(new Lang("zh-CN", "简体中文"));
        l.add(new Lang("pa", "ਪੰਜਾਬੀ"));
        ALL = Collections.unmodifiableList(l);
    }

    private Languages() {}

    public static Lang byTag(String tag) {
        for (Lang l : ALL) if (l.tag.equalsIgnoreCase(tag)) return l;
        return null;
    }

    /** Langue prise en charge la plus proche d'une langue système (ex. "fr-BE" -> "fr-FR", "es-MX" -> "es-419"). */
    public static String nearest(String languageTag) {
        if (languageTag == null || languageTag.isEmpty()) return "en-US";
        String[] p = languageTag.replace('_', '-').split("-");
        String lang = p[0].toLowerCase(Locale.ROOT);
        String region = "";
        for (int i = 1; i < p.length; i++) if (p[i].length() == 2 || p[i].length() == 3 && Character.isDigit(p[i].charAt(0))) region = p[i].toUpperCase(Locale.ROOT);
        switch (lang) {
            case "en":
                if (region.equals("AU") || region.equals("NZ")) return "en-AU";
                if (region.equals("GB") || region.equals("IE") || region.equals("IN") || region.equals("ZA")) return "en-GB";
                return "en-US";
            case "fr": return region.equals("CA") ? "fr-CA" : "fr-FR";
            case "es":
                if (region.equals("ES")) return "es-ES";
                if (region.equals("US")) return "es-US";
                return region.isEmpty() ? "es-ES" : "es-419";
            case "pt": return region.equals("PT") || region.equals("AO") || region.equals("MZ") ? "pt-PT" : "pt-BR";
            case "it": return "it";
            case "ru": return "ru";
            case "zh": return "zh-CN";
            case "pa": return "pa";
            default:   return "en-US";
        }
    }
}
