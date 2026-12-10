package com.chrono.task.controller;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import com.kodedu.terminalfx.TerminalConnection;
import com.kodedu.terminalfx.TerminalExit;
import com.kodedu.terminalfx.TerminalSize;

import fxterm.pty4jffm.PtyProcess;
import fxterm.pty4jffm.PtyProcessBuilder;
import fxterm.pty4jffm.WinSize;

/**
 * A local shell on a pseudo-terminal, as a TerminalFX {@link TerminalConnection}.
 *
 * <p>The pseudo-terminal comes from pty4jffm, which calls the OS through the Java FFM API (no JNA, no native file
 * extracted at run time). This is the only class that knows that library: switching to another PTY library means
 * rewriting this class only.
 *
 * <p>Threads: {@link #open} runs on a TerminalFX session thread; the output pump and the exit watcher run on the
 * {@code blocking} executor given by the embedder. {@link Wiring#ended} is reported once the process has exited and its
 * output has been drained, so the last lines a shell prints before {@code exit} are not lost.
 */
public final class FfmShellConnection implements TerminalConnection {

    /** How long the exit watcher waits for the pump to drain the output once the process has exited. */
    static final long DRAIN_TIMEOUT_MS = 1_000;

    private static final int BUFFER_SIZE = 8 * 1024;

    private final ShellSpec spec;
    private final Executor blocking;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final CountDownLatch drained = new CountDownLatch(1);

    private volatile PtyProcess process;
    private volatile TerminalSize size;

    /**
     * @param spec     what to start
     * @param blocking where the output pump and the exit watcher run (this class starts no thread of its own)
     */
    public FfmShellConnection(ShellSpec spec, Executor blocking) {
        this.spec = Objects.requireNonNull(spec, "spec");
        this.blocking = Objects.requireNonNull(blocking, "blocking");
    }

    /**
     * The executor to give to this class and to the TerminalFX session: daemon <b>platform</b> threads. The output pump
     * spends its life inside a native read, which pins a virtual thread to its carrier; with one pump per tab, as many
     * tabs as CPU cores would starve every other virtual thread (typing and new tabs would hang).
     */
    public static ExecutorService newExecutor() {
        return Executors.newCachedThreadPool(Thread.ofPlatform().daemon().name("terminal-", 0).factory());
    }

    /** The running process, or null before {@link #open} (exposed for tests). */
    PtyProcess process() {
        return process;
    }

    @Override
    public void open(Wiring wiring) throws IOException {
        if (closed.get()) {
            return;
        }
        PtyProcessBuilder builder = new PtyProcessBuilder(spec.command()).setEnvironment(environment(spec));
        Path directory = spec.directory();
        if (directory != null && Files.isDirectory(directory)) {
            builder.setDirectory(directory.toString());
        }
        TerminalSize initialSize = size;
        if (initialSize != null) {
            builder.setInitialColumns(initialSize.columns()).setInitialRows(initialSize.rows());
        }

        PtyProcess started = builder.start();
        process = started;
        if (closed.get()) {
            // Closed while the process was starting: do not leave it running.
            started.destroy();
            return;
        }
        applySize(); // a resize may have arrived during start()
        wiring.ready();

        blocking.execute(() -> pump(started.getInputStream(), wiring));
        blocking.execute(() -> watchExit(started, wiring));
    }

    /** The application's environment, plus {@code TERM}, plus the spec's additions (which win). */
    static Map<String, String> environment(ShellSpec spec) {
        Map<String, String> environment = new LinkedHashMap<>(System.getenv());
        environment.put("TERM", spec.term());
        environment.putAll(spec.environment());
        return environment;
    }

    private void pump(InputStream fromShell, Wiring wiring) {
        byte[] buffer = new byte[BUFFER_SIZE];
        try {
            int read;
            while ((read = fromShell.read(buffer)) >= 0) {
                wiring.output(buffer, 0, read);
            }
        } catch (IOException broken) {
            if (!closed.get()) {
                wiring.ended(new TerminalExit.Failed(broken));
            }
        } finally {
            drained.countDown();
        }
    }

    private void watchExit(PtyProcess running, Wiring wiring) {
        try {
            int status = running.waitFor();
            // A program that keeps the terminal open after the shell exited (e.g. a background job) must not keep
            // the tab open forever: the drain wait is bounded.
            drained.await(DRAIN_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            wiring.ended(closed.get() ? new TerminalExit.ClosedByUser() : new TerminalExit.Finished(status));
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            wiring.ended(new TerminalExit.ClosedByUser());
        }
    }

    @Override
    public void send(byte[] bytes) throws IOException {
        PtyProcess running = process;
        if (running == null || closed.get()) {
            return;
        }
        OutputStream toShell = running.getOutputStream();
        try {
            toShell.write(bytes);
            toShell.flush();
        } catch (IOException shellGone) {
            // Keys typed while the shell is exiting: the PTY is already closed but the exit is not reported yet.
            // Dropping them keeps a normal exit from being reported as a failure.
            if (!isEnding(running)) {
                throw shellGone;
            }
        }
    }

    private boolean isEnding(PtyProcess running) {
        return closed.get() || !running.isAlive() || drained.getCount() == 0;
    }

    @Override
    public void resize(TerminalSize newSize) {
        size = newSize;
        applySize();
    }

    private void applySize() {
        PtyProcess running = process;
        TerminalSize wanted = size;
        if (running == null || wanted == null) {
            return;
        }
        try {
            running.setWinSize(new WinSize(wanted.columns(), wanted.rows()));
        } catch (RuntimeException ignored) {
            // A shell that has already ended cannot be resized; nothing worth reporting.
        }
    }

    /** Ends the shell (hang-up, then kill if still alive after a grace period). Idempotent and non-blocking. */
    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        PtyProcess running = process;
        if (running != null) {
            running.destroy();
        }
    }
}
