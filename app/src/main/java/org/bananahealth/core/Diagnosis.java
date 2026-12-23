package org.bananahealth.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The full result shown on screen and exported. */
public final class Diagnosis {
    /** "UFS", "eMMC", or empty when no supported storage was readable. */
    public final String kind;
    public final boolean root;
    public final boolean complete;
    public final List<Item> items;
    /** What Android's boot settings suggest when the chip itself is hidden. */
    public final String hint;

    private Diagnosis(String kind, boolean root, boolean complete, List<Item> items, String hint) {
        this.kind = kind;
        this.root = root;
        this.complete = complete;
        this.items = items;
        this.hint = hint;
    }

    public static Diagnosis of(Snapshot in) {
        Backend b = UfsBackend.present(in) ? new UfsBackend(in) : EmmcBackend.present(in) ? new EmmcBackend(in) : null;
        if (b != null) b.collect();
        String boot = in.get("bootdevice").text;
        String hint = boot.contains("ufs") ? "UFS" : boot.contains("sdhci") || boot.contains("mmc") ? "eMMC" : "";
        return new Diagnosis(b == null ? "" : b.kind(), in.root(), in.complete(),
            b == null ? Collections.<Item>emptyList() : b.items, hint);
    }

    public Item item(String id) {
        for (Item i : items) if (i.id.equals(id)) return i;
        return null;
    }

    private int level(String id) {
        Item i = item(id);
        return i == null ? 0 : i.level;
    }

    /** True when some standard health value could be read. */
    public boolean hasHealth() {
        return level("life_a") + level("life_b") + level("life_wb") + level("pre_eol") > 0;
    }

    /** Root can only help where Android refused access, or where no chip was visible at all. */
    public boolean rootCouldHelp() {
        if (root) return false;
        if (items.isEmpty()) return true;
        for (Item i : items) if (i.status == Status.NO_ACCESS) return true;
        return false;
    }

    /** Plain reading of the health values. Never states where a chip came from. */
    public String summary() {
        if (!complete) return "The reading stopped early. Missing values prove nothing. Read again.";
        if (items.isEmpty())
            return root ? "No supported storage was found. BananaHealth reads UFS and eMMC through standard Linux "
                    + "interfaces, and this device offers neither."
                : "Android hides the storage chip from normal apps on this device"
                    + (hint.isEmpty() ? "." : ". Its boot settings suggest " + hint + " storage.")
                    + " Reading its health needs root.";
        if (!hasHealth())
            return rootCouldHelp() ? "The chip was found, but Android hides its health values from normal apps."
                : "The chip was found, but it gives no usable health values.";
        int main = Math.max(level("life_a"), level("life_b")), wb = level("life_wb"), spare = level("pre_eol");
        StringBuilder s = new StringBuilder();
        if (spare >= 2 || main >= 10 || wb >= 10) s.append("Back up your data: the chip reports advanced wear. ");
        else if (main == 1) s.append("The main flash is in the lowest wear band. ");
        else if (main > 1) s.append("The main flash reports ").append(Decode.lifeBand(main)).append(". ");
        if (spare == 1) s.append("Spare blocks are normal. ");
        if (wb > main && main > 0)
            s.append("The write cache is in a higher band. That has several possible causes and is not proof of earlier use. ");
        List<String> gaps = new ArrayList<>();
        if (level("life_a") == 0) gaps.add("estimate A");
        if (level("life_b") == 0) gaps.add("estimate B");
        if (spare == 0) gaps.add("spare blocks");
        if (!gaps.isEmpty())
            s.append("This picture is incomplete. No usable value for: ").append(String.join(", ", gaps)).append(". ");
        return s.append("These values cannot show whether storage is new or where it came from.").toString();
    }
}
