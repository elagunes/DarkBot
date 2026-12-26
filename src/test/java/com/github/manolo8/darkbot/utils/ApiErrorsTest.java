package com.github.manolo8.darkbot.utils;

import com.github.manolo8.darkbot.config.types.suppliers.BrowserApi;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ApiErrorsTest {

    @Test
    public void namesNativeLibraryFromCurrentOs() {
        String tanos = ApiErrors.expectedNativeLibrary(BrowserApi.TANOS_API);
        String kekka = ApiErrors.expectedNativeLibrary(BrowserApi.KEKKA_PLAYER);

        if (OSUtil.isLinux()) {
            assertTrue(tanos.startsWith("DarkTanos"));
            assertTrue(tanos.endsWith(".so"));
        } else if (OSUtil.isWindows()) {
            assertTrue(kekka.endsWith(".dll"));
        } else if (OSUtil.isMacOS()) {
            assertTrue(tanos.endsWith(".dylib") || tanos.endsWith(".so"));
        }
    }

    @Test
    public void reportsUnsupportedApiAgainstPlatformDefault() {
        BrowserApi other = OSUtil.getDefaultAPI() == BrowserApi.TANOS_API
                ? BrowserApi.KEKKA_PLAYER
                : BrowserApi.TANOS_API;
        String message = ApiErrors.getMessage(other);
        assertTrue(message.contains("unsupported API"));
    }

    @Test
    public void defaultApiMatchesOperatingSystem() {
        assertEquals(OSUtil.defaultApiFor(OSUtil.getCurrentOs()), OSUtil.getDefaultAPI());
    }
}
