package com.github.manolo8.darkbot.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BackpageInstallTest {

    @TempDir
    Path tempDir;

    @Test
    public void selectsMacAssetAndFallsBackToX64OnArm() {
        List<String> intel = BackpageInstall.assetFileNames(OSUtil.OS.MACOS, OSUtil.Arch.X64);
        assertEquals(List.of("backpage-mac-x64.zip"), intel);

        List<String> appleSilicon = BackpageInstall.assetFileNames(OSUtil.OS.MACOS, OSUtil.Arch.ARM64);
        assertEquals(List.of("backpage-mac-arm64.zip", "backpage-mac-x64.zip"), appleSilicon);

        assertTrue(BackpageInstall.matchesAssetUrl(
                "https://github.com/darkbot-reloaded/DarkBackpage/releases/download/v1.3.4/backpage-mac-x64.zip",
                OSUtil.OS.MACOS, OSUtil.Arch.ARM64));
        assertFalse(BackpageInstall.matchesAssetUrl(
                "https://github.com/darkbot-reloaded/DarkBackpage/releases/download/v1.3.4/backpage-mac-x64.zip.blockmap",
                OSUtil.OS.MACOS, OSUtil.Arch.X64));
        assertEquals(1, BackpageInstall.assetPreference(
                "https://example.test/backpage-mac-x64.zip",
                OSUtil.OS.MACOS, OSUtil.Arch.ARM64));
    }

    @Test
    public void selectsLinuxAndWindowsAssets() {
        assertEquals(List.of("backpage-linux-x64.zip"),
                BackpageInstall.assetFileNames(OSUtil.OS.LINUX, OSUtil.Arch.X64));
        assertEquals(List.of("backpage-win-x64.zip"),
                BackpageInstall.assetFileNames(OSUtil.OS.WINDOWS, OSUtil.Arch.X64));
        assertTrue(BackpageInstall.matchesAssetUrl(
                "https://example.test/backpage-linux-x64.zip",
                OSUtil.OS.LINUX, OSUtil.Arch.X64));
    }

    @Test
    public void resolvesMacAppBundleExecutable() throws IOException {
        Path macBinary = tempDir.resolve("dark_backpage.app/Contents/MacOS/dark_backpage");
        Files.createDirectories(macBinary.getParent());
        Files.writeString(macBinary, "#!/bin/sh\n");

        Path resolved = BackpageInstall.resolveExecutable(tempDir, OSUtil.OS.MACOS);
        assertEquals(macBinary, resolved);
    }

    @Test
    public void resolvesLinuxAndWindowsExecutables() throws IOException {
        Path linuxBinary = tempDir.resolve("dark_backpage");
        Files.writeString(linuxBinary, "elf");
        assertEquals(linuxBinary, BackpageInstall.resolveExecutable(tempDir, OSUtil.OS.LINUX));

        Path windowsBinary = tempDir.resolve("dark_backpage.exe");
        Files.writeString(windowsBinary, "mz");
        assertEquals(windowsBinary, BackpageInstall.resolveExecutable(tempDir, OSUtil.OS.WINDOWS));
    }

    @Test
    public void extractsZipAndRejectsPathTraversal() throws IOException {
        Path zip = tempDir.resolve("backpage.zip");
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zip))) {
            zos.putNextEntry(new ZipEntry("dark_backpage"));
            zos.write("binary".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        Path installDir = tempDir.resolve("install");
        BackpageInstall.extractZip(zip, installDir);
        assertTrue(Files.exists(installDir.resolve("dark_backpage")));

        Path evilZip = tempDir.resolve("evil.zip");
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(evilZip))) {
            zos.putNextEntry(new ZipEntry("../escape.txt"));
            zos.write("nope".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        boolean rejected = false;
        try {
            BackpageInstall.extractZip(evilZip, installDir);
        } catch (IOException expected) {
            rejected = true;
        }
        assertTrue(rejected);
        assertFalse(Files.exists(tempDir.resolve("escape.txt")));
    }
}
