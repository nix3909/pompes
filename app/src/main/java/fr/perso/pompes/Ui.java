package fr.perso.pompes;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Petits morceaux d'interface aux mêmes couleurs partout. */
final class Ui {
    static final int BG = 0xFF080913, CARD = 0xFF121427, INK = 0xFFF2F3FF, MUTED = 0xFF989CC4, MINT = 0xFF3DFFC0;

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static TextView text(Context c, String s, int size, int color) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setPadding(0, dp(c, 6), 0, dp(c, 6));
        return t;
    }

    static Button button(Context c, String s, boolean main, View.OnClickListener click) {
        Button b = new Button(c);
        b.setText(s); b.setAllCaps(false); b.setTextSize(16);
        b.setTextColor(main ? Color.BLACK : INK);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(main ? MINT : CARD); shape.setCornerRadius(dp(c, 14));
        b.setBackground(shape);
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
}
