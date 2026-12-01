package com.chrono.task.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DesktopIntegrationTest {

    @Test
    void entryMatchesWindowClassAndUsesAbsoluteIcon() {
        String entry = DesktopIntegration.buildDesktopEntry(
                List.of("/opt/jdk/bin/java", "-m", "com.chrono.task/com.chrono.task.ChronoApp"),
                "/home/me/app", "/home/me/.local/share/icons/chrono-task-ai.png");

        assertTrue(entry.startsWith("[Desktop Entry]\n"));
        assertTrue(entry.contains("\nStartupWMClass=com.chrono.task.ChronoApp\n"));
        assertTrue(entry.contains("\nIcon=/home/me/.local/share/icons/chrono-task-ai.png\n"));
        assertTrue(entry.contains("\nPath=/home/me/app\n"));
        assertTrue(entry.contains("\nExec=\"/opt/jdk/bin/java\" \"-m\" \"com.chrono.task/com.chrono.task.ChronoApp\"\n"));
    }

    @Test
    void execArgsAreQuotedAndEscaped() {
        assertEquals("\"a b\"", DesktopIntegration.quoteExecArg("a b"));
        assertEquals("\"\\\\$HOME\"", DesktopIntegration.quoteExecArg("$HOME"));
        assertEquals("\"100%%\"", DesktopIntegration.quoteExecArg("100%"));
        assertEquals("\"say \\\\\"hi\\\\\"\"", DesktopIntegration.quoteExecArg("say \"hi\""));
        assertEquals("\"C:\\\\\\\\x\"", DesktopIntegration.quoteExecArg("C:\\x"));
    }

    @Test
    @EnabledOnOs(OS.LINUX) // Linux paths; DesktopIntegration only acts on Linux
    void notPackagedUsesTheJvmCommandLineWithAbsoluteJava() {
        assertEquals(Optional.of(List.of("/opt/jdk/bin/java", "-m", "com.chrono.task/com.chrono.task.ChronoApp")),
                DesktopIntegration.launchCommand(null,
                        List.of("java", "-m", "com.chrono.task/com.chrono.task.ChronoApp"), "/opt/jdk"));
    }

    @Test
    @EnabledOnOs(OS.LINUX) // Linux paths; DesktopIntegration only acts on Linux
    void notPackagedWithoutCommandLineRegistersNothing() {
        assertEquals(Optional.empty(), DesktopIntegration.launchCommand(null, List.of(), "/opt/jdk"));
        assertEquals(Optional.empty(), DesktopIntegration.launchCommand(null, List.of(""), "/opt/jdk"));
    }

    @Test
    @EnabledOnOs(OS.LINUX) // Linux paths; DesktopIntegration only acts on Linux
    void appImageRegistersItsNativeLauncher() {
        assertEquals(Optional.of(List.of("/home/me/apps/chrono-task-ai/bin/chrono-task-ai")),
                DesktopIntegration.launchCommand("/home/me/apps/chrono-task-ai/bin/chrono-task-ai",
                        List.of(), "/home/me/apps/chrono-task-ai/lib/runtime"));
    }

    @Test
    @EnabledOnOs(OS.LINUX) // Linux paths; DesktopIntegration only acts on Linux
    void installedPackageRegistersNothing() {
        assertEquals(Optional.empty(), DesktopIntegration.launchCommand("/opt/chrono-task-ai/bin/chrono-task-ai",
                List.of(), "/opt/chrono-task-ai/lib/runtime"));
        // Only the package install dir itself, not a look-alike prefix
        assertTrue(DesktopIntegration.launchCommand("/opt/chrono-task-ai-dev/bin/chrono-task-ai",
                List.of(), "/opt/chrono-task-ai-dev/lib/runtime").isPresent());
    }
}
