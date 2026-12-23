package org.bananahealth;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** BananaOS plate: 3-unit border, lighter band on top, darker edge below, hard shadow. */
final class Box extends Drawable {
    private final Skin skin;
    private final int border, body;
    private final float radius;
    private final boolean flat;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private boolean active, down;

    Box(Skin skin, int border, float radius) {
        this(skin, border, skin.plate, radius, false);
    }

    /** flat: a solid chip or recessed tray, without band, edge or shadow. */
    Box(Skin skin, int border, int body, float radius, boolean flat) {
        this.skin = skin;
        this.border = border;
        this.body = body;
        this.radius = skin.dp(radius);
        this.flat = flat;
    }

    @Override public void draw(Canvas c) {
        float b = skin.dp(flat ? 2 : 3), shadow = flat ? 0 : skin.dp(3);
        rect.set(getBounds());
        rect.right -= shadow;
        rect.bottom -= shadow;
        if (!flat) {
            rect.offset(shadow, shadow);
            fill(c, 0x73000000, radius);
            rect.offset(down ? 0 : -shadow, down ? 0 : -shadow);
        }
        fill(c, active ? skin.dark ? Skin.ACCENT_LIGHT : Skin.CHARCOAL : border, radius);
        rect.inset(b, b);
        float inner = Math.max(0, radius - b);
        clip.rewind();
        clip.addRoundRect(rect, inner, inner, Path.Direction.CW);
        fill(c, active ? Skin.ACCENT : body, inner);
        if (flat) return;
        c.save();
        c.clipPath(clip);
        paint.setColor(active ? Skin.ACCENT_BAND : skin.plateBand);
        c.drawRect(rect.left, rect.top, rect.right, rect.top + skin.dp(4), paint);
        paint.setColor(active ? Skin.ACCENT_LOW : skin.plateLow);
        c.drawRect(rect.left, rect.bottom - skin.dp(4), rect.right, rect.bottom, paint);
        c.restore();
    }

    private void fill(Canvas c, int color, float r) {
        paint.setColor(color);
        c.drawRoundRect(rect, r, r, paint);
    }

    @Override public boolean isStateful() {
        return true;
    }

    @Override protected boolean onStateChange(int[] state) {
        boolean a = false, d = false;
        for (int s : state) {
            d |= s == android.R.attr.state_pressed;
            a |= s == android.R.attr.state_focused || s == android.R.attr.state_selected;
        }
        a |= d;
        if (a == active && d == down) return false;
        active = a;
        down = d;
        invalidateSelf();
        return true;
    }

    @Override public void setAlpha(int alpha) {}

    @Override public void setColorFilter(ColorFilter f) {}

    @Override public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
