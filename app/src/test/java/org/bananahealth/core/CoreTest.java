package org.bananahealth.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

public class CoreTest {
    private static final String HEALTH = "2d09010101" + "00".repeat(40);

    // ---- fixtures

    private static BufferedReader open(String name) {
        return new BufferedReader(new InputStreamReader(CoreTest.class.getResourceAsStream("/" + name), StandardCharsets.UTF_8));
    }

    /** The audit's saved sysfs values, in the form the collector prints them. */
    private static Map<String, String> audit() throws IOException {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("format", "V\t1");
        m.put("uid", "V\t0");
        m.put("ufs.present", "V\t1");
        try (BufferedReader r = open("rg_dds_sysfs.txt")) {
            for (String l; (l = r.readLine()) != null; ) {
                int eq = l.indexOf(" = [");
                if (eq < 0) continue;
                String[] p = l.substring(0, eq).split("/");
                String group = p[p.length - 2].replace("_descriptors", "").replace("_descriptor", "").replace("attributes", "attr");
                m.put("ufs." + group + "." + p[p.length - 1], "V\t" + l.substring(eq + 4, l.lastIndexOf(']')));
            }
        }
        return m;
    }

    /** One raw descriptor from the audit's direct query dump, as plain hex. */
    private static String dump(String name) throws IOException {
        StringBuilder s = new StringBuilder();
        try (BufferedReader r = open("rg_dds_descriptors.txt")) {
            boolean in = false;
            for (String l; (l = r.readLine()) != null; ) {
                if (l.startsWith("  ") && in) s.append(l.replace(" ", ""));
                else in = l.startsWith("DESC " + name + " ") && s.length() == 0;
            }
        }
        return s.toString();
    }

    private static Map<String, String> emmc() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("format", "V\t1");
        m.put("uid", "V\t0");
        m.put("mmc.type", "V\tMMC");
        m.put("mmc.name", "V\tTEST32");
        m.put("mmc.manfid", "V\t0x000015");
        m.put("mmc.date", "V\t08/2021");
        m.put("mmc.rev", "V\t0x8");
        m.put("mmc.sectors", "V\t61071360");
        m.put("mmc.life_time", "V\t0x03 0x0b");
        m.put("mmc.pre_eol_info", "V\t0x02");
        return m;
    }

    private static Diagnosis run(Map<String, String> m) {
        StringBuilder s = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) s.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
        return Diagnosis.of(Snapshot.parse(s + "end\tV\t1\n"));
    }

    private static void is(Diagnosis d, String id, Status status, String value) {
        assertEquals(id, status, d.item(id).status);
        assertEquals(id, value, d.item(id).value);
    }

    // ---- saved RG DDS evidence

    @Test public void auditSysfsDecodesToAuditValues() throws IOException {
        checkRgDds(run(audit()), true);
    }

    @Test public void rawDescriptorsAloneGiveTheSameValues() throws IOException {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("format", "V\t1");
        m.put("uid", "V\t0");
        for (String n : new String[] {"device", "geometry", "health"}) m.put("desc." + n, "V\t" + dump(n));
        assertEquals(HEALTH, dump("health"));
        checkRgDds(run(m), false);
    }

    private static void checkRgDds(Diagnosis d, boolean sysfs) {
        assertEquals("UFS", d.kind);
        is(d, "maker", Status.REPORTED, "Samsung");
        is(d, "capacity", Status.REPORTED, "255.9 GB");
        is(d, "spec", Status.REPORTED, "UFS 4.0");
        is(d, "date", Status.REPORTED, "April 2023");
        is(d, "life_a", Status.REPORTED, "0–10% used");
        is(d, "life_b", Status.REPORTED, "0–10% used");
        is(d, "pre_eol", Status.REPORTED, "Normal");
        if (!sysfs) return;
        is(d, "model", Status.REPORTED, "KLUEG4RHHD-B0G1");
        is(d, "firmware", Status.REPORTED, "1401");
        is(d, "life_wb", Status.REPORTED, "10–20% used");
        assertEquals("0x00000002", d.item("life_wb").raw);
    }

    @Test public void crossCheckAgreesAndCatchesADifference() throws IOException {
        Map<String, String> m = audit();
        for (String n : new String[] {"device", "geometry", "health"}) m.put("desc." + n, "V\t" + dump(n));
        assertEquals(Status.REPORTED, run(m).item("crosscheck").status);
        m.put("ufs.health.life_time_estimation_a", "V\t0x02");
        Item x = run(m).item("crosscheck");
        assertEquals(Status.FAILED, x.status);
        assertTrue(x.value, x.value.startsWith("1 of "));
    }

    // ---- every code

    @Test public void everyHealthCodeOfUfs() throws IOException {
        for (int c = 0; c < 256; c++) {
            Map<String, String> m = audit();
            m.put("ufs.health.life_time_estimation_a", String.format("V\t0x%02X", c));
            m.put("ufs.health.eol_info", String.format("V\t0x%02X", c));
            Diagnosis d = run(m);
            Status life = c == 0 ? Status.UNDEFINED : c <= 11 ? Status.REPORTED : Status.RESERVED;
            Status eol = c == 0 ? Status.UNDEFINED : c <= 3 ? Status.REPORTED : Status.RESERVED;
            assertEquals(life, d.item("life_a").status);
            assertEquals(life == Status.REPORTED ? c : 0, d.item("life_a").level);
            assertEquals(eol, d.item("pre_eol").status);
            assertEquals(String.format("0x%02X", c), d.item("life_a").raw);
        }
        assertEquals("90–100% used", Decode.lifeBand(10));
        assertEquals("Past its rated life", Decode.lifeBand(11));
    }

    @Test public void datesAndVersionsRejectNonsense() {
        assertEquals("December 2019", Decode.ufsDate(0x1219));
        for (long bad : new long[] {0x0000, 0x1323, 0x0a23, 0x042f, -1, 0x10423}) assertNull(Decode.ufsDate(bad));
        assertEquals("UFS 3.1", Decode.ufsVersion(0x0310));
        assertEquals("UFS 2.2", Decode.ufsVersion(0x0220));
        for (long bad : new long[] {0, 0x04a0, 0x0a00, 0x040f, 0x10400}) assertNull(Decode.ufsVersion(bad));
        for (String bad : new String[] {"00/2021", "13/2021", "8/2021", ""}) assertNull(Decode.mmcDate(bad));
    }

    // ---- unavailable, unsupported, undefined and zero stay apart

    @Test public void missingValuesKeepTheirReason() throws IOException {
        Map<String, String> m = audit();
        m.put("ufs.health.life_time_estimation_a", "D\t");
        m.put("ufs.health.life_time_estimation_b", "N\t");
        m.put("ufs.health.eol_info", "E\t");
        m.put("ufs.boot.io_timeouts", "V\t0");
        Diagnosis d = run(m);
        assertEquals(Status.NO_ACCESS, d.item("life_a").status);
        assertEquals(Status.UNSUPPORTED, d.item("life_b").status);
        assertEquals(Status.FAILED, d.item("pre_eol").status);
        assertEquals(Status.REPORTED, d.item("io_timeouts").status);
        for (String id : new String[] {"writes_total", "erase_cycles", "power_on_hours", "bad_blocks"})
            is(d, id, Status.NOT_EXPOSED, "Unavailable");
    }

    @Test public void writeBoosterUnsupportedWhenTheFeatureBitIsClear() throws IOException {
        Map<String, String> m = audit();
        m.put("ufs.device.ext_feature_sup", "V\t0x00028633");
        m.put("ufs.attr.wb_life_time_est", "V\t0x00000000");
        assertEquals(Status.UNSUPPORTED, run(m).item("life_wb").status);
        m.put("ufs.device.ext_feature_sup", "V\t0x00028733");
        assertEquals(Status.UNDEFINED, run(m).item("life_wb").status);
    }

    // ---- malformed input

    @Test public void damagedDescriptorsAreIgnored() throws IOException {
        String good = dump("health");
        for (String bad : new String[] {"", "2d", "zz", good.substring(0, 40), good + "00", "2d07" + good.substring(4), "2d0"}) {
            Map<String, String> m = new LinkedHashMap<>();
            m.put("format", "V\t1");
            m.put("uid", "V\t0");
            m.put("ufs.present", "V\t1");
            m.put("desc.health", "V\t" + bad);
            Diagnosis d = run(m);
            assertFalse(bad, d.hasHealth());
            assertEquals(bad, Status.FAILED, d.item("raw_health").status);
        }
    }

    @Test public void garbageNeverBecomesAReading() throws IOException {
        for (String bad : new String[] {"hello", "-1", "0x", "0xffffffffffffffffff", "0x1ff", "1 2"}) {
            Map<String, String> m = audit();
            m.put("ufs.health.life_time_estimation_a", "V\t" + bad);
            m.put("ufs.device.manufacturing_date", "V\t" + bad);
            m.put("ufs.geometry.raw_device_capacity", "V\t" + bad);
            Diagnosis d = run(m);
            assertEquals(bad, Status.FAILED, d.item("life_a").status);
            assertEquals(bad, Status.FAILED, d.item("date").status);
            if (!bad.equals("0x1ff")) assertEquals(bad, Status.FAILED, d.item("capacity").status);
        }
        Snapshot s = Snapshot.parse("nonsense\nUPPER\tV\t1\nkey\tX\t1\nkey\tV\nlong\tV\t" + "a".repeat(3000) + "\nend\tV\t1\n");
        assertEquals(5, s.malformedLines);
        assertFalse(s.complete());
    }

    @Test public void cutShortOutputIsNeverAResult() {
        for (String cut : new String[] {"", "format\tV\t1\nuid\tV\t0\nufs.present\tV\t1\nufs.health.eol"}) {
            Diagnosis d = Diagnosis.of(Snapshot.parse(cut));
            assertFalse(d.complete);
            assertTrue(d.summary().contains("stopped early"));
        }
    }

    // ---- eMMC (synthetic: no eMMC device was available)

    @Test public void emmcFromSysfs() {
        Diagnosis d = run(emmc());
        assertEquals("eMMC", d.kind);
        is(d, "maker", Status.REPORTED, "Samsung");
        is(d, "spec", Status.REPORTED, "eMMC 5.1");
        is(d, "date", Status.REPORTED, "August 2021");
        is(d, "capacity", Status.REPORTED, "31.3 GB");
        is(d, "life_a", Status.REPORTED, "20–30% used");
        is(d, "life_b", Status.REPORTED, "Past its rated life");
        is(d, "pre_eol", Status.REPORTED, "Warning");
        assertEquals(Status.UNSUPPORTED, d.item("life_wb").status);
        assertTrue(d.summary(), d.summary().startsWith("Back up"));
    }

    @Test public void emmcFromRegisterAlone() {
        byte[] e = new byte[512];
        e[192] = 8;
        e[267] = 1;
        e[268] = 2;
        e[269] = 1;
        StringBuilder hex = new StringBuilder();
        for (byte b : e) hex.append(String.format("%02x", b));
        Map<String, String> m = emmc();
        for (String k : new String[] {"life_time", "pre_eol_info", "rev"}) m.put("mmc." + k, "A\t");
        m.put("mmc.ext_csd", "V\t" + hex);
        Diagnosis d = run(m);
        is(d, "life_a", Status.REPORTED, "10–20% used");
        is(d, "pre_eol", Status.REPORTED, "Normal");
        assertEquals("01 02 01", d.item("raw_health").raw);
    }

    @Test public void oldAndBrokenEmmc() {
        Map<String, String> m = emmc();
        m.put("mmc.rev", "V\t0x6");
        m.put("mmc.life_time", "V\t0x00 0x00");
        assertEquals(Status.UNSUPPORTED, run(m).item("life_a").status);
        m.put("mmc.rev", "V\t0x7");
        assertEquals(Status.UNDEFINED, run(m).item("life_a").status);
        for (String bad : new String[] {"0x01", "0x01 0x01 0x01"}) {
            m.put("mmc.life_time", "V\t" + bad);
            assertEquals(bad, Status.FAILED, run(m).item("life_a").status);
            assertEquals(bad, Status.FAILED, run(m).item("life_b").status);
        }
    }

    @Test public void thirdSpareStageKeepsEachStandardsName() throws IOException {
        Map<String, String> m = emmc();
        assertEquals("Urgent", run(m).item("pre_eol").lastStage);
        assertEquals("Critical", run(audit()).item("pre_eol").lastStage);
        m.put("mmc.pre_eol_info", "V\t0x03");
        Item emmc = run(m).item("pre_eol");
        assertEquals("Urgent", emmc.value);
        assertFalse(emmc.explain, emmc.explain.contains("90%"));
        Map<String, String> u = audit();
        u.put("ufs.health.eol_info", "V\t0x03");
        assertEquals("Critical", run(u).item("pre_eol").value);
    }

    @Test public void summaryNamesMissingHealthValues() throws IOException {
        assertFalse(run(audit()).summary().contains("incomplete"));
        for (String gone : new String[] {"D\t", "E\t", "V\t0x00", "V\t0xFF", "V\thello"}) {
            Map<String, String> m = audit();
            m.put("ufs.health.life_time_estimation_b", gone);
            assertTrue(gone, run(m).summary().contains("incomplete. No usable value for: estimate B."));
            m.put("ufs.health.life_time_estimation_a", gone);
            assertTrue(gone, run(m).summary().contains("No usable value for: estimate A, estimate B."));
            m = audit();
            m.put("ufs.health.eol_info", gone);
            assertTrue(gone, run(m).summary().contains("No usable value for: spare blocks."));
        }
    }

    @Test public void unsupportedAndHiddenDevices() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("format", "V\t1");
        m.put("uid", "V\t0");
        Diagnosis d = run(m);
        assertTrue(d.summary().startsWith("No supported storage"));
        assertFalse(d.rootCouldHelp());
        m.put("uid", "V\t10234");
        m.put("bootdevice", "V\t1d84000.ufshc");
        d = run(m);
        assertTrue(d.summary(), d.summary().contains("suggest UFS"));
        assertTrue(d.rootCouldHelp());
        assertTrue(ReportText.discord(d, "1", "X", "14").contains("not readable"));
    }

    // ---- claims and exports

    @Test public void noWearLevelLeadsToAClaimAboutOrigin() throws IOException {
        for (int c = 1; c <= 11; c++) {
            Map<String, String> m = audit();
            m.put("ufs.attr.wb_life_time_est", "V\t0x" + Integer.toHexString(c));
            Diagnosis d = run(m);
            String s = d.summary().toLowerCase();
            assertFalse(s, s.contains("recycled") || s.contains("refurbished"));
            assertTrue(s, s.contains("cannot show whether storage is new"));
        }
    }

    @Test public void exportsAreSafeAndFit() throws IOException {
        Map<String, String> m = audit();
        m.put("desc.health", "V\t2d09010101" + "ab".repeat(32) + "00".repeat(8));
        // A hostile chip name, and keys the parser does not know.
        m.put("ufs.string.product_name", "V\t```@everyone <@1>" + "x".repeat(900));
        m.put("ufs.string.serial_number", "V\tSECRET123");
        m.put("package.list", "V\tcom.private.app");
        m.put("android.bytes_written", "V\t50000000000");
        m.put("android.window_seconds", "V\t400000");
        Diagnosis d = run(m);
        String full = ReportText.full(d, "1", "RG DDS", "16", "2026-01-01"), chat = ReportText.discord(d, "1", "RG DDS", "16");
        for (String t : new String[] {full, chat}) {
            assertFalse(t.contains("SECRET123"));
            assertFalse(t.contains("com.private"));
            assertFalse("unknown maker bytes could identify a chip", t.replace(" ", "").contains("abab"));
        }
        assertTrue(full.contains("withheld"));
        assertTrue(chat.length() <= ReportText.DISCORD_LIMIT);
        assertEquals("one opening and one closing fence", 3, chat.split("```", -1).length);
        assertFalse(chat.contains("@"));
        assertTrue(chat.contains("0–10% used [0x01]"));
    }

    // ---- what the shipped files may do

    @Test public void collectorStaysReadOnlyAndSkipsIdentifiers() throws IOException {
        StringBuilder code = new StringBuilder();
        for (String l : Files.readAllLines(Paths.get("src/main/assets/collect.sh")))
            if (!l.trim().startsWith("#")) code.append(l.replaceAll("2?>(/dev/null|&1)", "")).append('\n');
        String s = code.toString();
        for (String word : new String[] {"serial", "/cid", "vpd", "purge", "mount", "setenforce", "setprop", " dd ", "rm ", "echo ", "tee"})
            assertFalse(word, s.contains(word));
        // Outside awk comparisons (">=") nothing may redirect into a file.
        assertFalse(s.replace(">=", "").replace("<TAB>", "").contains(">"));
    }

    @Test public void appAsksForNoPermissions() throws IOException {
        String xml = new String(Files.readAllBytes(Paths.get("src/main/AndroidManifest.xml")), StandardCharsets.UTF_8);
        assertFalse(xml.contains("uses-permission"));
    }
}
