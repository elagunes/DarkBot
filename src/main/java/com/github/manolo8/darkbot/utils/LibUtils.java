package com.github.manolo8.darkbot.utils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class LibUtils {
    private static Path FLASH_OCX_PATH = null;

    public static void loadLibrary(String library) {
        Path libraryPath = resolveAndDownloadLibrary(library);
        if (libraryPath != null && Files.exists(libraryPath))
            System.load(libraryPath.toString());
        else throw new UnsatisfiedLinkError("Library file does not exists! "
                + getLibraryPath(library) + " (candidates: " + OSUtil.nativeLibraryCandidates(library) + ")");
    }

    public static Path getFlashOcxPath() {
        if (FLASH_OCX_PATH == null) {
            String ocxName = "DarkFlash" + (OSUtil.isWindows7OrLess() ? "-W7" : "") + ".ocx";
            FLASH_OCX_PATH = LibUtils.getSharedLibrary(ocxName);
        }

        return FLASH_OCX_PATH;
    }

    public static Path getSharedLibrary(String library) {
        Path lib = OSUtil.getDataPath("lib", library);
        LibSetup.downloadLib(lib);

        return lib;
    }

    /**
     * Downloads a native dependency that already includes a filename, keeping
     * compatibility with current libs.json entries such as {@code libdo_lib.so}.
     */
    public static Path downloadNativeDependency(String fileName) {
        Path resolved = resolveNativeFile(OSUtil.nativeDependencyCandidates(fileName), true);
        if (resolved != null) return resolved;

        Path fallback = Paths.get("lib", fileName).toAbsolutePath();
        LibSetup.downloadLib(fileName, fallback);
        return fallback;
    }

    /**
     * @param library Filename of library without extension, e.g. "DarkBoatAPI"
     * @return Absolute path of library with extension based on OS
     */
    public static String getLibPath(String library) {
        return getLibraryPath(library).toString();
    }

    public static Path getLibraryPath(String library) {
        Path resolved = resolveNativeFile(OSUtil.nativeLibraryCandidates(library), false);
        if (resolved != null) return resolved;
        return Paths.get("lib", library + getExtension()).toAbsolutePath();
    }

    private static Path resolveAndDownloadLibrary(String library) {
        return resolveNativeFile(OSUtil.nativeLibraryCandidates(library), true);
    }

    private static Path resolveNativeFile(List<String> candidates, boolean downloadMissing) {
        Path firstExisting = null;
        for (String candidate : candidates) {
            Path local = Paths.get("lib", candidate).toAbsolutePath();
            if (Files.exists(local)) {
                firstExisting = local;
                break;
            }
        }
        if (firstExisting != null) return firstExisting;

        if (!downloadMissing) return null;

        for (String candidate : candidates) {
            Path local = Paths.get("lib", candidate).toAbsolutePath();
            LibSetup.downloadLib(candidate, local);
            if (Files.exists(local)) return local;
        }
        return null;
    }

    /**
     * @return Library extension based on OS
     */
    private static String getExtension() {
        return "." + OSUtil.getCurrentOs().getLibraryExtension();
    }
}
