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
        title.rename("build");

        title.rename("bash");

        assertTrue(title.isCustom());
        assertEquals("bash", title.tooltip());
    }

    @Test
    void testConfirmingTheDisplayedTitleDoesNotFreezeIt() {
        TerminalTabTitle title = new TerminalTabTitle("bash");
        title.setAutomatic("user@host: ~/a");

        title.rename(" user@host: ~/a ");
        title.setAutomatic("user@host: /tmp");

        assertFalse(title.isCustom());
        assertEquals("user@host: /tmp", title.displayed());
    }

    @Test
    void testConfirmingTheCustomNameKeepsIt() {
        TerminalTabTitle title = new TerminalTabTitle("bash");
        title.rename("build");

        title.rename("build");

        assertTrue(title.isCustom());
        assertEquals("build", title.displayed());
    }
}
