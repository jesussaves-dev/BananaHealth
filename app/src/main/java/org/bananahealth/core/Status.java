package org.bananahealth.core;

/** Why a value is, or is not, shown. These are never merged into "0" or "unknown". */
public enum Status {
    REPORTED("Reported"),
    UNDEFINED("Undefined: the chip answered, but gives no information"),
    RESERVED("Reserved: the chip returned a code the standard does not define"),
    UNSUPPORTED("Unsupported by this chip or kernel"),
    NO_ACCESS("Unavailable: Android blocks this without root"),
    NOT_EXPOSED("Unavailable: no standard field was found for this"),
    FAILED("Unavailable: the read failed or returned a malformed answer");

    public final String text;

    Status(String text) {
        this.text = text;
    }
}
