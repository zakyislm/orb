package com.orb.core.utils;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

/**
 * Anggota 1: utilitas pendaftaran autostart Windows dan elevasi hak Administrator.
 *
 * - Mode standar: menggunakan HKCU\Software\Microsoft\Windows\CurrentVersion\Run.
 * - Mode auto-admin: menggunakan Windows Task Scheduler (ONLOGON + /RL HIGHEST)
 *   agar Orb dapat berjalan otomatis sebagai Administrator saat Windows menyala
 *   tanpa muncul dialog UAC berulang kali.
 */
public final class WindowsStartupHelper {
    private static final String RUN_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run";
    private static final String VALUE_NAME = "Orb";
    private static final String TASK_NAME = "OrbAutoStart";

    private WindowsStartupHelper() {
    }

    public static boolean isWindows() {
        String os = System.getProperty("os.name", "");
        return os.toLowerCase().contains("win");
    }

    public static boolean isRunningAsAdmin() {
        if (!isWindows()) {
            return false;
        }
        try {
            Process proc = new ProcessBuilder("net", "session")
                    .redirectErrorStream(true)
                    .start();
            return proc.waitFor() == 0;
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return false;
        }
    }

    public static boolean isAdminTaskRegistered() {
        if (!isWindows()) {
            return false;
        }
        try {
            Process proc = new ProcessBuilder("schtasks", "/Query", "/TN", TASK_NAME)
                    .redirectErrorStream(true)
                    .start();
            return proc.waitFor() == 0;
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return false;
        }
    }

    public static boolean isRegistryRunRegistered() {
        if (!isWindows()) {
            return false;
        }
        try {
            Process proc = new ProcessBuilder("reg", "query", RUN_KEY, "/v", VALUE_NAME)
                    .redirectErrorStream(true)
                    .start();
            return proc.waitFor() == 0;
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return false;
        }
    }

    public static boolean isRegistered() {
        return isAdminTaskRegistered() || isRegistryRunRegistered();
    }

    public static void configureStartup(boolean startWithWindows, boolean runAsAdmin) {
        if (!isWindows()) {
            return;
        }
        if (!startWithWindows) {
            deleteRegistryRun();
            if (isAdminTaskRegistered()) {
                deleteAdminTask();
            }
            return;
        }

        String launchCommand = resolveLaunchCommand();
        if (launchCommand == null || launchCommand.isBlank()) {
            return;
        }

        if (runAsAdmin) {
            deleteRegistryRun();
            createAdminTask(launchCommand);
        } else {
            if (isAdminTaskRegistered()) {
                deleteAdminTask();
            }
            addRegistryRun(launchCommand);
        }
    }

    /**
     * Memulai ulang Orb.exe dengan hak Administrator (UAC) jika saat ini berjalan
     * sebagai pengguna standar dan pengguna menyalakan opsi Run as administrator.
     */
    public static boolean relaunchAsAdminIfInstalled() {
        if (!isWindows() || isRunningAsAdmin()) {
            return false;
        }
        Path exe = resolveInstalledExe();
        if (exe == null) {
            return false;
        }
        try {
            String escaped = exe.toAbsolutePath().toString().replace("'", "''");
            new ProcessBuilder(
                    "powershell.exe", "-NoProfile", "-WindowStyle", "Hidden", "-Command",
                    "Start-Process -FilePath '" + escaped + "' -Verb RunAs"
            ).start();
            return true;
        } catch (IOException ex) {
            System.err.println("[Startup] Failed to relaunch Orb as administrator: " + ex.getMessage());
            return false;
        }
    }

    private static void addRegistryRun(String launchCommand) {
        runQuietly("reg", "add", RUN_KEY, "/v", VALUE_NAME, "/t", "REG_SZ", "/d", launchCommand, "/f");
    }

    private static void deleteRegistryRun() {
        runQuietly("reg", "delete", RUN_KEY, "/v", VALUE_NAME, "/f");
    }

    private static void createAdminTask(String launchCommand) {
        if (isRunningAsAdmin()) {
            runQuietly(
                    "schtasks", "/Create", "/F",
                    "/SC", "ONLOGON",
                    "/RL", "HIGHEST",
                    "/TN", TASK_NAME,
                    "/TR", launchCommand
            );
            return;
        }
        // Jika belum elevated, minta 1x izin UAC Windows untuk mendaftarkan Scheduled Task HIGHEST
        String escapedCmd = launchCommand.replace("'", "''").replace("\"", "`\"");
        String ps = "Start-Process -FilePath 'schtasks.exe' -Verb RunAs -WindowStyle Hidden -Wait "
                + "-ArgumentList '/Create /F /SC ONLOGON /RL HIGHEST /TN \"" + TASK_NAME + "\" /TR \"" + escapedCmd + "\"'";
        runQuietly("powershell.exe", "-NoProfile", "-WindowStyle", "Hidden", "-Command", ps);
    }

    private static void deleteAdminTask() {
        if (isRunningAsAdmin()) {
            runQuietly("schtasks", "/Delete", "/TN", TASK_NAME, "/F");
            return;
        }
        String ps = "Start-Process -FilePath 'schtasks.exe' -Verb RunAs -WindowStyle Hidden -Wait "
                + "-ArgumentList '/Delete /TN \"" + TASK_NAME + "\" /F'";
        runQuietly("powershell.exe", "-NoProfile", "-WindowStyle", "Hidden", "-Command", ps);
    }

    private static void runQuietly(String... command) {
        try {
            Process proc = new ProcessBuilder(command).redirectErrorStream(true).start();
            proc.getInputStream().readAllBytes();
            proc.waitFor();
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            System.err.println("[Startup] Command failed (" + String.join(" ", command) + "): " + ex.getMessage());
        }
    }

    private static Path resolveInstalledExe() {
        String jpackageApp = System.getProperty("jpackage.app-path");
        if (jpackageApp != null && !jpackageApp.isBlank()) {
            Path exe = Paths.get(jpackageApp.trim());
            if (Files.exists(exe)) {
                return exe;
            }
        }
        Optional<String> cmd = ProcessHandle.current().info().command();
        if (cmd.isPresent() && cmd.get().toLowerCase().endsWith("orb.exe")) {
            Path exe = Paths.get(cmd.get());
            if (Files.exists(exe)) {
                return exe;
            }
        }
        return null;
    }

    private static String resolveLaunchCommand() {
        Path exe = resolveInstalledExe();
        if (exe != null) {
            return "\"" + exe.toAbsolutePath() + "\"";
        }
        try {
            Path codeSource = Paths.get(WindowsStartupHelper.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            if (Files.isRegularFile(codeSource) && codeSource.toString().toLowerCase().endsWith(".jar")) {
                Path javaw = Paths.get(System.getProperty("java.home"), "bin", "javaw.exe");
                String javaBin = Files.exists(javaw) ? javaw.toAbsolutePath().toString() : "javaw";
                return "\"" + javaBin + "\" -jar \"" + codeSource.toAbsolutePath() + "\"";
            }
        } catch (URISyntaxException | SecurityException ex) {
            System.err.println("[Startup] Unable to resolve JAR path: " + ex.getMessage());
        }
        Path customExe = Paths.get("C:\\Applications\\Orb\\Orb.exe");
        if (Files.exists(customExe)) {
            return "\"" + customExe.toAbsolutePath() + "\"";
        }
        String localAppData = System.getenv("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            Path installedExe = Paths.get(localAppData, "Programs", "Orb", "Orb.exe");
            if (Files.exists(installedExe)) {
                return "\"" + installedExe.toAbsolutePath() + "\"";
            }
        }
        return null;
    }
}
