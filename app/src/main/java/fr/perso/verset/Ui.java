package fr.perso.verset;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Petits morceaux d'interface aux mêmes couleurs partout. */
final class Ui {
    static final int BG = 0xFF0C1022, CARD = 0xFF171D38, INK = 0xFFF4F1E8, MUTED = 0xFFA3A8C3, GOLD = 0xFFF5D581;

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static TextView text(Context c, String s, float size, int color) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setPadding(0, dp(c, 6), 0, dp(c, 6));
        return t;
    }

    static GradientDrawable round(Context c, int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color); shape.setCornerRadius(dp(c, radius));
        return shape;
    }

    static Button button(Context c, String s, boolean main, View.OnClickListener click) {
        Button b = new Button(c);
        b.setText(s); b.setAllCaps(false); b.setTextSize(16);
        b.setTextColor(main ? 0xFF1B1406 : INK);
        b.setBackground(round(c, main ? GOLD : 0xFF262E52, 14));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, 8);
        b.setLayoutParams(p);
        return b;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(c, 18);
        l.setPadding(pad, pad, pad, pad);
        return l;
    }

    static LinearLayout card(LinearLayout page, String title) {
        Context c = page.getContext();
        LinearLayout l = column(c);
        l.setBackground(round(c, CARD, 22));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, 14);
        page.addView(l, p);
        l.addView(text(c, title, 19, INK));
        return l;
    }
}
