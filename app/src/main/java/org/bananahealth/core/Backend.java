package org.bananahealth.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Shared item building for one kind of storage. Backends own every key and rule of their standard. */
abstract class Backend {
    static final String CHIP = "Chip", HEALTH = "Health", HISTORY = "History", RAW = "Raw evidence";

    final Snapshot in;
    final List<Item> items = new ArrayList<>();

    Backend(Snapshot in) {
        this.in = in;
    }

    abstract String kind();

    /** The standard's own name for pre-EOL code 3. */
    abstract String thirdSpare();

    abstract void collect();

    static Status why(Reading r) {
        switch (r.state) {
            case DENIED: return Status.NO_ACCESS;
            case REJECTED: return Status.UNSUPPORTED;
            case ABSENT: return Status.UNSUPPORTED;
            default: return Status.FAILED;
        }
    }

    static String shortText(Status s) {
        switch (s) {
            case UNDEFINED: return "Undefined";
            case RESERVED: return "Reserved code";
            case UNSUPPORTED: return "Unsupported";
            case NO_ACCESS: return "Needs root";
            case FAILED: return "Read failed";
            default: return "Unavailable";
        }
    }

    /** decoded == null means the raw value arrived but does not fit its format. */
    void add(String id, String section, String label, Reading r, String decoded, String source, String explain) {
        if (!r.ok()) add(id, section, label, why(r), shortText(why(r)), "", source, explain);
        else if (decoded == null) add(id, section, label, Status.FAILED, "Malformed answer", r.text, source, explain);
        else add(id, section, label, Status.REPORTED, decoded, r.text, source, explain);
    }

    void add(String id, String section, String label, Status s, String value, String raw, String source, String explain) {
        items.add(new Item(id, section, label, s, value, raw, source, explain, Item.Gauge.NONE, 0, ""));
    }

    void code(String id, String label, Item.Gauge gauge, Reading r, boolean supported, String source, String explain) {
        long n = r.number();
        String decoded = gauge == Item.Gauge.WEAR ? Decode.lifeBand(n) : Decode.preEol(n, thirdSpare());
        Status s = !supported ? Status.UNSUPPORTED : !r.ok() ? why(r) : n < 0 || n > 255 ? Status.FAILED
            : n == 0 ? Status.UNDEFINED : decoded == null ? Status.RESERVED : Status.REPORTED;
        items.add(new Item(id, HEALTH, label, s, s == Status.REPORTED ? decoded : shortText(s), r.ok() ? r.text : "",
            source, explain, gauge, s == Status.REPORTED ? (int) n : 0, thirdSpare()));
    }

    /** Facts no standard UFS or eMMC field carries. Listed so that their absence is explicit. */
    void notExposed() {
        String why = "The standard health data has no such field. Some makers can read it with private commands. "
            + "BananaHealth does not send undocumented commands, so this stays unavailable. It does not mean zero.";
        add("writes_total", HISTORY, "Total data written", Status.NOT_EXPOSED, "Unavailable", "", "", why);
        add("erase_cycles", HISTORY, "Erase cycles", Status.NOT_EXPOSED, "Unavailable", "", "", why);
        add("power_on_hours", HISTORY, "Power-on hours", Status.NOT_EXPOSED, "Unavailable", "", "", why);
        add("bad_blocks", HISTORY, "Bad block count", Status.NOT_EXPOSED, "Unavailable", "", "",
            why + " The spare block status is the closest standard indicator.");
    }

    void androidHistory(Reading sectorsSinceBoot) {
        long s = sectorsSinceBoot.number();
        add("writes_boot", HISTORY, "Written since last boot", sectorsSinceBoot,
            s < 0 ? null : Decode.bytes(s * 512), "Linux block statistics, 512-byte sectors",
            "Counted by Linux and reset at every restart. It says nothing about earlier use.");
        Reading w = in.get("android.bytes_written"), t = in.get("android.window_seconds");
        String label = "Recent writes seen by Android", src = "Android storaged, sum of all apps",
            note = "Android keeps a record of only the last few days, and a reset clears it. It covers this device, "
                + "not the chip's whole life. Only the sum is read; app names are discarded.";
        if (w.number() >= 0 && t.number() > 0)
            add("writes_android", HISTORY, label, Status.REPORTED, Decode.bytes(w.number()) + " in "
                + String.format(Locale.ROOT, "%.1f", t.number() / 86400.0) + " days", w.text, src, note);
        else
            add("writes_android", HISTORY, label, in.root() ? Status.UNSUPPORTED : Status.NO_ACCESS,
                in.root() ? "Unsupported" : "Needs root", "", src, note);
    }

    static final String LIFE = "The chip reports a 10% wide band, not an exact percentage. The band rests on "
        + "program/erase cycles, but each maker chooses its own formula and rated limit. The lowest band can still "
        + "cover a lot of ordinary use, so it does not prove that the storage is new.";
    static final String SPARE = "Flash keeps reserved blocks to replace worn ones. Normal: less than 80% of the reserve "
        + "is used. Warning: 80% is used. ";
    static final String BACK_UP = " Back up your data if this is not Normal.";
    static final String DATE = "When the memory chip was made, not when the device was built. An old date fits unused "
        + "stock and used parts equally well. It shows age, not use.";
    static final String VENDOR = "The standard reserves these 32 bytes for the maker, and no public meaning was found. "
        + "They are shown as evidence only. All zeros may mean the maker left them empty, not that wear is zero.";
}
