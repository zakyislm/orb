package com.orb.ui.components;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Window;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

/**
 * Anggota 1: helper dialog pemilih file, Save As, dan folder modern bawaan Windows 11.
 *
 * Menggunakan Windows 11 Explorer dialog (bukan legacy java.awt.FileDialog bergaya Windows 7)
 * dan menurunkan alwaysOnTop modal Orb sementara agar dialog selalu tampil di depan.
 */
public final class NativeFilePicker {
    private NativeFilePicker() {
    }

    public static List<File> pickFiles(Component parent, String title, boolean multiSelect) {
        Window owner = parent != null ? SwingUtilities.getWindowAncestor(parent) : null;
        boolean prevTop = temporarilyLowerTop(owner);
        try {
            String safeTitle = escapePs(title, "Select Files");
            String script = "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
                    + "Add-Type -AssemblyName System.Windows.Forms; "
                    + "[System.Windows.Forms.Application]::EnableVisualStyles(); "
                    + "$owner = New-Object System.Windows.Forms.Form; $owner.TopMost = $true; "
                    + "$d = New-Object System.Windows.Forms.OpenFileDialog; "
                    + "$d.AutoUpgradeEnabled = $true; "
                    + "$d.Title = '" + safeTitle + "'; "
                    + "$d.Multiselect = " + (multiSelect ? "$true" : "$false") + "; "
                    + "$d.Filter = 'All Files (*.*)|*.*'; "
                    + "if ($d.ShowDialog($owner) -eq [System.Windows.Forms.DialogResult]::OK) { "
                    + "  $d.FileNames | ForEach-Object { Write-Output $_ } "
                    + "}; $owner.Dispose()";

            String stdout = runPowerShell(script);
            if (!stdout.isEmpty()) {
                List<File> result = new ArrayList<>();
                for (String line : stdout.split("\\R")) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty()) {
                        File f = new File(trimmed);
                        if (f.exists()) {
                            result.add(f);
                        }
                    }
                }
                if (!result.isEmpty()) {
                    return result;
                }
            }
            return Collections.emptyList();
        } catch (Exception ex) {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle(title);
            chooser.setMultiSelectionEnabled(multiSelect);
            if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
                if (multiSelect) {
                    File[] files = chooser.getSelectedFiles();
                    return files != null ? Arrays.asList(files) : Collections.emptyList();
                }
                File f = chooser.getSelectedFile();
                return f != null ? List.of(f) : Collections.emptyList();
            }
            return Collections.emptyList();
        } finally {
            restoreTop(owner, prevTop);
        }
    }

    public static File saveFile(Component parent, String title, String suggestedName) {
        return saveFile(parent, title, null, suggestedName, "All Files (*.*)|*.*", null);
    }

    public static File saveFile(
            Component parent,
            String title,
            Path initialDirectory,
            String suggestedName,
            String filter,
            String defaultExt
    ) {
        Window owner = parent != null ? SwingUtilities.getWindowAncestor(parent) : null;
        boolean prevTop = temporarilyLowerTop(owner);
        try {
            String safeTitle = escapePs(title, "Save As");
            String safeFile = escapePs(suggestedName, "");
            String safeFilter = escapePs(filter, "All Files (*.*)|*.*");
            String safeExt = escapePs(defaultExt, "");
            String safeDir = "";
            if (initialDirectory != null) {
                File dir = initialDirectory.toFile();
                if (dir.isDirectory()) {
                    safeDir = escapePs(dir.getAbsolutePath(), "");
                }
            }

            String script = "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
                    + "Add-Type -AssemblyName System.Windows.Forms; "
                    + "[System.Windows.Forms.Application]::EnableVisualStyles(); "
                    + "$owner = New-Object System.Windows.Forms.Form; $owner.TopMost = $true; "
                    + "$d = New-Object System.Windows.Forms.SaveFileDialog; "
                    + "$d.AutoUpgradeEnabled = $true; "
                    + "$d.OverwritePrompt = $true; "
                    + "$d.AddExtension = $true; "
                    + "$d.Title = '" + safeTitle + "'; "
                    + "$d.Filter = '" + safeFilter + "'; "
                    + (safeExt.isEmpty() ? "" : "$d.DefaultExt = '" + safeExt + "'; ")
                    + (safeDir.isEmpty() ? "" : "$d.InitialDirectory = '" + safeDir + "'; ")
                    + (safeFile.isEmpty() ? "" : "$d.FileName = '" + safeFile + "'; ")
                    + "if ($d.ShowDialog($owner) -eq [System.Windows.Forms.DialogResult]::OK) { "
                    + "  Write-Output $d.FileName "
                    + "}; $owner.Dispose()";

            String stdout = runPowerShell(script);
            if (!stdout.isEmpty()) {
                return new File(stdout);
            }
            return null;
        } catch (Exception ex) {
            JFileChooser chooser = initialDirectory != null
                    ? new JFileChooser(initialDirectory.toFile())
                    : new JFileChooser();
            chooser.setDialogTitle(title);
            if (suggestedName != null && !suggestedName.isBlank()) {
                chooser.setSelectedFile(new File(
                        initialDirectory != null ? initialDirectory.toFile() : chooser.getCurrentDirectory(),
                        suggestedName));
            }
            if (chooser.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION) {
                return chooser.getSelectedFile();
            }
            return null;
        } finally {
            restoreTop(owner, prevTop);
        }
    }

    public static File pickFolder(Component parent, String currentPath) {
        return pickFolder(parent, "Select Screenshot Folder", currentPath);
    }

    public static File pickFolder(Component parent, String title, String currentPath) {
        Window owner = parent != null ? SwingUtilities.getWindowAncestor(parent) : null;
        boolean prevTop = temporarilyLowerTop(owner);
        try {
            String safeInitial = "";
            if (currentPath != null && !currentPath.isBlank()) {
                File dir = new File(currentPath.trim());
                if (dir.isDirectory()) {
                    safeInitial = escapePs(dir.getAbsolutePath(), "");
                }
            }
            String safeTitle = escapePs(title, "Select Folder");

            String script = "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
                    + "Add-Type -AssemblyName System.Windows.Forms; "
                    + "[System.Windows.Forms.Application]::EnableVisualStyles(); "
                    + "$owner = New-Object System.Windows.Forms.Form; $owner.TopMost = $true; "
                    + "$d = New-Object System.Windows.Forms.OpenFileDialog; "
                    + "$d.AutoUpgradeEnabled = $true; "
                    + "$d.Title = '" + safeTitle + "'; "
                    + "$d.ValidateNames = $false; "
                    + "$d.CheckFileExists = $false; "
                    + "$d.CheckPathExists = $true; "
                    + "$d.FileName = 'Select Folder'; "
                    + (safeInitial.isEmpty() ? "" : "$d.InitialDirectory = '" + safeInitial + "'; ")
                    + "if ($d.ShowDialog($owner) -eq [System.Windows.Forms.DialogResult]::OK) { "
                    + "  [System.IO.Path]::GetDirectoryName($d.FileName) "
                    + "}; $owner.Dispose()";

            String stdout = runPowerShell(script);
            if (!stdout.isEmpty()) {
                File chosen = new File(stdout);
                if (chosen.isDirectory()) {
                    return chosen;
                }
            }
            return null;
        } catch (Exception ex) {
            JFileChooser chooser = new JFileChooser(currentPath);
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
                return chooser.getSelectedFile();
            }
            return null;
        } finally {
            restoreTop(owner, prevTop);
        }
    }

    private static final String DPI_AWARE_PRELUDE =
            "try { "
            + "Add-Type -TypeDefinition 'using System; using System.Runtime.InteropServices; "
            + "public static class OrbDpi { "
            + "[DllImport(\"user32.dll\")] public static extern bool SetProcessDpiAwarenessContext(IntPtr value); "
            + "[DllImport(\"user32.dll\")] public static extern bool SetProcessDPIAware(); "
            + "}'; "
            + "if (-not [OrbDpi]::SetProcessDpiAwarenessContext([IntPtr](-4))) { [OrbDpi]::SetProcessDPIAware() | Out-Null } "
            + "} catch {}; ";

    private static String runPowerShell(String script) throws Exception {
        String fullScript = DPI_AWARE_PRELUDE + script;
        String encoded = Base64.getEncoder().encodeToString(fullScript.getBytes(StandardCharsets.UTF_16LE));
        Process proc = new ProcessBuilder("powershell.exe", "-NoProfile", "-STA", "-EncodedCommand", encoded)
                .redirectErrorStream(false)
                .start();
        String stdout = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        int exit = proc.waitFor();
        return exit == 0 ? stdout : "";
    }

    private static String escapePs(String value, String fallback) {
        String raw = (value == null || value.isBlank()) ? fallback : value.trim();
        return raw.replace("'", "''");
    }

    private static boolean temporarilyLowerTop(Window owner) {
        if (owner == null) {
            return false;
        }
        boolean wasTop = owner.isAlwaysOnTop();
        if (wasTop) {
            owner.setAlwaysOnTop(false);
        }
        return wasTop;
    }

    private static void restoreTop(Window owner, boolean wasTop) {
        if (owner != null) {
            if (wasTop) {
                owner.setAlwaysOnTop(true);
            }
            owner.toFront();
        }
    }
}
