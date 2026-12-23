package org.bananahealth.core;

import java.util.Locale;

/** UFS: kernel sysfs first, raw descriptors as fallback and cross-check. */
final class UfsBackend extends Backend {
    private static final int EXT_WRITE_BOOSTER = 1 << 8;

    private final byte[] device, geometry, health;
    private int compared, differed;

    UfsBackend(Snapshot in) {
        super(in);
        device = descriptor("desc.device", 0x00);
        geometry = descriptor("desc.geometry", 0x07);
        health = descriptor("desc.health", 0x09);
    }

    static boolean present(Snapshot in) {
        return in.get("ufs.present").ok() || in.get("desc.device").ok();
    }

    @Override String thirdSpare() {
        return "Critical";
    }

    @Override String kind() {
        return "UFS";
    }

    /** Accept a descriptor only if its own length and type bytes agree with what arrived. */
    private byte[] descriptor(String key, int type) {
        byte[] b = Decode.hex(in.get(key).text);
        return b != null && b.length >= 2 && (b[0] & 0xff) == b.length && b[1] == type ? b : null;
    }

    /** Sysfs value; the raw field fills in if sysfs has none. Both present: compare them. */
    private Reading field(String key, byte[] desc, int offset, int size) {
        Reading r = in.get(key);
        long raw = Decode.be(desc, offset, size);
        if (raw < 0) return r;
        if (!r.ok()) return new Reading(Reading.State.VALUE, String.format(Locale.ROOT, "0x%0" + 2 * size + "x", raw));
        compared++;
        if (r.number() != raw) differed++;
        return r;
    }

    @Override void collect() {
        Reading maker = field("ufs.device.manufacturer_id", device, 0x18, 2);
        Reading name = in.get("ufs.string.manufacturer_name");
        String known = Decode.ufsMaker(maker.number());
        String text = known != null ? known : maker.number() >= 0 ? (name.ok() ? name.text : "Unknown maker") : null;
        add("maker", CHIP, "Manufacturer", maker, text, "Device descriptor, wManufacturerID",
            "The JEDEC maker code stored in the chip" + (name.ok() ? ". The chip's own text is \"" + name.text + "\"." : "."));
        Reading model = in.get("ufs.string.product_name");
        add("model", CHIP, "Model", model, model.text, "Product name string", "The maker's part number.");
        Reading cap = field("ufs.geometry.raw_device_capacity", geometry, 0x04, 8);
        long sectors = cap.number();
        add("capacity", CHIP, "Capacity", cap, sectors > 0 && sectors < 1L << 40
            ? Decode.bytes(sectors * 512) : null, "Geometry descriptor, qTotalRawDeviceCapacity, 512-byte units",
            "The space the chip offers. Android shows less because the system uses part of it.");
        Reading spec = field("ufs.device.specification_version", device, 0x10, 2);
        add("spec", CHIP, "Specification", spec, Decode.ufsVersion(spec.number()), "Device descriptor, wSpecVersion",
            "The UFS version the chip says it follows.");
        Reading date = field("ufs.device.manufacturing_date", device, 0x12, 2);
        add("date", CHIP, "Chip made", date, Decode.ufsDate(date.number()),
            "Device descriptor, wManufactureDate, BCD month and year", DATE);
        Reading fw = in.get("ufs.string.product_revision");
        add("firmware", CHIP, "Chip firmware", fw, fw.text, "Product revision string",
            "The maker's firmware revision. No public list explains these codes.");

        code("life_a", "Main flash, estimate A", Item.Gauge.WEAR, field("ufs.health.life_time_estimation_a", health, 3, 1),
            true, "Health descriptor, bDeviceLifeTimeEstA", "The maker's first way of estimating wear. " + LIFE);
        code("life_b", "Main flash, estimate B", Item.Gauge.WEAR, field("ufs.health.life_time_estimation_b", health, 4, 1),
            true, "Health descriptor, bDeviceLifeTimeEstB", "The maker's second way of estimating wear. " + LIFE);
        writeBooster();
        code("pre_eol", "Spare blocks", Item.Gauge.SPARE, field("ufs.health.eol_info", health, 2, 1),
            true, "Health descriptor, bPreEOLInfo", SPARE + "Critical: 90% is used." + BACK_UP);
        exceptions();

        androidHistory(in.get("ufs.boot.sectors_written"));
        boot("io_errors", "Command errors since boot", "ufs.boot.io_errors",
            "Counted by Linux since the last restart. A few are common, because the notices a chip sends at "
            + "power-on are counted too. The chip offers no standard permanent error log.");
        boot("io_timeouts", "Command timeouts since boot", "ufs.boot.io_timeouts",
            "Counted by Linux since the last restart.");
        notExposed();
        rawEvidence();
    }

    private void writeBooster() {
        Reading features = field("ufs.device.ext_feature_sup", device, 0x4f, 4);
        boolean supported = features.number() < 0 || (features.number() & EXT_WRITE_BOOSTER) != 0;
        long mode = field("ufs.device.wb_presv_us_en", device, 0x53, 1).number();
        String explain = "WriteBooster is a fast write cache made from part of the flash. It has its own rated limit, so "
            + "it can be in a different band from the main flash. Makers do not publish the formula. A higher "
            + "band has several possible causes: earlier use, factory testing, or how the maker counts.";
        if (mode == 1) explain += " On this chip the cache shares its blocks with your files, so normal writes also count here.";
        code("life_wb", "WriteBooster cache", Item.Gauge.WEAR, in.get("ufs.attr.wb_life_time_est"), supported,
            "Attribute 1Eh, bWriteBoosterBufferLifeTimeEst", explain + " " + LIFE);
    }

    private void exceptions() {
        Reading r = in.get("ufs.attr.exception_event_status");
        long n = r.number();
        add("exceptions", HEALTH, "Chip alerts", r, n < 0 ? null : n == 0 ? "None active" : "Active, see raw value",
            "Attribute 0Eh, wExceptionEventStatus", "Alerts active right now, such as high temperature or urgent "
            + "background work. Zero here is a real answer: no alert is active. It is not a history.");
    }

    private void boot(String id, String label, String key, String explain) {
        Reading r = in.get(key);
        add(id, HISTORY, label, r, r.number() < 0 ? null : Long.toString(r.number()), "Linux SCSI device counters", explain);
    }

    private void rawEvidence() {
        Reading r = in.get("desc.health");
        String src = "READ DESCRIPTOR, type 09h, through the kernel's ufs-bsg node";
        if (!in.root() || r.state != Reading.State.VALUE) {
            Status s = !in.root() ? Status.NO_ACCESS : why(r);
            add("raw_health", RAW, "Health descriptor", s, shortText(s), "", src, "The chip's complete health answer.");
            return;
        }
        add("raw_health", RAW, "Health descriptor", r, health == null ? null : health.length + " bytes", src,
            "The chip's complete health answer, before any decoding.");
        if (health != null && health.length >= 0x25) {
            boolean zero = true;
            for (int i = 5; i < 0x25; i++) zero &= health[i] == 0;
            add("vendor", RAW, "Maker's private bytes", Status.UNDEFINED, zero ? "All zero, meaning unknown"
                : "Present, meaning unknown", Decode.spaced(health, 5, 0x25), "Health descriptor, bytes 05h to 24h", VENDOR);
        }
        long refresh = Decode.be(health, 0x25, 4);
        if (refresh >= 0)
            add("refresh", RAW, "Refresh operations", Status.REPORTED, Long.toString(refresh),
                String.format(Locale.ROOT, "0x%08x", refresh), "Health descriptor, dRefreshTotalCount",
                "How often the chip rewrote its data at the system's request. Many systems never use this, "
                + "so zero does not mean unused storage.");
        if (compared > 0)
            add("crosscheck", RAW, "Cross-check", differed == 0 ? Status.REPORTED : Status.FAILED,
                differed == 0 ? compared + " of " + compared + " values agree" : differed + " of " + compared + " values differ",
                "", "Kernel sysfs compared with raw descriptors",
                "Two ways of asking the same chip. Agreement shows that the raw values were read correctly. It cannot show "
                + "whether the chip's own firmware reports honestly.");
    }
}
