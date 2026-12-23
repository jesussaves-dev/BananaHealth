package org.bananahealth.core;

import java.util.HashMap;
import java.util.Map;

/** Everything one collector run printed. */
public final class Snapshot {
    private static final int MAX_VALUE = 2048;

    private final Map<String, Reading> values = new HashMap<>();
    /** Lines that were not in the expected format. */
    public int malformedLines;

    public static Snapshot parse(String output) {
        Snapshot s = new Snapshot();
        for (String line : output.split("\n")) {
            if (line.isEmpty()) continue;
            String[] p = line.split("\t", 3);
            Reading.State state = p.length == 3 && p[0].matches("[a-z_.]{2,60}") ? state(p[1]) : null;
            if (state == null || p[2].length() > MAX_VALUE) {
                s.malformedLines++;
                continue;
            }
            s.values.put(p[0], new Reading(state, p[2].replaceAll("[^ -~]", "").trim()));
        }
        return s;
    }

    private static Reading.State state(String code) {
        switch (code) {
            case "V": return Reading.State.VALUE;
            case "D": return Reading.State.DENIED;
            case "A": return Reading.State.ABSENT;
            case "N": return Reading.State.REJECTED;
            case "E": return Reading.State.ERROR;
            default: return null;
        }
    }

    public Reading get(String key) {
        return values.getOrDefault(key, Reading.MISSING);
    }

    /** False when the script was cut short, so missing values prove nothing. */
    public boolean complete() {
        return get("format").number() == 1 && get("end").ok();
    }

    public boolean root() {
        return get("uid").number() == 0;
    }
}
