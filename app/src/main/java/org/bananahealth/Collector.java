package org.bananahealth;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bananahealth.core.Snapshot;

/** Runs the fixed collector script. Nothing the user types ever reaches a shell. */
final class Collector {
    enum Outcome { READ, NO_SU, REFUSED, TIMED_OUT, FAILED }

    static final class Result {
        final Outcome outcome;
        final Snapshot snapshot;

        Result(Outcome outcome, Snapshot snapshot) {
            this.outcome = outcome;
            this.snapshot = snapshot;
        }
    }

    private static final int MAX_OUTPUT = 256 * 1024;

    private Collector() {}

    /** Blocks; call from a worker thread. root = true makes the root manager show its own prompt. */
    static Result run(Context c, boolean root) {
        String script;
        try (InputStream in = c.getAssets().open("collect.sh")) {
            script = read(in);
        } catch (IOException e) {
            return new Result(Outcome.FAILED, null);
        }
        String helper = c.getApplicationInfo().nativeLibraryDir + "/libbananaufs.so";
        if (root && new File(helper).isFile() && !helper.contains("'")) script = "HELPER='" + helper + "'\n" + script;

        Process p;
        try {
            p = new ProcessBuilder(root ? new String[] {"su", "-c", "sh"} : new String[] {"/system/bin/sh"})
                .redirectError(ProcessBuilder.Redirect.to(new File("/dev/null"))).start();
        } catch (IOException e) {
            return new Result(root ? Outcome.NO_SU : Outcome.FAILED, null);
        }
        AtomicBoolean expired = new AtomicBoolean();
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
        timer.schedule(() -> {
            expired.set(true);
            p.destroy();
        }, root ? 90 : 20, TimeUnit.SECONDS);
        String output = "";
        try {
            try (OutputStream out = p.getOutputStream()) {
                out.write(script.getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                // su closed its input because access was refused; the missing uid line shows that below.
            }
            output = read(p.getInputStream());
        } catch (IOException e) {
            // Killed by the timer, or cut off: the missing end marker shows that below.
        } finally {
            timer.shutdownNow();
            p.destroy();
        }
        Snapshot s = Snapshot.parse(output);
        if (expired.get()) return new Result(Outcome.TIMED_OUT, s);
        if (root && !s.root()) return new Result(Outcome.REFUSED, s);
        return new Result(Outcome.READ, s);
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; out.size() < MAX_OUTPUT && (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
