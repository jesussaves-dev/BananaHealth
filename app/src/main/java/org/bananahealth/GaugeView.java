package org.bananahealth;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;
import org.bananahealth.core.Item;

/**
 * Wear: ten bananas, one per 10% band, coloured up to the band the chip reported. It shows bands because
 * bands are all the chip gives. Spare blocks: three named lamps for the three standard states.
 */
final class GaugeView extends View {
    private static final String[] SPRITE = {
        ".........oo.",
        "........osso",
        "........oso.",
        ".......olyo.",
        ".......olyo.",
        "......olymo.",
        "oo...olyymo.",
        "osooolyymmo.",
        "omllyyymmo..",
        ".ommmmmmo...",
        "..oooooo....",
    };
    private static final String[] SPARE = {"NORMAL", "WARNING", "CRITICAL"};
    private static final int[] LAMP = {Skin.LEAF, Skin.ACCENT, Skin.RED};
    /** light, body, shade, spots: unripe, ripe, spotted, overripe. */
    private static final int[][] RIPE = {
        {0xffd6f5a0, 0xff8fce4a, 0xff56962c}, {0xfffff4aa, 0xffffd640, 0xffd68412},
        {0xffffd98a, 0xfff0a22c, 0xffa85c12}, {0xffc08a4c, 0xff8a5426, 0xff5a3214}};

    private final Skin skin;
    private final Item item;
    private final int scale;
    private final Bitmap[] fruit = new Bitmap[RIPE.length];
    private final Bitmap empty;
    private final Paint paint = new Paint();
    private final Rect target = new Rect();

    GaugeView(android.content.Context c, Skin skin, Item item) {
        super(c);
        this.skin = skin;
        this.item = item;
        scale = Math.max(1, skin.dp(2));
        for (int i = 0; i < RIPE.length; i++) fruit[i] = sprite(RIPE[i], 0xff000000, 0xff784c1e);
        empty = sprite(new int[] {0, 0, 0}, skin.dark ? 0xff5a5550 : 0xffb5ab99, 0);
        setBackground(new Box(skin, skin.dark ? 0xff000000 : skin.line, skin.dark ? 0xff0f0e13 : 0xffe9e2d4, 8, true));
        paint.setTypeface(skin.medium);
        paint.setAntiAlias(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private static Bitmap sprite(int[] c, int outline, int stem) {
        Bitmap b = Bitmap.createBitmap(SPRITE[0].length(), SPRITE.length, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < b.getHeight(); y++)
            for (int x = 0; x < b.getWidth(); x++)
                switch (SPRITE[y].charAt(x)) {
                    case 'o': b.setPixel(x, y, outline); break;
                    case 's': b.setPixel(x, y, stem); break;
                    case 'l': b.setPixel(x, y, c[0]); break;
                    case 'y': b.setPixel(x, y, c[1]); break;
                    case 'm': b.setPixel(x, y, c[2]); break;
                    default: break;
                }
        return b;
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), SPRITE.length * scale + skin.dp(10));
    }

    @Override protected void onDraw(Canvas c) {
        if (item.gauge == Item.Gauge.WEAR) bananas(c);
        else lamps(c);
    }

    private void bananas(Canvas c) {
        int w = empty.getWidth() * scale, h = empty.getHeight() * scale, pad = skin.dp(8);
        float step = Math.min(w + skin.dp(8), (getWidth() - 2 * pad - w) / 9f);
        paint.setFilterBitmap(false);
        for (int i = 0; i < 10; i++) {
            Bitmap b = i >= item.level ? empty : fruit[i < 3 ? 0 : i < 6 ? 1 : i < 9 ? 2 : 3];
            int x = pad + Math.round(i * step), y = (getHeight() - h) / 2;
            target.set(x, y, x + w, y + h);
            c.drawBitmap(b, null, target, paint);
        }
    }

    private void lamps(Canvas c) {
        float each = (getWidth() - skin.dp(12)) / 3f, r = skin.dp(6), y = getHeight() / 2f;
        paint.setTextSize(skin.dp(13));
        for (int i = 0; i < 3; i++) {
            boolean lit = item.level == i + 1;
            float x = skin.dp(10) + i * each;
            paint.setColor(lit ? 0xff000000 : skin.dark ? 0xff5a5550 : 0xffb5ab99);
            c.drawRect(x, y - r, x + 2 * r, y + r, paint);
            paint.setColor(lit ? LAMP[i] : skin.dark ? 0xff0f0e13 : 0xffe9e2d4);
            c.drawRect(x + scale, y - r + scale, x + 2 * r - scale, y + r - scale, paint);
            paint.setColor(lit ? skin.title : skin.muted);
            c.drawText(lit ? item.value.toUpperCase(java.util.Locale.ROOT) : SPARE[i], x + 2 * r + skin.dp(6), y + skin.dp(5), paint);
        }
    }
}
