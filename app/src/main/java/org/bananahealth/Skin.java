package org.bananahealth;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.widget.TextView;

/** Colours, type and sizes from the BananaOS graphical profile 1.0, dark and light. */
final class Skin {
    static final int CHARCOAL = 0xff17161c, BRAND = 0xff262219, LEAF = 0xff56bf6b, RED = 0xffff3b4a;
    static final int ACCENT = 0xfff0b429, ACCENT_LIGHT = 0xffffe68a, ACCENT_BAND = 0xffffcf5c, ACCENT_LOW = 0xffc98f12;

    final boolean dark;
    final int screen, band, frame, ink, muted, line, edge, title, plateBand, plate, plateLow, key, keyInk, warn;
    final Typeface medium, regular, reading;
    private final Context context;

    Skin(Context c) {
        context = c;
        dark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_NO;
        screen = dark ? 0xff17161c : 0xfff3efe6;
        band = dark ? 0xff2e2b33 : 0xfffdfcf9;
        frame = dark ? 0xff0b0a0d : 0xffd4ccbd;
        ink = dark ? 0xfff1ede2 : 0xff2a2620;
        muted = dark ? 0xffa39d8e : 0xff6b6252;
        line = dark ? 0xff8a8374 : 0xffa69d8c;
        edge = dark ? 0xffe8e2d3 : 0xff3a342c;
        title = dark ? 0xfffff6dc : 0xff2a2620;
        plateBand = dark ? 0xff3a3540 : 0xffffffff;
        plate = dark ? 0xff17161c : 0xfff6f2ea;
        plateLow = dark ? 0xff0b0a0d : 0xffd8d0c0;
        key = dark ? 0xfff1ede2 : 0xff3a342c;
        keyInk = dark ? 0xff17161c : 0xfff2f6fa;
        warn = dark ? 0xffff8a90 : 0xffb3202e;
        medium = c.getResources().getFont(R.font.pixelify_medium);
        regular = c.getResources().getFont(R.font.pixelify_regular);
        reading = c.getResources().getFont(R.font.inter_regular);
    }

    int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.getResources().getDisplayMetrics()));
    }

    /** Text that turns charcoal while the plate around it is selected. */
    TextView text(CharSequence s, Typeface face, float size, int color) {
        TextView t = new TextView(context);
        t.setText(s);
        t.setTypeface(face);
        if (face != reading) t.setFontFeatureSettings("'liga' 0"); // Pixelify Sans' "fi" reads as an A.
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        t.setIncludeFontPadding(false);
        t.setDuplicateParentStateEnabled(true);
        t.setTextColor(new ColorStateList(new int[][] {{android.R.attr.state_focused}, {android.R.attr.state_pressed},
            {android.R.attr.state_selected}, {}}, new int[] {CHARCOAL, CHARCOAL, CHARCOAL, color}));
        return t;
    }

    TextView body(CharSequence s) {
        TextView t = text(s, reading, 14, ink);
        t.setLineSpacing(0, 1.3f);
        return t;
    }
}
