package com.chrono.task.ui;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * GNOME Shell never uses a window's own icon (_NET_WM_ICON) in the dash, taskbar or Alt-Tab: it only shows the
 * icon of the {@code .desktop} file whose {@code StartupWMClass} matches the window class, else a generic icon.
 * So on GNOME the app registers itself: icon + desktop entry in {@code ~/.local/share}, refreshed at each start
 * (the entry also works as a launcher, with the exact command line of the running JVM).
 * <p>
 * Packaged with jpackage (system property {@code jpackage.app-path} = native launcher): installed from the
 * {@code .deb}/{@code .rpm} the package already ships the desktop entry, so nothing is registered; a bare
 * app-image registers its native launcher.
 */
@Slf4j
public final class DesktopIntegration {

    static final String WM_CLASS = "com.chrono.task.ChronoApp";
    private static final String FILE_NAME = "chrono-task-ai";
    /** Install dir of the Linux native packages: {@code dist.linux.install.dir} of the pom + package name. */
    static final Path PACKAGE_INSTALL_DIR = Path.of("/opt", FILE_NAME);

    private DesktopIntegration() {
    }

    public static void registerIfGnome() {
        if (!System.getProperty("os.name", "").toLowerCase().contains("linux")
                || !System.getenv().getOrDefault("XDG_CURRENT_DESKTOP", "").toUpperCase().contains("GNOME")
                // Test runs with a throwaway settings file must not overwrite the user's launcher
                || System.getProperty("chronotaskai.settings.file") != null)
            return;
        try {
            String appPath = System.getProperty("jpackage.app-path");
            // Not ProcessHandle.Info: it drops the arguments when the command line exceeds 4 KB (long module path)
            List<String> jvmCommandLine = appPath != null ? List.of()
                    : List.of(new String(Files.readAllBytes(Path.of("/proc/self/cmdline"))).split("\0"));
            Optional<List<String>> command = launchCommand(appPath, jvmCommandLine, System.getProperty("java.home"));
            if (command.isEmpty())
                return;

            String xdgDataHome = System.getenv("XDG_DATA_HOME");
            Path dataHome = xdgDataHome != null && !xdgDataHome.isBlank()
                    ? Path.of(xdgDataHome)
                    : Path.of(System.getProperty("user.home"), ".local", "share");

            Path icon = dataHome.resolve("icons").resolve(FILE_NAME + ".png");
            try (InputStream in = DesktopIntegration.class.getResourceAsStream("/com/chrono/task/icons/app-icon-512.png")) {
                if (in == null)
                    return;
                Files.createDirectories(icon.getParent());
                Files.copy(in, icon, StandardCopyOption.REPLACE_EXISTING);
            }

            // A packaged app does not depend on its working directory (logs and data are under the home directory)
            String workDir = System.getProperty(appPath != null ? "user.home" : "user.dir");
            String entry = buildDesktopEntry(command.get(), workDir, icon.toString());
            Path desktopFile = dataHome.resolve("applications").resolve(FILE_NAME + ".desktop");
            if (Files.exists(desktopFile) && Files.readString(desktopFile).equals(entry))
                return;
            Files.createDirectories(desktopFile.getParent());
            Files.writeString(desktopFile, entry);
            log.info("Registered desktop entry {}", desktopFile);
        } catch (IOException | RuntimeException e) {
            log.warn("Could not register the desktop entry: {}", e.getMessage());
        }
    }

    /**
     * Command line of the desktop entry, or empty when no entry must be written.
     *
     * @param appPath        jpackage native launcher ({@code jpackage.app-path}), {@code null} when not packaged
     * @param jvmCommandLine command line of the running JVM (used when not packaged)
     * @param javaHome       {@code java.home} of the running JVM
     */
    static Optional<List<String>> launchCommand(String appPath, List<String> jvmCommandLine, String javaHome) {
        if (appPath != null) {
            // Installed from the native package, which ships its own desktop entry: no duplicate menu entry
            if (Path.of(appPath).toAbsolutePath().normalize().startsWith(PACKAGE_INSTALL_DIR))
                return Optional.empty();
            return Optional.of(List.of(appPath));
        }
        if (jvmCommandLine.isEmpty() || jvmCommandLine.getFirst().isEmpty())
            return Optional.empty();
        List<String> command = new ArrayList<>(jvmCommandLine);
        // argv[0] may be a bare "java": launchers do not have the shell PATH (sdkman)
        command.set(0, Path.of(javaHome, "bin", "java").toString());
        return Optional.of(command);
    }

    static String buildDesktopEntry(List<String> command, String workDir, String iconPath) {
        return """
                [Desktop Entry]
                Type=Application
                Name=Chrono Task AI
                Comment=Daily tasks, time tracking and notes
                Icon=%s
                Exec=%s
                Path=%s
                Terminal=false
                Categories=Office;ProjectManagement;
                StartupWMClass=%s
                """.formatted(iconPath,
                command.stream().map(DesktopIntegration::quoteExecArg).collect(Collectors.joining(" ")),
                workDir, WM_CLASS);
    }

    /** Desktop Entry spec: quote each arg, escape {@code " ` $ \} inside quotes, and double {@code %}. */
    static String quoteExecArg(String arg) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : arg.toCharArray()) {
            switch (c) {
                case '"', '`', '$', '\\' -> sb.append('\\').append(c);
                case '%' -> sb.append("%%");
                default -> sb.append(c);
            }
        }
        // The desktop file itself is unescaped first: a literal backslash must be doubled once more
        return sb.append('"').toString().replace("\\", "\\\\");
    }
}
