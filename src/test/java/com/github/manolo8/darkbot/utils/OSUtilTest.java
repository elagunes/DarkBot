package com.github.manolo8.darkbot.utils;

import com.github.manolo8.darkbot.config.types.suppliers.BrowserApi;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class OSUtilTest {

    @Test
    public void detectsOperatingSystems() {
        assertEquals(OSUtil.OS.WINDOWS, OSUtil.OS.detect("Windows 11"));
        assertEquals(OSUtil.OS.MACOS, OSUtil.OS.detect("Mac OS X"));
        assertEquals(OSUtil.OS.LINUX, OSUtil.OS.detect("Linux"));
        assertEquals(OSUtil.OS.UNKNOWN, OSUtil.OS.detect("Unknown OS"));
        assertEquals(OSUtil.OS.UNKNOWN, OSUtil.OS.detect(null));
    }

    @Test
    public void detectsArchitecturesFromOsArch() {
        assertEquals(OSUtil.Arch.X64, OSUtil.Arch.detect("x86_64"));
        assertEquals(OSUtil.Arch.X64, OSUtil.Arch.detect("amd64"));
        assertEquals(OSUtil.Arch.ARM64, OSUtil.Arch.detect("aarch64"));
        assertEquals(OSUtil.Arch.ARM64, OSUtil.Arch.detect("arm64"));
        assertEquals(OSUtil.Arch.X86, OSUtil.Arch.detect("x86"));
        assertTrue(OSUtil.Arch.detect("amd64").is64Bit());
        assertTrue(OSUtil.Arch.detect("aarch64").is64Bit());
        assertFalse(OSUtil.Arch.detect("x86").is64Bit());
    }

    @Test
    public void selectsDefaultApiByOperatingSystem() {
        assertEquals(BrowserApi.TANOS_API, OSUtil.defaultApiFor(OSUtil.OS.LINUX));
        assertEquals(BrowserApi.BACKPAGE_ONLY, OSUtil.defaultApiFor(OSUtil.OS.MACOS));
        assertEquals(BrowserApi.KEKKA_PLAYER, OSUtil.defaultApiFor(OSUtil.OS.WINDOWS));
    }

    @Test
    public void usesDylibOnMacOsWithSoFallback() {
        assertEquals("dylib", OSUtil.OS.MACOS.getLibraryExtension());
        assertEquals("so", OSUtil.OS.LINUX.getLibraryExtension());
        assertEquals("dll", OSUtil.OS.WINDOWS.getLibraryExtension());

        List<String> macCandidates = OSUtil.nativeLibraryCandidates("DarkTanos", OSUtil.OS.MACOS, OSUtil.Arch.ARM64);
        assertTrue(macCandidates.contains("DarkTanos-mac-arm64.dylib"));
        assertTrue(macCandidates.contains("DarkTanos.dylib"));
        assertTrue(macCandidates.contains("DarkTanos.so"));
        assertTrue(macCandidates.indexOf("DarkTanos.dylib") < macCandidates.indexOf("DarkTanos.so"));
    }

    @Test
    public void keepsBackwardCompatibleLinuxLibraryNames() {
        List<String> linuxLibs = OSUtil.nativeLibraryCandidates("DarkTanos", OSUtil.OS.LINUX, OSUtil.Arch.X64);
        assertTrue(linuxLibs.contains("DarkTanos.so"));
        assertTrue(linuxLibs.contains("DarkTanos-linux-x64.so"));

        List<String> linuxDeps = OSUtil.nativeDependencyCandidates("libdo_lib.so", OSUtil.OS.LINUX, OSUtil.Arch.X64);
        assertTrue(linuxDeps.contains("libdo_lib.so"));
        assertTrue(linuxDeps.contains("libdo_lib-linux-x64.so"));
        assertEquals("libdo_lib-linux-x64.so", linuxDeps.get(0));
    }
}
