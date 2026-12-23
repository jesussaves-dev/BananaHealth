package org.bananahealth.core;

/** One decoded line: the raw value always travels with its interpretation. */
public final class Item {
    public enum Gauge { NONE, WEAR, SPARE }

    public final String id;
    public final String section;
    public final String label;
    public final Status status;
    /** Decoded meaning, or a short reason when there is no value. */
    public final String value;
    /** Exactly what was returned; empty when nothing was. */
    public final String raw;
    public final String source;
    public final String explain;
    /** Reported code for gauges: 1-11 for WEAR, 1-3 for SPARE, otherwise 0. */
    public final int level;
    public final Gauge gauge;

    Item(String id, String section, String label, Status status, String value, String raw,
         String source, String explain, Gauge gauge, int level) {
        this.id = id;
        this.section = section;
        this.label = label;
        this.status = status;
        this.value = value;
        this.raw = raw;
        this.source = source;
        this.explain = explain;
        this.gauge = gauge;
        this.level = level;
    }
}
