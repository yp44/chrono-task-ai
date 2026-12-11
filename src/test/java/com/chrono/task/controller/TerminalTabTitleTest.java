package com.chrono.task.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TerminalTabTitleTest {

    @Test
    void testShowsInitialTitle() {
        TerminalTabTitle title = new TerminalTabTitle("bash");

        assertEquals("bash", title.displayed());
        assertEquals("bash", title.tooltip());
        assertFalse(title.isCustom());
    }

    @Test
    void testShellTitleReplacesInitialOne() {
        TerminalTabTitle title = new TerminalTabTitle("bash");

        title.setAutomatic("user@host: ~/project");

        assertEquals("user@host: ~/project", title.displayed());
    }

    @Test
    void testBlankShellTitleIsIgnored() {
        TerminalTabTitle title = new TerminalTabTitle("bash");

        title.setAutomatic("   ");
        title.setAutomatic(null);

        assertEquals("bash", title.displayed());
    }

    @Test
    void testCustomNameWinsOverLaterShellTitles() {
        TerminalTabTitle title = new TerminalTabTitle("bash");

        title.rename("build");
        title.setAutomatic("user@host: /tmp");

        assertTrue(title.isCustom());
        assertEquals("build", title.displayed());
        assertEquals("build\nuser@host: /tmp", title.tooltip());
    }

    @Test
    void testRenameStripsTheName() {
        TerminalTabTitle title = new TerminalTabTitle("bash");

        title.rename("  logs  ");

        assertEquals("logs", title.displayed());
    }

    @Test
    void testBlankNameResetsToShellTitle() {
        TerminalTabTitle title = new TerminalTabTitle("bash");
        title.rename("build");
        title.setAutomatic("user@host: ~");

        title.rename("  ");

        assertFalse(title.isCustom());
        assertEquals("user@host: ~", title.displayed());
    }

    @Test
    void testResetShowsLatestShellTitle() {
        TerminalTabTitle title = new TerminalTabTitle("bash");
        title.rename("build");
        title.setAutomatic("user@host: ~/a");
        title.setAutomatic("user@host: ~/b");

        title.reset();

        assertFalse(title.isCustom());
        assertEquals("user@host: ~/b", title.displayed());
        assertEquals("user@host: ~/b", title.tooltip());
    }

    @Test
    void testTooltipNotRepeatedWhenNameEqualsShellTitle() {
        TerminalTabTitle title = new TerminalTabTitle("bash");

        title.rename("bash");

        assertTrue(title.isCustom());
        assertEquals("bash", title.tooltip());
    }

    @Test
    void testUntouchedEditDoesNotFreezeTheShellTitle() {
        TerminalTabTitle title = new TerminalTabTitle("bash");
        title.setAutomatic("user@host: ~/a");

        title.applyEdit(title.displayed(), "user@host: ~/a");
        title.setAutomatic("user@host: /tmp");

        assertFalse(title.isCustom());
        assertEquals("user@host: /tmp", title.displayed());
    }

    @Test
    void testUntouchedEditIgnoresAShellTitleSentDuringTheEdit() {
        TerminalTabTitle title = new TerminalTabTitle("bash");
        title.setAutomatic("user@host: ~/a");
        String original = title.displayed();

        title.setAutomatic("user@host: /tmp"); // while the editor is open
        title.applyEdit(original, " user@host: ~/a ");

        assertFalse(title.isCustom());
        assertEquals("user@host: /tmp", title.displayed());
    }

    @Test
    void testEditedNameRenames() {
        TerminalTabTitle title = new TerminalTabTitle("bash");

        title.applyEdit("bash", "build");

        assertTrue(title.isCustom());
        assertEquals("build", title.displayed());
    }

    @Test
    void testUntouchedEditKeepsTheCustomName() {
        TerminalTabTitle title = new TerminalTabTitle("bash");
        title.rename("build");

        title.applyEdit("build", "build");

        assertTrue(title.isCustom());
        assertEquals("build", title.displayed());
    }

    @Test
    void testEmptiedEditResets() {
        TerminalTabTitle title = new TerminalTabTitle("bash");
        title.rename("build");

        title.applyEdit("build", "");

        assertFalse(title.isCustom());
        assertEquals("bash", title.displayed());
    }
}
