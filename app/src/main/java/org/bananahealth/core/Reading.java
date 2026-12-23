package org.bananahealth.core;

/** One raw answer from the collector, before any interpretation. */
public final class Reading {
    public enum State { VALUE, DENIED, ABSENT, REJECTED, ERROR }

    static final Reading MISSING = new Reading(State.ABSENT, "");

    public final State state;
    public final String text;

    Reading(State state, String text) {
        this.state = state;
        this.text = text;
    }

    public boolean ok() {
        return state == State.VALUE && !text.isEmpty();
    }

    /** The value as an unsigned number, or -1 if it is not one. Sysfs prints "0x01" or "512". */
    public long number() {
        if (!ok()) return -1;
        try {
            boolean hex = text.startsWith("0x") || text.startsWith("0X");
            return hex ? Long.parseLong(text.substring(2), 16) : Long.parseLong(text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
