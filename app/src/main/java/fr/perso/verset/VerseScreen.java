package fr.perso.verset;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

/** L'écran qui montre un verset avec son compte à rebours. */
final class VerseScreen {
    // {fond, texte, accent} : Nuit, Parchemin, Ciel, Forêt.
    static final int[][] LOOKS = {{0xFF0C1022, 0xFFF4F1E8, 0xFFF5D581}, {0xFFF3E9D2, 0xFF2E2416, 0xFF8A5A1E},
            {0xFF12395C, 0xFFFFFFFF, 0xFF9FDBFF}, {0xFF10291F, 0xFFEDF5EC, 0xFF9BE3A8}};
    static final int NEVER = -1;

    final View view;
    private final TextView count;
    private final ProgressBar bar;
    private final Button skip;
    private final long total;
    private final int skipAfter;

    VerseScreen(Context c, String verse, Runnable close, Runnable quit) {
        Store store = new Store(c);
        int[] look = LOOKS[store.get("look", 0)];
        total = store.get("seconds", 15) * 1000L;
        skipAfter = store.get("skip", NEVER);
        int tab = verse.indexOf('\t');
        String reference = tab < 0 ? "" : verse.substring(0, tab), words = verse.substring(tab + 1);

        LinearLayout page = Ui.column(c);
        page.setBackgroundColor(look[0]);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setClickable(true);
        bar = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgressTintList(ColorStateList.valueOf(look[2]));
        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 10));
        wide.topMargin = Ui.dp(c, 30);
        page.addView(bar, wide);
        count = Ui.text(c, "", 18, look[2]);
        page.addView(count);

        ScrollView scroll = new ScrollView(c);
        scroll.setFillViewport(true);
        LinearLayout middle = Ui.column(c);
        middle.setGravity(Gravity.CENTER);
        TextView text = Ui.text(c, words, store.get("size", 24), look[1]);
        text.setGravity(Gravity.CENTER);
        text.setTypeface(Typeface.SERIF);
        text.setLineSpacing(0, 1.2f);
        middle.addView(text);
        TextView from = Ui.text(c, reference, 18, look[2]);
        from.setGravity(Gravity.CENTER);
        middle.addView(from);
        scroll.addView(middle);
        page.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        boolean[] kept = {store.favorites().contains(verse)};
        Button keep = Ui.button(c, kept[0] ? "❤ Gardé" : "♡ Garder ce verset", false, null);
        keep.setOnClickListener(v -> {
            kept[0] = !kept[0];
            new Store(c).favorite(verse, kept[0]);
            keep.setText(kept[0] ? "❤ Gardé" : "♡ Garder ce verset");
        });
        page.addView(keep);
        skip = Ui.button(c, "Continuer", true, v -> close.run());
        skip.setVisibility(skipAfter == 0 ? View.VISIBLE : View.GONE);
        page.addView(skip);
        if (quit != null) page.addView(Ui.button(c, "Quitter l'application", false, v -> quit.run()));
        view = page;
        update(0);
    }

    /** Met le compte à rebours à jour ; vrai quand le temps est écoulé. */
    boolean update(long elapsed) {
        long rest = Math.max(0, total - elapsed);
        count.setText((rest + 999) / 1000 + " s");
        bar.setProgress((int) (1000 * rest / total));
        if (skipAfter != NEVER && elapsed >= skipAfter * 1000L) skip.setVisibility(View.VISIBLE);
        return rest == 0;
    }
}
