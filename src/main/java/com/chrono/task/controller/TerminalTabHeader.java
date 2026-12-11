package com.chrono.task.controller;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.util.Subscription;

/**
 * Header of a terminal tab, set as the tab's graphic: shows its {@link TerminalTabTitle} and renames it inline.
 * <p>
 * A double-click (or {@link #startEditing()}) puts a text field in place of the text: Enter confirms, Escape
 * cancels, moving the focus elsewhere in the window confirms (switching to another window does not), and so does the
 * header leaving its scene (panel hidden, tab closed). A blank name resets the tab to its automatic title; an
 * untouched name changes nothing (see {@link TerminalTabTitle#applyEdit}).
 * <p>
 * It is a {@link Label} on purpose: the tab pane's overflow menu copies the text of a label graphic (and of no
 * other node), so the tab keeps its name there.
 */
final class TerminalTabHeader extends Label {

    /** Width of the name editor, in columns: fits the name, within bounds (shell titles can be long; it scrolls). */
    private static final int MIN_EDITOR_COLUMNS = 8;
    private static final int MAX_EDITOR_COLUMNS = 30;

    private final TerminalTabTitle title;
    /** Run after Enter/Escape (not after a focus loss, which already moved the focus): gives it back to the terminal. */
    private final Runnable onEditDone;
    private final Tooltip tooltip = new Tooltip();
    /** Name editor, {@code null} when not editing. */
    private TextField editor;
    /** Title displayed when the edit began: confirming it untouched changes nothing. */
    private String originalTitle;
    /** While editing: ends the edit when the focus moves elsewhere in the window or the header leaves its scene. */
    private Subscription editEnders = Subscription.EMPTY;

    TerminalTabHeader(String initialTitle, Runnable onEditDone) {
        this.title = new TerminalTabTitle(initialTitle);
        this.onEditDone = onEditDone;
        setTooltip(tooltip);
        setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
                event.consume();
                startEditing();
            }
        });
        refresh();
    }

    /** A title sent by the shell: shown unless the tab was renamed. */
    void setAutomaticTitle(String text) {
        title.setAutomatic(text);
        refresh();
    }

    boolean isRenamed() {
        return title.isCustom();
    }

    void resetName() {
        title.reset();
        refresh();
    }

    void startEditing() {
        Scene scene = getScene();
        if (editor != null || scene == null) {
            return;
        }
        originalTitle = title.displayed();
        editor = new TextField(originalTitle);
        editor.getStyleClass().add("terminal-tab-title-editor");
        editor.setPrefColumnCount(Math.clamp(originalTitle.length(), MIN_EDITOR_COLUMNS, MAX_EDITOR_COLUMNS));
        editor.setOnAction(_ -> finishEditing(true));
        // A filter: the text field would otherwise let Escape bubble up.
        editor.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                event.consume();
                finishEditing(false);
            }
        });

        setGraphic(editor);
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        editor.requestFocus();
        editor.selectAll();
        // Any other focus owner in the scene confirms the edit. Not Node.focused: it also turns false when the window
        // is deactivated (Alt+Tab), where the edit goes on. Leaving the scene (panel hidden, tab closed) confirms too.
        editEnders = scene.focusOwnerProperty().subscribe((_, _) -> stopEditing(true))
                .and(sceneProperty().subscribe((_, _) -> stopEditing(true)));
    }

    /**
     * Enter/Escape: ends the edit and gives the focus back to the terminal, later: refocused at once, the terminal
     * would also receive the KEY_TYPED of this key (the shell would run its command line on Enter). This relies on
     * the platform delivering a key's KEY_TYPED before the runnables queued while handling its KEY_PRESSED, which
     * holds on GTK, Windows (WM_CHAR is queued by TranslateMessage first) and macOS. Covered by
     * {@code TerminalTabHeaderUiTest}.
     */
    private void finishEditing(boolean commit) {
        stopEditing(commit);
        Platform.runLater(onEditDone);
    }

    private void stopEditing(boolean commit) {
        if (editor == null) {
            return;
        }
        editEnders.unsubscribe(); // first: the changes below must not end the edit a second time
        editEnders = Subscription.EMPTY;
        TextField field = editor;
        editor = null;
        if (commit) {
            title.applyEdit(originalTitle, field.getText());
        }
        setGraphic(null);
        setContentDisplay(ContentDisplay.TEXT_ONLY);
        refresh();
    }

    private void refresh() {
        setText(title.displayed());
        tooltip.setText(title.tooltip());
    }
}
