package com.chrono.task.controller;

import com.kodedu.terminalfx.TerminalConnection;
import com.kodedu.terminalfx.TerminalExit;
import com.kodedu.terminalfx.TerminalSize;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Drives a real shell on a real pseudo-terminal through {@link FfmShellConnection}, without the JavaFX UI.
 * Linux only: it needs {@code /bin/sh}, {@code tty} and {@code stty}.
 */
@EnabledOnOs(OS.LINUX)
class FfmShellConnectionTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final ExecutorService executor = FfmShellConnection.newExecutor();
    private final RecordingWiring wiring = new RecordingWiring();
    private FfmShellConnection connection;
    private int commandCounter;

    @AfterEach
    void tearDown() {
        if (connection != null) {
            connection.close();
        }
        executor.shutdownNow();
    }

    @Test
    void testShellRunsOnAPseudoTerminalWithSpecAndSize(@TempDir Path dir) throws Exception {
        ShellSpec spec = new ShellSpec(new String[]{"/bin/sh", "-i"}, dir, Map.of("CHRONO_TEST", "42"), null);
        connection = new FfmShellConnection(spec, executor);
        connection.resize(new TerminalSize(100, 30)); // before open: becomes the initial size

        connection.open(wiring);

        assertTrue(wiring.ready.await(TIMEOUT.toSeconds(), TimeUnit.SECONDS), "ready");
        assertTrue(connection.process().isAlive());
        assertTrue(run("tty").startsWith("/dev/pts/"));
        assertEquals("30 100", run("stty size"));
        assertEquals(dir.toRealPath().toString(), run("pwd -P"));
        assertEquals("xterm-256color", run("echo \"$TERM\""));
        assertEquals("42", run("echo \"$CHRONO_TEST\""));

        connection.resize(new TerminalSize(132, 40));
        assertEquals("40 132", run("stty size"));
    }

    @Test
    void testExitReportsStatusAfterTheLastOutput(@TempDir Path dir) throws Exception {
        connection = new FfmShellConnection(new ShellSpec(new String[]{"/bin/sh"}, dir, null, null), executor);
        connection.open(wiring);

        send("printf 'bye%s\\n' 42; exit 7");

        TerminalExit exit = wiring.ended.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        assertEquals(new TerminalExit.Finished(7), exit);
        // Reported once the output was drained: the last line printed before "exit" is there.
        assertTrue(wiring.text().contains("bye42"), wiring.text());
    }

    @Test
    void testKeysTypedAfterTheShellExitedAreDropped(@TempDir Path dir) throws Exception {
        connection = new FfmShellConnection(new ShellSpec(new String[]{"/bin/sh"}, dir, null, null), executor);
        connection.open(wiring);

        send("exit 0");
        assertEquals(new TerminalExit.Finished(0), wiring.ended.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS));

        // The PTY is closed: without the guard this throws, and TerminalSession reports a failure instead of the exit.
        assertDoesNotThrow(() -> send("too late"));
    }

    @Test
    void testExecutorRunsDaemonPlatformThreads() throws Exception {
        Future<Thread> thread = executor.submit(Thread::currentThread);

        Thread used = thread.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        assertFalse(used.isVirtual(), "a native read would pin a virtual thread's carrier");
        assertTrue(used.isDaemon(), "must not keep the JVM alive");
        assertTrue(used.getName().startsWith("terminal-"), used.getName());
    }

    @Test
    @Disabled("pty4jffm 0.1.0: a blocked write holds the lock the reader needs (FdStreams), so a large paste deadlocks."
            + " Enable once pty4jffm is fixed.")
    void testLargePasteDoesNotDeadlock(@TempDir Path dir) throws Exception {
        connection = new FfmShellConnection(new ShellSpec(new String[]{"/bin/cat"}, dir, null, null), executor);
        connection.open(wiring);
        String paste = ("x".repeat(70) + "\n").repeat(1000); // ~70 KB, larger than the PTY buffers

        Future<?> pasting = executor.submit(() -> {
            connection.send(paste.getBytes(StandardCharsets.UTF_8));
            return null;
        });

        pasting.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    @Test
    @Disabled("pty4jffm 0.1.0: posix_spawn does not close the JVM's file descriptors in the child."
            + " Enable once pty4jffm is fixed.")
    void testShellDoesNotInheritTheApplicationsFiles(@TempDir Path dir) throws Exception {
        connection = new FfmShellConnection(new ShellSpec(new String[]{"/bin/sh", "-i"}, dir, null, null), executor);
        connection.open(wiring);

        String descriptors = run("ls -l /proc/$$/fd");

        assertFalse(descriptors.contains(".jar") || descriptors.contains("lib/modules"), descriptors);
    }

    @Test
    void testCloseEndsTheShell(@TempDir Path dir) throws Exception {
        connection = new FfmShellConnection(new ShellSpec(new String[]{"/bin/sh", "-i"}, dir, null, null), executor);
        connection.open(wiring);
        assertTrue(wiring.ready.await(TIMEOUT.toSeconds(), TimeUnit.SECONDS), "ready");

        connection.close();
        connection.close(); // idempotent

        assertEquals(new TerminalExit.ClosedByUser(), wiring.ended.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS));
        assertFalse(connection.process().isAlive());
        assertDoesNotThrow(() -> connection.send("ignored\n".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void testCloseBeforeOpenStartsNothing(@TempDir Path dir) throws Exception {
        connection = new FfmShellConnection(new ShellSpec(new String[]{"/bin/sh"}, dir, null, null), executor);
        connection.send("ignored\n".getBytes(StandardCharsets.UTF_8)); // before open: dropped
        connection.close();

        connection.open(wiring);

        assertNull(connection.process());
        assertEquals(1, wiring.ready.getCount());
    }

    @Test
    void testUnknownCommandFailsToOpen(@TempDir Path dir) {
        connection = new FfmShellConnection(
                new ShellSpec(new String[]{"/does/not/exist/chrono-shell"}, dir, null, null), executor);

        assertThrows(IOException.class, () -> connection.open(wiring));
        assertEquals(1, wiring.ready.getCount());
    }

    @Test
    void testEnvironmentAddsTermAndSpecValues() {
        ShellSpec spec = new ShellSpec(new String[]{"sh"}, null, Map.of("TERM", "dumb", "CHRONO_TEST", "1"), "vt100");

        Map<String, String> environment = FfmShellConnection.environment(spec);

        assertEquals("dumb", environment.get("TERM")); // the spec's own environment wins over its term
        assertEquals("1", environment.get("CHRONO_TEST"));
        System.getenv().forEach((name, value) -> {
            if (!name.equals("TERM") && !name.equals("CHRONO_TEST")) {
                assertEquals(value, environment.get(name), name);
            }
        });
        ShellSpec noEnvironment = new ShellSpec(new String[]{"sh"}, null, null, "vt100");
        assertEquals("vt100", FfmShellConnection.environment(noEnvironment).get("TERM"));
    }

    /** Runs {@code command} in the shell and answers what it printed, trimmed. */
    private String run(String command) throws Exception {
        int id = ++commandCounter;
        // The markers are printed by printf, so the echo of the typed line (which contains "%s") never matches.
        send("printf 'B%s\\n' " + id + "; " + command + "; printf 'E%s\\n' " + id);
        Pattern result = Pattern.compile("B" + id + "\\r?\\n(.*?)\\r?\\nE" + id + "\\r?\\n", Pattern.DOTALL);
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (System.nanoTime() < deadline) {
            Matcher matcher = result.matcher(wiring.text());
            if (matcher.find()) {
                return matcher.group(1).trim();
            }
            Thread.sleep(20);
        }
        return fail("no output for '" + command + "' in:\n" + wiring.text());
    }

    private void send(String line) throws IOException {
        connection.send((line + "\n").getBytes(StandardCharsets.UTF_8));
    }

    /** Collects what the connection reports, as the TerminalFX session would. */
    private static final class RecordingWiring implements TerminalConnection.Wiring {
        final CountDownLatch ready = new CountDownLatch(1);
        final CompletableFuture<TerminalExit> ended = new CompletableFuture<>();
        private final ByteArrayOutputStream output = new ByteArrayOutputStream();

        @Override
        public void ready() {
            ready.countDown();
        }

        @Override
        public synchronized void output(byte[] bytes, int offset, int length) {
            output.write(bytes, offset, length);
        }

        @Override
        public void ended(TerminalExit exit) {
            ended.complete(exit); // the first call wins, as in TerminalSession
        }

        synchronized String text() {
            return output.toString(StandardCharsets.UTF_8);
        }
    }
}
