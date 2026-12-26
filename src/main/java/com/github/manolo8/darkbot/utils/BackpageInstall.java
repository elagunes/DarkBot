package com.github.manolo8.darkbot.utils;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Resolves DarkBackpage release assets and installs the downloaded zip,
 * including macOS .app bundles and Unix symlinks used by Electron frameworks.
 */
public final class BackpageInstall {
    public static final String EXECUTABLE_NAME = "dark_backpage";

    private BackpageInstall() {
    }

    public static List<String> assetFileNames() {
        return assetFileNames(OSUtil.getCurrentOs(), OSUtil.getCurrentArch());
    }

    public static List<String> assetFileNames(OSUtil.OS os, OSUtil.Arch arch) {
        List<String> names = new ArrayList<>();
        String osToken = os.getShortName();
        if (osToken == null) return names;

        String archToken = arch.getToken();
        if (archToken != null) {
            names.add("backpage-" + osToken + "-" + archToken + ".zip");
        }

        // Official releases currently publish x64 only. On Apple Silicon the
        // mac-x64 build can run as a separate process under Rosetta 2.
        if (arch != OSUtil.Arch.X64) {
            String fallback = "backpage-" + osToken + "-x64.zip";
            if (!names.contains(fallback)) names.add(fallback);
        }
        return names;
    }

    public static boolean matchesAssetUrl(String downloadUrl) {
        return matchesAssetUrl(downloadUrl, OSUtil.getCurrentOs(), OSUtil.getCurrentArch());
    }

    public static boolean matchesAssetUrl(String downloadUrl, OSUtil.OS os, OSUtil.Arch arch) {
        if (downloadUrl == null) return false;
        String url = downloadUrl.toLowerCase(Locale.ROOT);
        if (!url.endsWith(".zip")) return false;

        for (String candidate : assetFileNames(os, arch)) {
            if (url.endsWith("/" + candidate) || url.endsWith(candidate)) return true;
        }
        return false;
    }

    public static int assetPreference(String downloadUrl) {
        return assetPreference(downloadUrl, OSUtil.getCurrentOs(), OSUtil.getCurrentArch());
    }

    public static int assetPreference(String downloadUrl, OSUtil.OS os, OSUtil.Arch arch) {
        if (downloadUrl == null) return Integer.MAX_VALUE;
        String url = downloadUrl.toLowerCase(Locale.ROOT);
        List<String> names = assetFileNames(os, arch);
        for (int i = 0; i < names.size(); i++) {
            String candidate = names.get(i);
            if (url.endsWith("/" + candidate) || url.endsWith(candidate)) return i;
        }
        return Integer.MAX_VALUE;
    }

    public static Path resolveExecutable(Path installDir) {
        return resolveExecutable(installDir, OSUtil.getCurrentOs());
    }

    public static Path resolveExecutable(Path installDir, OSUtil.OS os) {
        List<Path> candidates = new ArrayList<>();
        if (os == OSUtil.OS.WINDOWS) {
            candidates.add(installDir.resolve(EXECUTABLE_NAME + ".exe"));
            candidates.add(installDir.resolve(EXECUTABLE_NAME));
        } else if (os == OSUtil.OS.MACOS) {
            candidates.add(installDir.resolve(EXECUTABLE_NAME + ".app")
                    .resolve("Contents").resolve("MacOS").resolve(EXECUTABLE_NAME));
            candidates.add(installDir.resolve(EXECUTABLE_NAME));
        } else {
            candidates.add(installDir.resolve(EXECUTABLE_NAME));
            candidates.add(installDir.resolve(EXECUTABLE_NAME + ".app")
                    .resolve("Contents").resolve("MacOS").resolve(EXECUTABLE_NAME));
        }

        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate) || Files.isSymbolicLink(candidate))
                return candidate;
        }
        return candidates.get(0);
    }

    public static void extractZip(Path zipFile, Path installDir) throws IOException {
        Files.createDirectories(installDir);
        Path normalizedRoot = installDir.toAbsolutePath().normalize();
        Map<String, Integer> unixModes = ZipUnixModes.read(zipFile);

        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                Path target = safeResolve(normalizedRoot, entry.getName());
                if (target == null) {
                    throw new IOException("Refusing zip entry outside install dir: " + entry.getName());
                }

                int mode = unixModes.getOrDefault(entry.getName(), 0);
                if (entry.isDirectory() || entry.getName().endsWith("/")) {
                    Files.createDirectories(target);
                    continue;
                }

                Files.createDirectories(target.getParent());
                byte[] data;
                try (InputStream in = zip.getInputStream(entry)) {
                    data = in.readAllBytes();
                }

                if (isUnixSymlink(mode, entry, data)) {
                    Files.deleteIfExists(target);
                    String linkTarget = new String(data, StandardCharsets.UTF_8);
                    Files.createSymbolicLink(target, Path.of(linkTarget));
                    continue;
                }

                try (OutputStream out = Files.newOutputStream(target)) {
                    out.write(data);
                }
                applyUnixMode(target, mode);
            }
        }

        Path executable = resolveExecutable(installDir);
        if (Files.exists(executable) && !OSUtil.isWindows()) {
            executable.toFile().setExecutable(true, false);
        }
        markMacBundleExecutables(installDir);
    }

    public static void extractZip(InputStream zipStream, Path installDir) throws IOException {
        Path tempZip = Files.createTempFile("dark-backpage-", ".zip");
        try {
            Files.copy(zipStream, tempZip, StandardCopyOption.REPLACE_EXISTING);
            extractZip(tempZip, installDir);
        } finally {
            Files.deleteIfExists(tempZip);
        }
    }

    private static Path safeResolve(Path root, String entryName) {
        Path target = root.resolve(entryName).normalize();
        return target.startsWith(root) ? target : null;
    }

    private static boolean isUnixSymlink(int mode, ZipEntry entry, byte[] data) {
        if ((mode & 0170000) == 0120000) return true;
        if (data.length == 0 || data.length > 512) return false;
        if (!OSUtil.isMacOS() && !OSUtil.isLinux()) return false;

        String name = entry.getName();
        if (!(name.contains(".framework/") || name.contains(".app/"))) return false;

        String content = new String(data, StandardCharsets.UTF_8);
        return !content.contains("\0") && !content.contains("\n")
                && (content.equals("A") || content.startsWith("Versions/"));
    }

    private static void applyUnixMode(Path target, int mode) throws IOException {
        if (OSUtil.isWindows()) return;

        String fileName = target.getFileName().toString();
        boolean executable = fileName.equals(EXECUTABLE_NAME)
                || fileName.equals("chrome-sandbox")
                || fileName.startsWith(EXECUTABLE_NAME)
                || fileName.endsWith(".dylib")
                || fileName.endsWith(".so")
                || target.toString().contains("/MacOS/")
                || target.toString().contains("/Helpers/");

        if ((mode & 0111) != 0) executable = true;
        if (executable) target.toFile().setExecutable(true, false);
        target.toFile().setReadable(true, false);
    }

    private static void markMacBundleExecutables(Path installDir) throws IOException {
        if (!OSUtil.isMacOS() || !Files.isDirectory(installDir)) return;

        Path macOsDir = installDir.resolve(EXECUTABLE_NAME + ".app").resolve("Contents").resolve("MacOS");
        if (Files.isDirectory(macOsDir)) {
            try (var stream = Files.list(macOsDir)) {
                stream.filter(Files::isRegularFile).forEach(path -> path.toFile().setExecutable(true, false));
            }
        }
    }
}
