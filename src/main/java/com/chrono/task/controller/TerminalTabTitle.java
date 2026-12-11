package com.chrono.task.controller;

import java.util.Objects;

/**
 * Title of a terminal tab. The automatic title is the tab's initial name, then the latest title sent by the shell
 * (OSC 0/2). A name set by the user takes precedence over it until reset; the automatic title is still tracked
 * meanwhile, so a reset shows the current one at once. Plain Java (no JavaFX), so it can be unit tested.
 */
final class TerminalTabTitle {

    private String automatic;
    /** Name set by the user, {@code null} when the tab was not renamed. */
    private String custom;

    TerminalTabTitle(String initial) {
        this.automatic = Objects.requireNonNull(initial, "initial");
    }

    /** Records a title sent by the shell. Blank titles are ignored: the tab keeps a readable name. */
    void setAutomatic(String title) {
        if (title != null && !title.isBlank()) {
            automatic = title.strip();
        }
    }

    /**
     * Renames the tab. A blank name resets it to the automatic title. The title already displayed changes nothing:
     * confirming the editor untouched must not freeze the shell's current title as a custom name.
     */
    void rename(String name) {
        if (name == null || name.isBlank()) {
            custom = null;
        } else if (!name.strip().equals(displayed())) {
            custom = name.strip();
        }
    }

    void reset() {
        custom = null;
    }

    boolean isCustom() {
        return custom != null;
    }

    /** What the tab header shows: the user's name if any, otherwise the automatic title. */
    String displayed() {
        return isCustom() ? custom : automatic;
    }

    /** Tooltip of the tab header: the displayed title, followed by the automatic one when the tab was renamed. */
    String tooltip() {
        return isCustom() && !custom.equals(automatic) ? custom + "\n" + automatic : displayed();
    }
}
