# Chrono Task AI

A powerful Java 25 + JavaFX Application for daily task management, time tracking, and Jira integration.

The project is called `Chrono Task AI` not because it proposes AI features, but because it has been mostly developed by
Google Antigravity AI-powered integrated development environment. It is a project to test this tool.

## Features & Usage

### 1. Task Management
Organize your daily work with a flexible list of tasks.
*   **Create**: Click the **"Add New Task"** button at the bottom of the list.
*   **Edit**: Select a task and use the form on the right to update its **Description**.
*   **Reorder**: Drag and drop tasks within the list to prioritize them.
*   **Filter**: Use the search bar at the top of the list to filter tasks by name.

### 2. Smart Time Tracking
Automatically track how much time you spend on each contest.
*   **Auto-Start**: Clicking a task immediately starts the timer for it.
*   **Statistics**: The top bar displays:
    *   **Active**: Duration of the current session.
    *   **Today**: Total duration for the active task today.
    *   **30d**: Total duration for the active task over the last 30 days.
    *   **Total**: Cumulative duration since the task was created.
*   **Manual Adjustment**: Need to correct a mistake? Enter a duration in minutes (positive or negative) in the **"Adjust Time"** field and click **"Apply"**.

### 3. Jira Integration
Seamlessly link your local tasks to Jira tickets.
*   **Linking**: Paste a full Jira URL (e.g., `https://company.atlassian.net/browse/PROJ-123`) into the **Jira URL** field or the Task Description.
*   **Sync**: The app will automatically fetch the Ticket Summary and Status. The Status is displayed as a badge on the task list.
*   **Refresh**: Click the Status badge on a task to manually refresh its status from Jira.

### 4. Git Integration (Automatic Backup)
Keep your data safe with automated Git versioning.
*   **Automatic Backups**: If Git is installed and enabled, the application automatically commits your `data.json` at regular intervals.
*   **Init Repository**: The app will automatically run `git init` in your data directory if it's not already a repository.
*   **Status Tracking**: The UI displays the last commit message to confirm backups are working.

### 5. Markdown Notes & Documentation
Keep detailed context right next to your tasks.
*   **Markdown Editor**: Use the central text area to write comprehensive documentation for your task.
*   **Live Preview**: See your Markdown rendered instantly in the WebView panel.
*   **Daily Notes**: Use the **"Daily note"** field to add specific updates for *today*. These are stored efficiently in the task's history.

### 6. History & Insights
Review your past work.
*   **Calendar View**: Switch to the **History** tab and select a date from the DatePicker.
*   **Daily Log**: View a summary of all tasks worked on that day, including durations and daily notes.

### 7. Integrated Terminal
*   **Toggle**: Press **Ctrl+F12** to show or hide a terminal panel at the bottom of the window.
*   **Tabs**: Click **"+"** to open more shells, each in its own tab. Closing a tab (or typing `exit`) ends its shell.
*   **Persistent while hidden**: Hiding the panel keeps the shells running.
*   **Settings**: Shell, start directory, theme, font, size, scrollback and copy/paste behaviour are in the **Settings** tab.

### 8. Data Persistence
*   **Auto-Save**: The application automatically saves all tasks and history to `data.json` every 3 minutes.

## Configuration

Detailed settings can be configured in the **Settings** tab. The configuration is stored in `~/.chrono-task-ai.settings.json`.

### Jira Settings
- **Jira Email**: Your Atlassian account email.
- **Jira API Token**: An API token generated from your Atlassian account.

### Storage Settings
- **Data Storage Path**: The directory where `data.json` is stored. Default: `~/.chrono-task-ai/`.

### Git Backup Settings
- **Enable Git Backup**: Toggle automated Git backups on or off.
- **Backup Interval**: How often to perform a backup (e.g., every 1 hour).
- **Backup Unit**: Units for the interval (Minutes, Hours, Days).

## Architecture

This project follows a clean **MVC (Model-View-Controller)** architecture built with **JavaFX**.

### Key Components

*   **Model (`com.chrono.task.model`)**:
    *   `Task`: The core entity containing description, history (`TaskDailyWork`), and Jira metadata.
    *   `Settings`: Stores user configuration.
*   **View (`src/main/resources/.../view`)**:
    *   `main_view.fxml`: Defines the UI layout.
*   **Controller (`com.chrono.task.controller`)**:
    *   `MainController`: Handles UI events and updates the View.
*   **Services (`com.chrono.task.service`)**:
    *   `TaskService`: Manages the list of tasks and CRUD operations.
    *   `TimerService`: Background thread for time tracking.
    *   `JiraService`: REST client for Atlassian API.
    *   `GitService`: Executes Git commands.
    *   `GitBackupService`: Manages the scheduled backup tasks.
*   **Persistence (`com.chrono.task.persistence`)**:
    *   `JsonStorageService`: Manages saving/loading the main `data.json`.
    *   `SettingsStorageService`: Manages `~/.chrono-task-ai.settings.json`.

### Libraries & Tools

*   **Java 25**: Leveraging the latest language features.
*   **JavaFX**: For a responsive desktop UI.
*   **Jackson**: For robust JSON data binding.
*   **Flexmark**: For parsing and rendering Markdown.
*   **TerminalFX** (xterm.js + pty4j): For the integrated terminal.
*   **Lombok**: To reduce boilerplate code.

## Requirements

*   JDK 27 (preview features enabled)
*   Maven 3.8+
*   Git (Optional, for backup features)

## Build & Run

```bash
# Build and Run Tests
mvn clean verify

# Start Application
mvn javafx:run
```

Logs are written to the console and to `~/.chrono-task-ai/logs/chrono-task.log` (override with `-Dchronotaskai.log.dir=...`).

## Build a Native Executable

`jpackage` builds a self-contained application with a bundled Java runtime **including JavaFX**: end users need no JDK, no JavaFX and no Maven.

```bash
mvn -Pdist clean verify
```

Binaries are only built with the `dist` profile, and only **for the OS and the CPU architecture the build runs on** (jpackage does not cross-build: a `.dmg` built on Apple Silicon does not run on an Intel Mac, an `aarch64` Linux build does not run on `x86_64`). Output in `target/dist/`:

| Build OS | App-image (runs without install) | Installer |
|---|---|---|
| Linux | `chrono-task-ai/` (launcher `bin/chrono-task-ai`) | `chrono-task-ai_<version>-<timestamp>_<arch>.deb` (menu entry, installed in `/opt/chrono-task-ai`) |
| Windows | `Chrono Task AI/` (launcher `Chrono Task AI.exe`) | `Chrono Task AI-<version>.exe` (Start menu, optional desktop shortcut, per-user install possible) |
| macOS | `Chrono Task AI.app` | `Chrono Task AI-<version>.dmg` (unsigned, see below) |

The `.exe` and `.dmg` names do not contain the architecture: keep track of which machine built them.

Options:
*   `-Ddist.installer=false`: app-image only (no installer tools needed).
*   `-Ddist.linux.type=rpm`: build an `.rpm` instead of a `.deb` (needs `rpmbuild`).
*   `-Ddist.linux.release=<n>`: Linux package revision (Debian revision / RPM release), default = build time `yyyyMMddHHmm` (UTC).
*   `-Ddist.javafx.legal=false`: skip the JavaFX legal notices (offline build, see Licenses below).
*   `-DskipTests`: as usual.

Prerequisites besides JDK 27 + Maven (installers only):
*   **Linux**: `fakeroot` and `dpkg-deb` for the `.deb` (`sudo apt install fakeroot`); the build stops at once with the fix if one is missing.
*   **Windows**: [WiX Toolset](https://wixtoolset.org/) on the `PATH` (v3, or v4+/v5 with the `WixToolset.UI.wixext` and `WixToolset.Util.wixext` extensions).
*   **macOS**: Xcode command line tools.

### Installing and Upgrading

*   **Linux**: `sudo apt install ./target/dist/chrono-task-ai_*.deb`. The app is in `/opt/chrono-task-ai` (launcher `/opt/chrono-task-ai/bin/chrono-task-ai`, not on the `PATH`) with a "Chrono Task AI" menu entry. A newer build installs over the previous one with the same command (each build gets a newer revision); to reinstall a package with the same version: `sudo apt install --reinstall ./target/dist/chrono-task-ai_<...>.deb`.
*   **Windows**: run the `.exe`. Increase the pom version for each installer you distribute: two installers with the same version cannot replace each other, so otherwise uninstall first (Settings > Apps). Windows versions: major and minor <= 255, patch <= 65535.
*   **macOS**: open the `.dmg` and drag the app to Applications (replace the previous one). The app is not signed nor notarized: on macOS 15+, the first launch is blocked; allow it in System Settings > Privacy & Security > "Open Anyway", or run `xattr -dr com.apple.quarantine "/Applications/Chrono Task AI.app"`. The version must start at 1 (`0.x` is refused).

In all cases settings and data (`~/.chrono-task-ai.settings.json`, `~/.chrono-task-ai/`) are kept, and shared with the `mvn javafx:run` version. Logs: `~/.chrono-task-ai/logs/`. `git` (backup feature) is not bundled: it must be on the `PATH`.

To run a packaged app on a throwaway settings file, pass the property with `JAVA_TOOL_OPTIONS` (the native launcher ignores `JDK_JAVA_OPTIONS`):

```bash
JAVA_TOOL_OPTIONS=-Dchronotaskai.settings.file=/tmp/x.json target/dist/chrono-task-ai/bin/chrono-task-ai
```

### How It Works

`dist` profile in `pom.xml` (one Ant target, the OS is detected at build time):
1. **Runtime**: `jlink` builds a runtime with the JDK modules of `dist.jdk.modules` and the JavaFX modules taken from the platform-specific Maven jars of the build OS, with a class data sharing archive (faster startup). The JavaFX native libraries are moved out of the jars into the runtime (`lib/`, `bin/` on Windows, where the JDK's own copies of the C/C++ runtime DLLs are kept), so nothing is extracted at run time. The optional ffmpeg codec plugins are left out.
2. **Application**: the application jar and the other dependencies go to the launcher module path (`app/mods`), as with `mvn javafx:run` (several dependencies are automatic modules, which `jlink` cannot link). The JNA and pty4j (terminal) native libraries of the build OS are put in `app/native` and loaded from there (no extraction to `~/.cache/JNA` or the temp dir: works with a `noexec` `/tmp`).
3. **Checks**: every JDK module found by `jdeps` must be in `dist.jdk.modules` (else the build fails and lists the missing ones: add them to the pom), the module graph is resolved against the bundled runtime (`java --dry-run`), and the launcher configuration must use `app/mods` as module path.
4. **Packaging**: `jpackage` builds the app-image (launcher with `--enable-preview`, `--enable-native-access` and the native library paths), then the installer from it.

The application version is the pom version without `-SNAPSHOT` (`1.0-SNAPSHOT` -> `1.0.0`). Java debug attributes are stripped from the runtime: JDK and JavaFX frames of stack traces show `Unknown Source`.

### Licenses

Chrono Task AI is licensed under the Apache License, Version 2.0 (`LICENSE`, `NOTICE`). The packages ship:
*   `LICENSE`, `NOTICE` (where to get the source code of the bundled third-party components) and `THIRD-PARTY.txt` (licenses of every bundled dependency, generated by `license-maven-plugin`) in the app directory (`lib/app/` on Linux, `app\` on Windows, `Contents/app/` on macOS), the dependency jars unchanged (with their own notices); the installer shows `LICENSE` (Windows, macOS) or puts it in the package copyright file (Linux);
*   the JDK notices in `lib/runtime/legal/`, plus the JavaFX ones (WebKit, ICU, libxml2, GStreamer, GLib...). The JavaFX Maven jars have none, so the build downloads the JavaFX SDK of the same version once from `download2.gluonhq.com` and copies its `legal/` folder. The archive is cached in `~/.m2/repository/.cache/chrono-task-ai/`. Use `-Ddist.javafx.legal=false` to build offline without them, or `-Ddist.javafx.sdk.url=<url>` to use another location.

The Windows (`.ico`) and macOS (`.icns`) icons in `src/packaging/` are generated from the app PNGs (16 to 1024 px): `python3 tools/make_icons.py`.
