package org.bananahealth;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.BitmapFactory;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.bananahealth.core.Diagnosis;
import org.bananahealth.core.Item;
import org.bananahealth.core.ReportText;
import org.bananahealth.core.Status;

public final class MainActivity extends Activity {
    private static final String[] TABS = {"HEALTH", "DETAILS", "GUIDE", "REPORT"};
    private static final int SAVE = 1, MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final String TAPROOT = "https://github.com/jesussaves-dev/Taproot";

    private Skin skin;
    private LinearLayout page;
    private ScrollView scroll;
    private TextView status;
    private final TextView[] tabs = new TextView[TABS.length];
    private int tab;
    private Diagnosis diagnosis;
    private boolean busy;
    private String notice = "";

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (saved != null) tab = saved.getInt("tab");
        build();
        read(false);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        build();
    }

    // ---- reading

    private void read(boolean root) {
        if (busy) return;
        busy = true;
        notice = root ? "Waiting for your root manager. Allow or deny there." : "Reading storage\u2026";
        show();
        new Thread(() -> {
            Collector.Result r = Collector.run(getApplicationContext(), root);
            runOnUiThread(() -> finished(r, root));
        }, "collector").start();
    }

    private void finished(Collector.Result r, boolean root) {
        if (isDestroyed()) return;
        busy = false;
        notice = "";
        if (r.outcome == Collector.Outcome.READ) diagnosis = Diagnosis.of(r.snapshot);
        else if (root) notice = refusal(r.outcome);
        else notice = "Reading failed. Choose Read again.";
        show();
    }

    private static String refusal(Collector.Outcome o) {
        switch (o) {
            case NO_SU: return "This device has no root access that BananaHealth can use. Nothing changed. The values "
                + "readable without root are still shown.";
            case REFUSED: return "Root access was refused, so nothing was read with root. To change this, allow "
                + "BananaHealth in your root manager and try again.";
            case TIMED_OUT: return "No answer came from the root manager in time. Nothing was read with root. Try again.";
            default: return "Reading with root failed. Try again.";
        }
    }

    // ---- frame

    private void build() {
        skin = new Skin(this);
        LinearLayout root = column();
        root.setBackground(wallpaper());
        int side = skin.dp(16);
        root.setPadding(side, skin.dp(14), side, skin.dp(8));
        root.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(side + in.getSystemWindowInsetLeft(), skin.dp(14) + in.getSystemWindowInsetTop(),
                side + in.getSystemWindowInsetRight(), skin.dp(8) + in.getSystemWindowInsetBottom());
            return in;
        });

        boolean wide = wide();
        LinearLayout tabRow = row();
        tabRow.addView(cap("L1"));
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            TextView t = skin.text(TABS[i], skin.medium, 16, skin.ink);
            t.setDuplicateParentStateEnabled(false);
            t.setBackground(new Box(skin, skin.line, 12));
            t.setGravity(Gravity.CENTER);
            t.setPadding(skin.dp(wide ? 13 : 6), 0, skin.dp(wide ? 16 : 9), skin.dp(3));
            t.setOnClickListener(v -> select(index));
            t.setMinHeight(skin.dp(42));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(wide ? WRAP : 0, skin.dp(42), wide ? 0 : 1);
            p.leftMargin = skin.dp(6);
            tabRow.addView(t, p);
            tabs[i] = t;
        }
        View r1 = cap("R1");
        ((LinearLayout.LayoutParams) r1.getLayoutParams()).leftMargin = skin.dp(6);
        tabRow.addView(r1);
        if (wide) {
            LinearLayout header = row();
            header.addView(plate());
            header.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
            header.addView(tabRow);
            root.addView(header);
        } else {
            root.addView(plate());
            root.addView(tabRow, below(8));
        }

        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(true);
        page = column();
        scroll.addView(page);
        LinearLayout.LayoutParams fill = new LinearLayout.LayoutParams(MATCH, 0, 1);
        fill.topMargin = skin.dp(10);
        root.addView(scroll, fill);

        LinearLayout keys = row();
        hint(keys, "A", "SELECT");
        hint(keys, "B", "BACK");
        keys.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        status = skin.text("", skin.regular, 13, skin.muted);
        keys.addView(status);
        root.addView(keys, below(6));

        Window w = getWindow();
        w.setStatusBarColor(skin.frame);
        w.setNavigationBarColor(skin.frame);
        w.getDecorView().setSystemUiVisibility(skin.dark ? 0
            : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(root);
        show();
    }

    private boolean wide() {
        return getResources().getConfiguration().screenWidthDp >= 600;
    }

    private Drawable wallpaper() {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        BitmapDrawable dots = new BitmapDrawable(getResources(),
            BitmapFactory.decodeResource(getResources(), skin.dark ? R.drawable.dither_dark : R.drawable.dither_light, o));
        dots.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        LayerDrawable l = new LayerDrawable(new Drawable[] {new ColorDrawable(skin.screen), dots, new ColorDrawable(skin.band)});
        l.setLayerHeight(2, skin.dp(6));
        l.setLayerGravity(2, Gravity.TOP);
        return l;
    }

    private View plate() {
        LinearLayout p = row();
        p.setBackground(new Box(skin, Skin.BRAND, Skin.BRAND, 7, true));
        p.setPadding(skin.dp(8), skin.dp(5), skin.dp(12), skin.dp(5));
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.mark);
        p.addView(mark, new LinearLayout.LayoutParams(skin.dp(32), skin.dp(32)));
        TextView name = skin.text("BANANAHEALTH", skin.medium, 16, 0xfffff6dc);
        name.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
        lp.leftMargin = skin.dp(8);
        p.addView(name, lp);
        p.setLayoutParams(new LinearLayout.LayoutParams(WRAP, WRAP));
        return p;
    }

    private TextView cap(String key) {
        TextView t = skin.text(key, skin.medium, 13, skin.keyInk);
        t.setDuplicateParentStateEnabled(false);
        t.setGravity(Gravity.CENTER);
        t.setBackground(new Box(skin, skin.key, skin.key, 6, true));
        t.setMinWidth(skin.dp(24));
        t.setPadding(skin.dp(5), 0, skin.dp(5), 0);
        t.setLayoutParams(new LinearLayout.LayoutParams(WRAP, skin.dp(24)));
        return t;
    }

    private void hint(LinearLayout to, String key, String label) {
        to.addView(cap(key));
        TextView t = skin.text(label, skin.regular, 13, skin.muted);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(WRAP, WRAP);
        p.setMargins(skin.dp(6), 0, skin.dp(16), 0);
        to.addView(t, p);
    }

    // ---- pages

    private void select(int index) {
        tab = index;
        show();
        scroll.scrollTo(0, 0);
    }

    private void show() {
        for (int i = 0; i < tabs.length; i++) tabs[i].setSelected(i == tab);
        page.removeAllViews();
        status.setText(busy ? "READING" : diagnosis == null ? "" : diagnosis.root ? "READ WITH ROOT" : "READ WITHOUT ROOT");
        if (tab == 2) guide();
        else if (diagnosis == null) page.addView(note(notice));
        else if (tab == 0) health();
        else if (tab == 1) details();
        else report();
        if (diagnosis == null && tab != 2 && !busy) page.addView(button("Read again", v -> read(false)), below(8));
        focusFirst();
    }

    private void focusFirst() {
        if (page.isInTouchMode()) return;
        View gauge = tab == 0 ? page.findViewWithTag("gauge") : null;
        (gauge != null ? gauge : page).requestFocus(View.FOCUS_DOWN);
    }

    private void health() {
        Diagnosis d = diagnosis;
        LinearLayout left = column(), right = column();
        if (!d.items.isEmpty()) left.addView(chip(d));
        if (!notice.isEmpty()) left.addView(note(notice), below(left.getChildCount() == 0 ? 0 : 8));
        TextView summary = skin.body(d.summary());
        summary.setPadding(skin.dp(4), skin.dp(10), skin.dp(4), skin.dp(6));
        left.addView(summary);
        if (!busy) {
            if (d.rootCouldHelp()) left.addView(button("Read with root", v -> askRoot()), below(4));
            else left.addView(button("Read again", v -> read(d.root)), below(4));
        }
        for (Item i : d.items)
            if (i.gauge != Item.Gauge.NONE || i.id.equals("life_wb") && i.status != Status.UNSUPPORTED)
                right.addView(gauge(i), below(right.getChildCount() == 0 ? 0 : 7));
        if (right.getChildCount() == 0) {
            page.addView(left);
        } else if (wide()) {
            LinearLayout both = row();
            both.setGravity(Gravity.TOP);
            both.addView(left, new LinearLayout.LayoutParams(0, WRAP, 9));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 11);
            p.leftMargin = skin.dp(14);
            both.addView(right, p);
            page.addView(both);
        } else {
            page.addView(left);
            page.addView(right, below(12));
        }
    }

    private View chip(Diagnosis d) {
        LinearLayout b = column();
        b.setBackground(new Box(skin, skin.edge, 14));
        b.setPadding(skin.dp(14), skin.dp(10), skin.dp(14), skin.dp(12));
        Item model = d.item("model"), maker = d.item("maker");
        String name = maker.status == Status.REPORTED ? maker.value + " " + d.kind : d.kind + " storage";
        b.addView(skin.text(name, skin.medium, 25, skin.title));
        if (model.status == Status.REPORTED) b.addView(skin.text(model.value, skin.regular, 16, skin.muted), below(4));
        String[] ids = {"capacity", "spec", "date", "firmware"};
        for (int i = 0; i < ids.length; i++) {
            Item it = d.item(ids[i]);
            LinearLayout r = row();
            r.addView(skin.text(it.label, skin.regular, 14, skin.muted), new LinearLayout.LayoutParams(0, WRAP, 1));
            r.addView(skin.text(it.value, skin.medium, 16, it.status == Status.REPORTED ? skin.ink : skin.muted));
            b.addView(r, below(i == 0 ? 10 : 5));
        }
        return b;
    }

    private View gauge(Item i) {
        LinearLayout b = plateRow(i);
        b.setTag("gauge");
        LinearLayout top = row();
        top.addView(skin.text(i.label, skin.regular, 15, skin.ink), new LinearLayout.LayoutParams(0, WRAP, 1));
        top.addView(skin.text(i.value, skin.medium, 20, i.level >= (i.gauge == Item.Gauge.SPARE ? 2 : 10) ? skin.warn : skin.title));
        b.addView(top);
        b.addView(new GaugeView(this, skin, i), below(5));
        b.addView(skin.text(i.raw.isEmpty() ? i.status.text : "Raw " + i.raw, skin.regular, 12, skin.muted), below(5));
        return b;
    }

    private void details() {
        if (diagnosis.items.isEmpty()) page.addView(note(diagnosis.summary()));
        String section = "";
        for (Item i : diagnosis.items) {
            if (!i.section.equals(section)) page.addView(heading(section = i.section), below(page.getChildCount() == 0 ? 0 : 12));
            LinearLayout b = plateRow(i);
            LinearLayout r = row();
            r.addView(skin.text(i.label, skin.regular, 15, skin.ink), new LinearLayout.LayoutParams(0, WRAP, 5));
            r.addView(skin.text(i.value, skin.medium, 16, i.status == Status.REPORTED ? skin.title : skin.muted),
                new LinearLayout.LayoutParams(0, WRAP, 5));
            TextView raw = skin.text(i.raw.length() > 24 ? i.raw.substring(0, 23) + "\u2026" : i.raw, skin.regular, 13, skin.muted);
            raw.setGravity(Gravity.END);
            r.addView(raw, new LinearLayout.LayoutParams(0, WRAP, 4));
            b.addView(r);
            page.addView(b, below(5));
        }
    }

    private void guide() {
        section("What the bananas mean", "Each banana is a 10% band of the wear the maker planned for. The chip reports only "
            + "the band, so BananaHealth never shows an exact percentage. Bands from different makers are not directly comparable.");
        section("When a value is missing", "Zero: the chip counted, and the answer is none.\n"
            + "Undefined: the chip answered, but gives no information.\n"
            + "Unsupported: this chip or kernel does not have the field.\n"
            + "Needs root: Android blocks the field for normal apps.\n"
            + "Unavailable: no standard field carries this fact.\n"
            + "Reserved code: the chip answered with a code the standard does not define.\n"
            + "Only the first of these means zero.");
        section("What this cannot tell you", "It cannot tell you whether storage is new, used or recycled. Chips are often made "
            + "months or years before the device. Factory testing and setup also write data. A chip reports its own health, and "
            + "no app can verify that independently. Total writes and hours in use are not in the standard health data.");
        section("What root is used for", "Only for reading. BananaHealth asks when you choose Read with root, runs one fixed "
            + "read-only script, and stops. It does not write to storage, change firmware or change SELinux. It never reads the "
            + "chip's serial number.");
        if (rgDds()) {
            section("Root on the RG DDS", "Rooting is optional, and it carries risk. Taproot is a separate open-source project "
                + "for this device. BananaHealth works without root, but Android then hides the health values.");
            page.addView(button("Open the Taproot page", v -> open(TAPROOT)), below(6));
        }
        section("Privacy", "BananaHealth has no internet permission, accounts, ads or tracking. Reports leave out serial numbers, "
            + "device identifiers, app names and personal data.");
        section("About BananaHealth " + BuildConfig.VERSION_NAME, "Unofficial. Not affiliated with BananaOS, and not made, endorsed "
            + "or supported by its developers. Not affiliated with Anbernic or any storage maker.\n\nMIT licence. The look follows "
            + "the BananaOS graphical profile (MIT). Pixelify Sans and Inter use the SIL Open Font License 1.1.");
    }

    private void report() {
        Diagnosis d = diagnosis;
        LinearLayout r = wide() ? row() : column();
        View[] buttons = {
            button("Copy for Discord", v -> copy(ReportText.discord(d, BuildConfig.VERSION_NAME, device(), Build.VERSION.RELEASE), "Copied for Discord")),
            button("Copy full report", v -> copy(full(), "Full report copied")),
            button("Save as a file", v -> save())};
        for (int i = 0; i < buttons.length; i++) {
            LinearLayout.LayoutParams p = wide() ? new LinearLayout.LayoutParams(0, WRAP, 1) : below(i == 0 ? 0 : 6);
            if (wide() && i > 0) p.leftMargin = skin.dp(8);
            r.addView(buttons[i], p);
        }
        page.addView(r);
        page.addView(skin.text("No serial numbers, app names or personal data. This is the whole report:", skin.regular, 14, skin.muted), below(10));
        LinearLayout b = column();
        b.setBackground(new Box(skin, skin.line, 12));
        b.setPadding(skin.dp(14), skin.dp(12), skin.dp(14), skin.dp(16));
        TextView t = skin.body(full());
        t.setTextSize(13);
        b.addView(t);
        page.addView(b, below(6));
    }

    // ---- report actions

    /** Model only: Build.MANUFACTURER is often the processor maker, as on the RG DDS. */
    private static String device() {
        return Build.MODEL;
    }

    private static boolean rgDds() {
        return Build.MODEL.equalsIgnoreCase("RG DDS");
    }

    private String full() {
        return ReportText.full(diagnosis, BuildConfig.VERSION_NAME, device(), Build.VERSION.RELEASE,
            new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()));
    }

    private void copy(String text, String done) {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("BananaHealth report", text));
        status.setText(done.toUpperCase(Locale.ROOT));
    }

    private void save() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
            .putExtra(Intent.EXTRA_TITLE, "bananahealth-report.txt");
        try {
            startActivityForResult(i, SAVE);
        } catch (ActivityNotFoundException e) {
            status.setText("NO FILE PICKER. COPY THE REPORT INSTEAD");
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request != SAVE || result != RESULT_OK || data == null || data.getData() == null || diagnosis == null) return;
        try (OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
            if (out == null) throw new IOException("no stream");
            out.write(full().getBytes(StandardCharsets.UTF_8));
            status.setText("REPORT SAVED");
        } catch (IOException | SecurityException e) {
            status.setText("COULD NOT SAVE. TRY ANOTHER FOLDER");
        }
    }

    private void open(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            status.setText("NO BROWSER FOUND");
        }
    }

    // ---- popups

    private void explain(Item i) {
        LinearLayout b = column();
        b.addView(skin.text(i.value, skin.medium, 25, skin.title));
        fact(b, "Raw value", i.raw.isEmpty() ? "None returned" : i.raw);
        fact(b, "Status", i.status.text);
        if (!i.source.isEmpty()) fact(b, "Read from", i.source);
        if (!i.explain.isEmpty()) b.addView(skin.body(i.explain), below(12));
        popup(i.label, b, null, null);
    }

    private void askRoot() {
        LinearLayout b = column();
        b.addView(skin.body("Android hides the storage health values from normal apps. With root, BananaHealth can read them.\n\n"
            + "Your root manager will ask you first. If you allow it, one fixed script reads the chip's health data and Android's "
            + "recent write total, and then stops. It writes nothing to storage and changes no settings."));
        if (rgDds()) b.addView(skin.body("No root on this RG DDS? The Guide page links to Taproot, a separate project. Rooting is optional."), below(10));
        popup("Read with root?", b, "Continue", () -> read(true));
    }

    private void popup(String title, View content, String action, Runnable run) {
        Dialog d = new Dialog(this, R.style.Popup);
        LinearLayout b = column();
        b.setBackground(new Box(skin, skin.edge, 16));
        b.setPadding(skin.dp(18), skin.dp(16), skin.dp(18), skin.dp(18));
        b.addView(skin.text(title, skin.regular, 16, skin.muted));
        ScrollView s = new ScrollView(this);
        s.setFocusable(false);
        s.addView(content);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP, 1);
        p.topMargin = skin.dp(8);
        b.addView(s, p);
        LinearLayout r = row();
        View close = button(action == null ? "Close" : "Not now", v -> d.dismiss());
        r.addView(close, new LinearLayout.LayoutParams(0, WRAP, 1));
        View first = close;
        if (action != null) {
            View go = button(action, v -> {
                d.dismiss();
                run.run();
            });
            LinearLayout.LayoutParams g = new LinearLayout.LayoutParams(0, WRAP, 1);
            g.leftMargin = skin.dp(8);
            r.addView(go, g);
            first = go;
        }
        b.addView(r, below(12));
        first.setFocusedByDefault(true);
        d.setContentView(b);
        d.setOnKeyListener((x, code, e) -> key(e, d.getCurrentFocus(), s, d::dismiss));
        Window w = d.getWindow();
        w.setLayout(Math.min(skin.dp(600), getResources().getDisplayMetrics().widthPixels - skin.dp(32)), WRAP);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        d.show();
        first.requestFocus();
    }

    // ---- controller

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0;
        if (e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_L1 || e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_R1) {
            if (down) select((tab + (e.getKeyCode() == KeyEvent.KEYCODE_BUTTON_L1 ? TABS.length - 1 : 1)) % TABS.length);
            return true;
        }
        return key(e, getCurrentFocus(), null, () -> {
            if (tab == 0) finish();
            else select(0);
        }) || super.dispatchKeyEvent(e);
    }

    /** A presses the focused control and B goes back, on release. Up and down scroll long popups. */
    private static boolean key(KeyEvent e, View focus, ScrollView text, Runnable back) {
        int code = e.getKeyCode();
        boolean up = e.getAction() == KeyEvent.ACTION_UP;
        if (code == KeyEvent.KEYCODE_BUTTON_A) {
            if (up && focus != null) focus.performClick();
            return true;
        }
        if (code == KeyEvent.KEYCODE_BUTTON_B) {
            if (up) back.run();
            return true;
        }
        if (text != null && (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN)) {
            if (!up) text.smoothScrollBy(0, (code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1) * text.getHeight() / 2);
            return true;
        }
        return false;
    }

    // ---- small parts

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setDuplicateParentStateEnabled(true);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams below(float gap) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = skin.dp(gap);
        return p;
    }

    private LinearLayout plateRow(Item i) {
        LinearLayout b = column();
        b.setBackground(new Box(skin, skin.line, 14));
        b.setPadding(skin.dp(14), skin.dp(11), skin.dp(17), skin.dp(13));
        b.setFocusable(true);
        b.setContentDescription(i.label + ", " + i.value);
        b.setOnClickListener(v -> explain(i));
        return b;
    }

    private View button(String label, View.OnClickListener action) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(new Box(skin, skin.edge, 12));
        f.setFocusable(true);
        f.setPadding(skin.dp(12), skin.dp(12), skin.dp(15), skin.dp(15));
        f.setOnClickListener(action);
        TextView t = skin.text(label, skin.medium, 17, skin.ink);
        t.setGravity(Gravity.CENTER);
        f.addView(t);
        return f;
    }

    private TextView heading(String s) {
        TextView t = skin.text(s, skin.medium, 20, skin.title);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        return t;
    }

    private TextView note(String s) {
        TextView t = skin.body(s);
        t.setDuplicateParentStateEnabled(false);
        t.setBackground(new Box(skin, skin.line, 12));
        t.setPadding(skin.dp(14), skin.dp(11), skin.dp(16), skin.dp(14));
        return t;
    }

    private void section(String title, String text) {
        LinearLayout b = column();
        b.setFocusable(true);
        b.setPadding(skin.dp(10), skin.dp(8), skin.dp(10), skin.dp(8));
        b.setBackground(new Box(skin, 0, 0, 10, true));
        b.addView(heading(title));
        b.addView(skin.body(text), below(5));
        page.addView(b, below(page.getChildCount() == 0 ? 0 : 4));
    }

    private void fact(LinearLayout to, String label, String value) {
        LinearLayout r = row();
        r.setGravity(Gravity.TOP);
        r.addView(skin.text(label, skin.regular, 14, skin.muted), new LinearLayout.LayoutParams(skin.dp(90), WRAP));
        r.addView(skin.text(value, skin.regular, 14, skin.ink), new LinearLayout.LayoutParams(0, WRAP, 1));
        to.addView(r, below(7));
    }
}
