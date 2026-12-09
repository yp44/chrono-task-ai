package com.chrono.task.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ShellSpecTest {

    @Test
    void testBlankTermDefaultsToXterm256color() {
        assertEquals("xterm-256color", new ShellSpec(new String[]{"sh"}, null, null, null).term());
        assertEquals("xterm-256color", new ShellSpec(new String[]{"sh"}, null, null, "  ").term());
        assertEquals("vt100", new ShellSpec(new String[]{"sh"}, null, null, "vt100").term());
    }

    @Test
    void testCommandIsRequired() {
        assertThrows(IllegalArgumentException.class, () -> new ShellSpec(null, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new ShellSpec(new String[0], null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new ShellSpec(new String[]{"sh", null}, null, null, null));
    }

    @Test
    void testDefensiveCopies() {
        String[] argv = {"/bin/sh", "-i"};
        Map<String, String> env = new HashMap<>(Map.of("A", "1"));
        ShellSpec spec = new ShellSpec(argv, null, env, null);

        argv[0] = "changed";
        env.put("B", "2");
        spec.command()[1] = "changed too";

        assertArrayEquals(new String[]{"/bin/sh", "-i"}, spec.command());
        assertEquals(Map.of("A", "1"), spec.environment());
        assertEquals(Map.of(), new ShellSpec(argv, null, null, null).environment());
    }

    @Test
    void testInAndRunningKeepTheOtherFields(@TempDir Path dir) {
        ShellSpec base = new ShellSpec(new String[]{"sh"}, null, Map.of("A", "1"), "vt100");

        ShellSpec moved = base.in(dir).running(List.of("/bin/bash", "-l"));

        assertArrayEquals(new String[]{"/bin/bash", "-l"}, moved.command());
        assertEquals(dir, moved.directory());
        assertEquals(Map.of("A", "1"), moved.environment());
        assertEquals("vt100", moved.term());
    }

    @Test
    void testEqualityComparesCommandContents() {
        ShellSpec a = new ShellSpec(new String[]{"sh", "-i"}, Path.of("/tmp"), Map.of(), null);
        ShellSpec b = new ShellSpec(new String[]{"sh", "-i"}, Path.of("/tmp"), Map.of(), "xterm-256color");

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, a.running(List.of("sh")));
        assertTrue(a.toString().contains("[sh, -i]"));
    }

    @Test
    void testToStringHidesEnvironmentValues() {
        ShellSpec spec = new ShellSpec(new String[]{"sh"}, null, Map.of("TOKEN", "secret-value"), null);

        assertTrue(spec.toString().contains("TOKEN"));
        assertFalse(spec.toString().contains("secret-value"));
    }

    @Test
    void testDefaultShell() {
        ShellSpec spec = ShellSpec.defaultShell();

        assertEquals(Path.of(System.getProperty("user.home")), spec.directory());
        assertEquals("xterm-256color", spec.term());
        assertTrue(spec.environment().isEmpty());
        if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
            assertArrayEquals(new String[]{"cmd.exe"}, spec.command());
        } else {
            assertEquals("-i", spec.command()[1]);
        }
    }
}
