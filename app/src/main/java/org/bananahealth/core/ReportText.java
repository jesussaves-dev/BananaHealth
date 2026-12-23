package org.bananahealth.core;

import java.util.Locale;

/** Text exports. Built only from decoded items and the device facts passed in, never from raw script output. */
public final class ReportText {
    public static final int DISCORD_LIMIT = 2000;
    private static final String[] DISCORD_ITEMS =
        {"capacity", "spec", "date", "firmware", "life_a", "life_b", "life_wb", "pre_eol", "writes_android"};

    private ReportText() {}

    public static String full(Diagnosis d, String version, String device, String android, String date) {
        StringBuilder s = new StringBuilder("BananaHealth ").append(version).append(" storage report\n");
        s.append("Device: ").append(clean(device)).append("\nAndroid: ").append(clean(android));
        s.append("\nDate: ").append(date).append("\nAccess: ").append(d.root ? "root, read-only" : "normal app");
        s.append("\nStorage type: ").append(d.kind.isEmpty() ? "not readable" : d.kind);
        s.append("\nReading complete: ").append(d.complete ? "yes" : "NO").append("\n\nSUMMARY\n").append(d.summary()).append('\n');
        String section = "";
        for (Item i : d.items) {
            if (!i.section.equals(section)) s.append('\n').append((section = i.section).toUpperCase(Locale.ROOT)).append('\n');
            s.append(i.label).append(": ").append(i.value).append('\n');
            if (!i.raw.isEmpty()) s.append("  raw: ").append(raw(i)).append('\n');
            if (i.status != Status.REPORTED) s.append("  status: ").append(i.status.text).append('\n');
            if (!i.source.isEmpty()) s.append("  source: ").append(i.source).append('\n');
        }
        return s.append("\nLIMITS\n").append(LIMITS).append('\n').toString();
    }

    public static String discord(Diagnosis d, String version, String device, String android) {
        StringBuilder s = new StringBuilder("**BananaHealth ").append(version).append("** | ")
            .append(clean(device)).append(", Android ").append(clean(android)).append(d.root ? ", root" : ", no root").append("\n```\n");
        Item maker = d.item("maker"), model = d.item("model");
        if (maker == null || model == null) s.append("Storage chip not readable\n");
        else s.append(clean(maker.value)).append(' ').append(clean(model.value)).append('\n');
        for (String id : DISCORD_ITEMS) {
            Item i = d.item(id);
            if (i == null) continue;
            s.append(String.format(Locale.ROOT, "%-30s %s", i.label, clean(i.value)));
            // Capacity and byte counts are already exact enough; codes need their raw value.
            if (!i.raw.isEmpty() && i.raw.startsWith("0x") && !id.equals("capacity")) s.append(" [").append(clean(i.raw)).append(']');
            s.append('\n');
        }
        s.append("```\n").append("Reported by the chip in 10% bands. This cannot show whether storage is new or where it came from.");
        return s.toString();
    }

    /** Undocumented maker bytes could hold something unique to one chip, so only all-zero ones are exported. */
    private static String raw(Item i) {
        String note = " (non-zero maker bytes withheld: they could identify this chip)";
        if (i.id.equals("vendor") && !i.raw.matches("[0 ]*")) return note.trim();
        // The first five UFS bytes are standard: length, type and the three health codes.
        if (i.id.equals("raw_health") && i.raw.length() > 10 && !i.raw.substring(10).matches("0*"))
            return i.raw.substring(0, 10) + note;
        return i.raw.length() > 128 ? i.raw.substring(0, 128) + "\u2026" : i.raw;
    }

    /** Chip text is untrusted: keep it short and unable to break out of a code block or ping anyone. */
    private static String clean(String v) {
        String c = v.replaceAll("[`@*<>\\r\\n]", "").trim();
        return c.length() > 48 ? c.substring(0, 48) : c;
    }

    public static final String LIMITS =
        "All health values come from the chip's own firmware. Another app cannot verify them independently.\n"
        + "Makers use their own formulas and rated limits, so bands from different chips are not directly comparable.\n"
        + "Unavailable, unsupported and undefined do not mean zero.\n"
        + "Neither chip age nor a wear band shows whether storage is new, used or recycled. Prior use is unknown.\n"
        + "This report leaves out serial numbers, device identifiers, app names and personal data.";
}
