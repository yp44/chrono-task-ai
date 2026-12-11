package com.chrono.task.controller;

import javafx.application.Platform;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;

/**
 * Header of a terminal tab, set as the tab's graphic: shows its {@link TerminalTabTitle} and renames it inline.
 * <p>
 * A double-click (or {@link #startEditing()}) puts a text field in place of the text: Enter confirms, Escape
 * cancels, moving the focus elsewhere confirms. A blank name resets the tab to its automatic title.
 * <p>
 * It is a {@link Label} on purpose: the tab pane's overflow menu copies the text of a label graphic (and of no
 * other node), so the tab keeps its name there.
 */
final class TerminalTabHeader extends Label {

    private final TerminalTabTitle title;
    /** Run after Enter/Escape (not after a focus loss, which already moved the focus): gives it back to the terminal. */
    private final Runnable onEditDone;
    private final Tooltip tooltip = new Tooltip();
    /** Name editor, {@code null} when not editing. */
    private TextField editor;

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
        if (editor != null) {
            return;
        }
        editor = new TextField(title.displayed());
        editor.getStyleClass().add("terminal-tab-title-editor");
        editor.setPrefColumnCount(Math.max(8, editor.getText().length()));
        editor.setOnAction(_ -> finishEditing(true));
        // A filter: the text field would otherwise let Escape bubble up.
        editor.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                event.consume();
                finishEditing(false);
            }
        });
        TextField field = editor;
        field.focusedProperty().addListener((_, _, focused) -> {
            if (!focused && editor == field) {
                stopEditing(true);
            }
        });

        setGraphic(editor);
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        editor.requestFocus();
        editor.selectAll();
    }

    /**
     * Enter/Escape: ends the edit and gives the focus back to the terminal, later: refocused at once, the terminal
     * would also receive the KEY_TYPED of this key (the shell would run its command line on Enter).
     */
    private void finishEditing(boolean commit) {
        stopEditing(commit);
        Platform.runLater(onEditDone);
    }

    private void stopEditing(boolean commit) {
        TextField field = editor;
        editor = null; // first: removing the focused field below triggers its focus listener
        if (commit) {
            title.rename(field.getText());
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
