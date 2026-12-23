package org.bananahealth.core;

import java.util.Locale;

/** Pure decoding rules. Sources for each are listed in docs/METHODOLOGY.md. */
public final class Decode {
    private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"};

    private Decode() {}

    /** Life codes: 01h..0Ah are 10% wide bands, 0Bh is past the rated life. A band is never narrowed. */
    static String lifeBand(long code) {
        if (code >= 1 && code <= 10) return (code - 1) * 10 + "\u2013" + code * 10 + "% used";
        return code == 11 ? "Past its rated life" : null;
    }

    /** The two standards share the codes but name code 3 differently. */
    static String preEol(long code, String third) {
        return code == 1 ? "Normal" : code == 2 ? "Warning" : code == 3 ? third : null;
    }

    /** UFS wManufactureDate: BCD MMYY, so 0423h is April 2023. Null if it is not a date. */
    static String ufsDate(long v) {
        if (v < 0 || v > 0xffff) return null;
        int month = bcd((int) (v >> 8));
        int year = bcd((int) (v & 0xff));
        return month < 1 || month > 12 || year < 0 ? null : MONTHS[month - 1] + " " + (2000 + year);
    }

    /** The kernel prints the eMMC date as MM/YYYY. */
    static String mmcDate(String v) {
        if (!v.matches("[0-9]{2}/[0-9]{4}")) return null;
        int month = Integer.parseInt(v.substring(0, 2));
        return month < 1 || month > 12 ? null : MONTHS[month - 1] + " " + v.substring(3);
    }

    private static int bcd(int b) {
        int hi = b >> 4, lo = b & 15;
        return hi > 9 || lo > 9 ? -1 : hi * 10 + lo;
    }

    /** UFS wSpecVersion, BCD: major in the high byte, minor in the next digit, suffix last. Null if not BCD. */
    static String ufsVersion(long v) {
        if (v < 0x0100 || v > 0x9999) return null;
        int major = bcd((int) (v >> 8));
        if (major < 0 || bcd((int) (v & 0xff)) < 0) return null;
        String s = "UFS " + major + "." + (v >> 4 & 15);
        return (v & 15) == 0 ? s : s + (v & 15);
    }

    /** EXT_CSD_REV to eMMC version. */
    static String mmcVersion(long rev) {
        String[] names = {"4.0", "4.1", "4.2", "4.3", null, "4.41", "4.5", "5.0", "5.1"};
        return rev < 0 || rev >= names.length || names[(int) rev] == null ? null : "eMMC " + names[(int) rev];
    }

    /** IDs from Linux include/ufs/ufs_quirks.h. */
    static String ufsMaker(long id) {
        switch ((int) id) {
            case 0x12c: return "Micron";
            case 0x145: return "Western Digital";
            case 0x198: return "Toshiba / Kioxia";
            case 0x1ad: return "SK hynix";
            case 0x1ce: return "Samsung";
            default: return null;
        }
    }

    /** IDs from Linux drivers/mmc/core/card.h. */
    static String mmcMaker(long id) {
        switch ((int) id) {
            case 0x02: case 0x45: return "SanDisk";
            case 0x11: return "Toshiba / Kioxia";
            case 0x13: case 0xfe: return "Micron";
            case 0x15: return "Samsung";
            case 0x70: return "Kingston";
            case 0x90: return "SK hynix";
            default: return null;
        }
    }

    /** Decimal gigabytes, as storage is sold. */
    public static String bytes(long b) {
        if (b < 1_000_000_000L) return String.format(Locale.ROOT, "%.1f MB", b / 1e6);
        return b < 1_000_000_000_000L ? String.format(Locale.ROOT, "%.1f GB", b / 1e9)
            : String.format(Locale.ROOT, "%.2f TB", b / 1e12);
    }

    /** Hex text to bytes, or null when it is not clean hex. */
    static byte[] hex(String s) {
        if (s.isEmpty() || s.length() % 2 != 0 || !s.matches("[0-9a-fA-F]+")) return null;
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return b;
    }

    /** Big-endian unsigned field, or -1 when the descriptor is too short to contain it. */
    static long be(byte[] b, int offset, int size) {
        if (b == null || offset + size > b.length) return -1;
        long v = 0;
        for (int i = 0; i < size; i++) v = v << 8 | b[offset + i] & 0xff;
        return v;
    }

    static String spaced(byte[] b, int from, int to) {
        StringBuilder s = new StringBuilder();
        for (int i = from; i < to; i++) s.append(String.format(Locale.ROOT, i == from ? "%02x" : " %02x", b[i]));
        return s.toString();
    }
}
