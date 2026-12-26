package com.github.manolo8.darkbot.utils;

import com.github.manolo8.darkbot.config.types.suppliers.BrowserApi;

import eu.darkbot.util.Popups;
import javax.swing.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class ApiErrors {

    public static void displayException(BrowserApi api, Throwable error) {
        String message = getMessage(api);
        message = message == null ? "" : message + "<br><br>";
        Popups.of(
                        "API failed to load",
                        "<html>" + message +
                                "The API you had selected is not able to load.<br>" +
                                "The bot will start on no-operation API, change it in the settings and restart.<br><br>" +
                                "<strong>Exception:</strong><br>" + error.getLocalizedMessage(),
                        JOptionPane.ERROR_MESSAGE)
                .showAsync();
    }

    static String getMessage(BrowserApi api) {
        if (api == null)
            return "You're using a <strong>removed API</strong>, use the recommended API!";
        if (api == BrowserApi.NO_OP_API)
            return "Error loading the no-op api, how did this happen?";
        if (api != OSUtil.getDefaultAPI())
            return "You're using an <strong>unsupported API</strong>, use the recommended API!";

        if (!OSUtil.is64Bit())
            return "The selected API requires a 64-bit JVM, and it seems like you're running "
                    + OSUtil.getOsArchProperty() + ".";

        if (OSUtil.isMacOS())
            return "macOS has no published native game libraries. Use <strong>BACKPAGE_ONLY</strong> "
                    + "for the background client, or run the full bot in the linux/amd64 Docker environment.";

        if (OSUtil.isLinux() && !OSUtil.isX64())
            return "The Linux game API is published for x86_64 only. Detected architecture: <strong>"
                    + OSUtil.getOsArchProperty() + "</strong>.";

        String expectedLibrary = expectedNativeLibrary(api);
        if (expectedLibrary != null && !nativeLibraryPresent(expectedLibrary))
            return "You do not have the required native library in your lib folder: <strong>"
                    + expectedLibrary + "</strong> (" + OSUtil.getCurrentOs() + " "
                    + OSUtil.getOsArchProperty() + ").";

        String path = Paths.get("").toAbsolutePath().toString();
        String change = path.replaceAll("([^\\x00-\\x7F]+)", "<font color='red'><strong>$1</strong></font>");
        if (!path.equals(change))
            return "Your folder has non supported characters in the path, you must remove them:<br>  " + change + "";

        return null;
    }

    static String expectedNativeLibrary(BrowserApi api) {
        if (api == BrowserApi.TANOS_API) return LibUtils.getLibraryPath("DarkTanos").getFileName().toString();
        if (api == BrowserApi.KEKKA_PLAYER) return LibUtils.getLibraryPath("KekkaPlayer").getFileName().toString();
        if (api == BrowserApi.DARK_MEM_API) return LibUtils.getLibraryPath("DarkMemAPI").getFileName().toString();
        return null;
    }

    private static boolean nativeLibraryPresent(String expectedLibrary) {
        Path expected = Paths.get("lib", expectedLibrary);
        if (Files.exists(expected)) return true;

        String base = expectedLibrary;
        int dot = expectedLibrary.lastIndexOf('.');
        if (dot > 0) base = expectedLibrary.substring(0, dot);
        return Files.exists(LibUtils.getLibraryPath(base));
    }

}
