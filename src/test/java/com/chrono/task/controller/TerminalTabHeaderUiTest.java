package com.chrono.task.controller;

import com.chrono.task.model.Settings;
import com.chrono.task.model.TerminalShell;
import com.chrono.task.ui.ThemeManager;
import com.kodedu.terminalfx.TerminalSession;
import com.kodedu.terminalfx.TerminalView;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.StackPane;
import javafx.scene.robot.Robot;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Renaming a terminal tab in a real {@link TerminalPanel} (real shells, JavaFX {@link Robot}). Needs a display, so it
 * only runs when asked: {@code xvfb-run -a mvn test -Dtest=TerminalTabHeaderUiTest -Dchronotaskai.ui.tests=true}.
 * Tabs run {@code /bin/sh}, which sends no title: the shell titles (OSC 0) are written by the tests.
 */
@EnabledOnOs(OS.LINUX)
@EnabledIfSystemProperty(named = "chronotaskai.ui.tests", matches = "true")
class TerminalTabHeaderUiTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private static Robot robot;
    private Stage stage;
    private TerminalPanel panel;

    @BeforeAll
    static void startToolkit() throws Exception {
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException alreadyStarted) {
            // Another test started it.
        }
        Platform.setImplicitExit(false);
        robot = fx(Robot::new);
    }

    @BeforeEach
    void openPanel() throws Exception {
        Settings settings = new Settings();
        settings.setTerminalShells(List.of(new TerminalShell("sh", "/bin/sh")));
        fx(() -> {
            panel = new TerminalPanel(settings, () -> {});
            Scene scene = new Scene(panel, 800, 300);
            ThemeManager.apply(scene, ThemeManager.DARK);
            stage = new Stage();
            stage.setScene(scene);
            stage.show();
            stage.requestFocus();
            panel.ensureOneTab();
            return null;
        });
        waitUntil("window active", stage::isFocused);
        waitUntil("terminal focused", () -> isInTerminal(stage.getScene().getFocusOwner()));
    }

    @AfterEach
    void closePanel() throws Exception {
        fx(() -> {
            panel.closeAll();
            stage.hide();
            return null;
        });
    }

    @Test
    void enterRenamesTheTabWithoutRunningTheShellCommandLine(@TempDir Path dir) throws Exception {
        Path marker = dir.resolve("marker");
        fx(() -> session().send("touch " + marker)); // typed in the shell, not run
        waitUntil("command line shown", () -> view().screenText().contains("touch " + marker));

        doubleClick(header());
        type("build");
        press(KeyCode.ENTER);

        assertEquals("build", fx(() -> header().getText()));
        assertTrue(fx(() -> header().isRenamed()));
        waitUntil("terminal focused again", () -> isInTerminal(stage.getScene().getFocusOwner()));
        TimeUnit.SECONDS.sleep(1);
        assertFalse(Files.exists(marker), "the Enter confirming the name reached the shell");

        // Control: the next Enter does reach the shell (so the check above can fail).
        press(KeyCode.ENTER);
        waitUntil("command run by the next Enter", () -> Files.exists(marker));
    }

    @Test
    void escapeCancelsTheEdit() throws Exception {
        doubleClick(header());
        type("other");
        press(KeyCode.ESCAPE);

        assertEquals("sh", fx(() -> header().getText()));
        assertFalse(fx(() -> header().isRenamed()));
        waitUntil("terminal focused again", () -> isInTerminal(stage.getScene().getFocusOwner()));
    }

    @Test
    void confirmingTheShellTitleUnchangedKeepsFollowingTheShell() throws Exception {
        fx(() -> { view().write("\033]0;user@host: ~/a\007"); return null; });
        waitUntil("shell title shown", () -> header().getText().equals("user@host: ~/a"));

        doubleClick(header());
        press(KeyCode.ENTER);
        fx(() -> { view().write("\033]0;user@host: /tmp\007"); return null; });

        waitUntil("new shell title shown", () -> header().getText().equals("user@host: /tmp"));
        assertFalse(fx(() -> header().isRenamed()));
    }

    @Test
    void shellTitlesDoNotReplaceTheName() throws Exception {
        doubleClick(header());
        type("logs");
        press(KeyCode.ENTER);
        fx(() -> { view().write("\033]0;user@host: /tmp\007"); return null; });

        waitUntil("tooltip with the shell title", () -> header().getTooltip().getText().equals("logs\nuser@host: /tmp"));
        assertEquals("logs", fx(() -> header().getText()));
    }

    @Test
    void focusMovedInTheWindowConfirmsButSwitchingWindowsDoesNot() throws Exception {
        doubleClick(header());
        type("api");

        Stage other = fx(() -> {
            Stage window = new Stage();
            window.setScene(new Scene(new StackPane(), 200, 100));
            window.show();
            window.requestFocus();
            return window;
        });
        waitUntil("window deactivated", () -> !stage.isFocused());
        assertTrue(fx(() -> header().getGraphic() != null), "switching windows ended the edit");

        fx(() -> { other.hide(); stage.requestFocus(); return null; });
        waitUntil("window active again", stage::isFocused);
        assertTrue(fx(() -> header().getGraphic() != null), "the edit did not survive the window switch");

        click(fx(() -> view()));
        waitUntil("edit confirmed", () -> header().getGraphic() == null);
        assertEquals("api", fx(() -> header().getText()));
    }

    @Test
    void contextMenuResetsAndCloses() throws Exception {
        doubleClick(header());
        type("build");
        press(KeyCode.ENTER);
        TerminalSession session = fx(this::session);

        fx(() -> { menuItem("Reset name").fire(); return null; });
        assertEquals("sh", fx(() -> header().getText()));

        fx(() -> { menuItem("Close").fire(); return null; });
        assertTrue(fx(() -> tabPane().getTabs().isEmpty()));
        waitUntil("shell ended", session::isClosed);
    }

    // ------------------------------------------------------------------ helpers (call FX objects on the FX thread)

    private TabPane tabPane() {
        return (TabPane) panel.getCenter();
    }

    private Tab tab() {
        return tabPane().getTabs().getFirst();
    }

    private TerminalTabHeader header() {
        return (TerminalTabHeader) tab().getGraphic();
    }

    private TerminalView view() {
        return (TerminalView) tab().getContent();
    }

    private TerminalSession session() {
        return (TerminalSession) tab().getUserData();
    }

    private MenuItem menuItem(String text) {
        return tab().getContextMenu().getItems().stream()
                .filter(item -> text.equals(item.getText()))
                .findFirst().orElseThrow();
    }

    private static boolean isInTerminal(Node node) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n instanceof TerminalView) {
                return true;
            }
        }
        return false;
    }

    private void doubleClick(TerminalTabHeader header) throws Exception {
        Point2D center = fx(() -> center(header));
        fx(() -> {
            robot.mouseMove(center);
            robot.mouseClick(MouseButton.PRIMARY);
            robot.mouseClick(MouseButton.PRIMARY);
            return null;
        });
        waitUntil("editing", () -> header().getGraphic() != null);
        // Keys sent by the Robot right after a text field gets the focus are often lost (plain JavaFX on GTK/Xvfb
        // too: no app bug, a person does not type that fast): let the field settle first.
        TimeUnit.MILLISECONDS.sleep(300);
    }

    private void click(Node node) throws Exception {
        Point2D center = fx(() -> center(node));
        fx(() -> {
            robot.mouseMove(center);
            robot.mouseClick(MouseButton.PRIMARY);
            return null;
        });
    }

    private static Point2D center(Node node) {
        Bounds bounds = node.localToScreen(node.getBoundsInLocal());
        return new Point2D(bounds.getCenterX(), bounds.getCenterY());
    }

    /** Types lower-case letters. */
    private void type(String letters) throws Exception {
        for (char c : letters.toCharArray()) {
            KeyCode code = KeyCode.getKeyCode(String.valueOf(Character.toUpperCase(c)));
            fx(() -> { robot.keyType(code); return null; });
        }
        waitUntil("typed '" + letters + "'", () -> stage.getScene().getFocusOwner() instanceof TextField field
                && field.getText().endsWith(letters));
    }

    private void press(KeyCode code) throws Exception {
        fx(() -> { robot.keyType(code); return null; });
        fx(() -> null); // let the key's events be dispatched
    }

    private static void waitUntil(String what, Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (!fx(condition)) {
            if (System.nanoTime() > deadline) {
                fail("Timed out waiting for: " + what);
            }
            TimeUnit.MILLISECONDS.sleep(50);
        }
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(action.call());
            } catch (Throwable t) {
                result.completeExceptionally(t);
            }
        });
        return result.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }
}
