package org.bananahealth.core;

import java.util.Locale;

/** eMMC: kernel mmc sysfs first, the 512-byte EXT_CSD register as fallback and cross-check. */
final class EmmcBackend extends Backend {
    private static final int REV = 192, PRE_EOL = 267, LIFE_A = 268, LIFE_B = 269, VENDOR_FROM = 270, VENDOR_TO = 302;
    /** Health fields arrived with eMMC 5.0. Older kernels print 0 for older chips. */
    private static final int REV_5_0 = 7;

    private final byte[] ext;

    EmmcBackend(Snapshot in) {
        super(in);
        byte[] b = Decode.hex(in.get("mmc.ext_csd").text);
        ext = b != null && b.length == 512 ? b : null;
    }

    static boolean present(Snapshot in) {
        return in.get("mmc.type").text.equals("MMC");
    }

    @Override String thirdSpare() {
        return "Urgent";
    }

    @Override String kind() {
        return "eMMC";
    }

    private Reading orExt(Reading r, int offset) {
        long v = Decode.be(ext, offset, 1);
        return r.ok() || v < 0 ? r : new Reading(Reading.State.VALUE, String.format(Locale.ROOT, "0x%02x", v));
    }

    @Override void collect() {
        Reading maker = in.get("mmc.manfid");
        String known = Decode.mmcMaker(maker.number());
        add("maker", CHIP, "Manufacturer", maker, maker.number() < 0 ? null : known != null ? known : "Unknown maker",
            "Card identification, manufacturer ID", "The maker code stored in the chip.");
        Reading model = in.get("mmc.name");
        add("model", CHIP, "Model", model, model.text, "Card identification, product name", "The maker's short part name.");
        Reading cap = in.get("mmc.sectors");
        long n = cap.number();
        add("capacity", CHIP, "Capacity", cap, n > 0 && n < 1L << 40 ? Decode.bytes(n * 512) : null,
            "Linux block size, 512-byte sectors", "The main user area. Boot areas are not included.");
        Reading rev = orExt(in.get("mmc.rev"), REV);
        add("spec", CHIP, "Specification", rev, Decode.mmcVersion(rev.number()), "EXT_CSD byte 192, EXT_CSD_REV",
            "The eMMC version the chip says it follows.");
        Reading date = in.get("mmc.date");
        add("date", CHIP, "Chip made", date, Decode.mmcDate(date.text), "Card identification, manufacturing date",
            DATE + " eMMC stores the year in 4 bits, so the kernel has to infer the decade.");
        Reading fw = in.get("mmc.fwrev");
        add("firmware", CHIP, "Chip firmware", fw, fw.text, "EXT_CSD firmware version", "The maker's firmware revision.");

        boolean supported = rev.number() < 0 || rev.number() >= REV_5_0;
        Reading life = in.get("mmc.life_time");
        String[] ab = life.text.split(" +");
        boolean pair = life.ok() && ab.length == 2;
        // Anything but a pair is malformed: one number cannot say which estimate it is, and is not replaced silently.
        Reading bad = new Reading(life.state, "malformed: " + life.text);
        Reading a = pair ? new Reading(life.state, ab[0]) : life.ok() ? bad : orExt(life, LIFE_A);
        Reading b = pair ? new Reading(life.state, ab[1]) : life.ok() ? bad : orExt(life, LIFE_B);
        code("life_a", "Flash, estimate A", Item.Gauge.WEAR, a, supported, "EXT_CSD byte 268, life time estimation A",
            "Often used for the SLC part of the flash, but each maker decides. " + LIFE);
        code("life_b", "Flash, estimate B", Item.Gauge.WEAR, b, supported, "EXT_CSD byte 269, life time estimation B",
            "Often used for the MLC or TLC part of the flash, but each maker decides. " + LIFE);
        add("life_wb", HEALTH, "WriteBooster cache", Status.UNSUPPORTED, "Unsupported", "", "",
            "WriteBooster is a UFS feature. eMMC has no such field.");
        code("pre_eol", "Spare blocks", Item.Gauge.SPARE, orExt(in.get("mmc.pre_eol_info"), PRE_EOL), supported,
            "EXT_CSD byte 267, PRE_EOL_INFO", SPARE + "Urgent: the last stage. The standard gives no percentage for it." + BACK_UP);

        androidHistory(in.get("mmc.boot.sectors_written"));
        notExposed();
        rawEvidence(supported);
    }

    private void rawEvidence(boolean supported) {
        Reading r = in.get("mmc.ext_csd");
        String src = "Linux debugfs ext_csd";
        if (ext == null) {
            if (r.ok()) add("raw_health", RAW, "Health bytes", Status.FAILED, "Malformed answer", "", src, "");
            else add("raw_health", RAW, "Health bytes", in.root() ? why(r) : Status.NO_ACCESS,
                shortText(in.root() ? why(r) : Status.NO_ACCESS), "", src,
                "Many Android builds leave debugfs off. BananaHealth does not turn it on.");
            return;
        }
        add("raw_health", RAW, "Health bytes", Status.REPORTED, "Bytes 267 to 269",
            Decode.spaced(ext, PRE_EOL, VENDOR_FROM), src, "The three standard health bytes, before decoding.");
        if (supported)
            add("vendor", RAW, "Maker's private bytes", Status.UNDEFINED, "Present, meaning unknown",
                Decode.spaced(ext, VENDOR_FROM, VENDOR_TO), "EXT_CSD bytes 270 to 301", VENDOR);
    }
}
