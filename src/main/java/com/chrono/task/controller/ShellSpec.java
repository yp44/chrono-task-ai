package com.chrono.task.controller;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What a terminal tab runs: a command, a start directory and environment additions. Pure data, independent of the
 * pseudo-terminal library ({@link FfmShellConnection} turns it into a process).
 *
 * @param command     argv, already split (no shell parsing); never empty
 * @param directory   start directory, or null for the JVM's working directory
 * @param environment added to (and overriding) the application's own environment
 * @param term        value of {@code TERM}; blank means {@value #DEFAULT_TERM}
 */
public record ShellSpec(String[] command, Path directory, Map<String, String> environment, String term) {

    public static final String DEFAULT_TERM = "xterm-256color";

    public ShellSpec {
        if (command == null || command.length == 0 || Arrays.stream(command).anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("a shell needs a command");
        }
        command = command.clone();
        environment = environment == null ? Map.of() : Map.copyOf(environment);
        term = term == null || term.isBlank() ? DEFAULT_TERM : term;
    }

    /** The usual shell of this operating system ({@code cmd.exe}, else {@code $SHELL -i}), in the home directory. */
    public static ShellSpec defaultShell() {
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String[] command = windows ? new String[]{"cmd.exe"} : new String[]{unixShell(), "-i"};
        return new ShellSpec(command, Path.of(System.getProperty("user.home")), Map.of(), DEFAULT_TERM);
    }

    private static String unixShell() {
        String configured = System.getenv("SHELL");
        return configured == null || configured.isBlank() ? "/bin/sh" : configured;
    }

    /** Same spec, started in {@code directory}. */
    public ShellSpec in(Path directory) {
        return new ShellSpec(command, directory, environment, term);
    }

    /** Same spec, running {@code argv} instead. */
    public ShellSpec running(List<String> argv) {
        return new ShellSpec(argv.toArray(String[]::new), directory, environment, term);
    }

    /** A copy: the spec stays immutable. */
    @Override
    public String[] command() {
        return command.clone();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ShellSpec that
                && Arrays.equals(command, that.command)
                && Objects.equals(directory, that.directory)
                && environment.equals(that.environment)
                && term.equals(that.term);
    }

    @Override
    public int hashCode() {
        return Objects.hash(Arrays.hashCode(command), directory, environment, term);
    }

    @Override
    public String toString() {
        return "ShellSpec[command=" + Arrays.toString(command) + ", directory=" + directory
                + ", environment=" + environment.keySet() + ", term=" + term + "]";
    }
}
