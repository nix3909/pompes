package fr.perso.verset;

import android.content.Context;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Louis Segond 1910 (domaine public). Un verset = « référence<tabulation>texte ». */
final class Verses {
    static final String ALL = "Toute la Bible", NEW = "Nouveau Testament", PSALMS = "Psaumes", PROVERBS = "Proverbes",
            GOSPELS = "Évangiles", FAVORITES = "Mes favoris", MINE = "Mes versets";
    private static List<String> bible;

    private static List<String> lines(Context c, String file) {
        List<String> out = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getAssets().open(file), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) out.add(line);
        } catch (IOException e) { throw new IllegalStateException(e); }
        return out;
    }

    static List<String> themes(Context c) {
        Set<String> names = new LinkedHashSet<>();
        Collections.addAll(names, ALL, NEW, GOSPELS, PSALMS, PROVERBS);
        for (String line : lines(c, "themes.tsv")) names.add(line.substring(0, line.indexOf('\t')));
        Collections.addAll(names, FAVORITES, MINE);
        return new ArrayList<>(names);
    }

    private static List<String> pool(Context c, String theme) {
        Store store = new Store(c);
        List<String> out = new ArrayList<>();
        if (theme.equals(FAVORITES) || theme.equals(MINE)) {
            out.addAll(theme.equals(MINE) ? store.mine() : store.favorites());
            Collections.sort(out);
        } else {
            for (String line : lines(c, "themes.tsv"))
                if (line.startsWith(theme + "\t")) out.add(line.substring(theme.length() + 1));
        }
        if (!out.isEmpty()) return out;
        if (bible == null) bible = lines(c, "bible.tsv");
        String[] prefixes = theme.equals(PSALMS) ? new String[]{"Psaumes "} : theme.equals(PROVERBS) ? new String[]{"Proverbes "}
                : theme.equals(GOSPELS) ? new String[]{"Matthieu ", "Marc ", "Luc ", "Jean "} : null;
        if (theme.equals(NEW)) {
            int start = 0;
            while (start < bible.size() && !bible.get(start).startsWith("Matthieu ")) start++;
            return bible.subList(start, bible.size());
        }
        if (prefixes == null) return bible; // toute la Bible (ou une liste personnelle encore vide)
        for (String line : bible) for (String p : prefixes) if (line.startsWith(p)) out.add(line);
        return out;
    }

    /** Le verset suivant : différent à chaque fois. */
    static String next(Context c) {
        Store store = new Store(c);
        String theme = store.theme();
        List<String> pool = pool(c, theme);
        int position = store.get("pos:" + theme, 0);
        long seed = store.prefs.getLong("seed:" + theme, 0);
        if (seed == 0 || position >= pool.size()) { seed = System.nanoTime() | 1; position = 0; }
        String verse = pool.get(Deck.card(pool.size(), seed, position));
        store.prefs.edit().putInt("pos:" + theme, position + 1).putLong("seed:" + theme, seed).apply();
        return verse;
    }
}
