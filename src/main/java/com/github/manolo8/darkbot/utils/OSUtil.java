package com.github.manolo8.darkbot.utils;

import com.github.manolo8.darkbot.config.types.suppliers.BrowserApi;
import org.intellij.lang.annotations.Language;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Pattern;

public class OSUtil {
    private static final OS CURRENT_OS = OS.detect(System.getProperty("os.name"));
    private static final Arch CURRENT_ARCH = Arch.detect(System.getProperty("os.arch"));

    public static OS getCurrentOs() {
        return CURRENT_OS;
    }

    public static Arch getCurrentArch() {
        return CURRENT_ARCH;
    }

    public static Path getDataPath() {
        return getCurrentOs().getBotDataPath();
    }

    public static Path getDataPath(String first, String... more) {
        return getDataPath().resolve(Paths.get(first, more));
    }

    public static BrowserApi getDefaultAPI() {
        return defaultApiFor(getCurrentOs());
    }

    public static BrowserApi defaultApiFor(OS os) {
        if (os == OS.LINUX) return BrowserApi.TANOS_API;
        if (os == OS.MACOS) return BrowserApi.BACKPAGE_ONLY;
        return BrowserApi.KEKKA_PLAYER;
    }

    public static boolean isWindows() {
        return getCurrentOs() == OS.WINDOWS;
    }

    public static boolean isLinux() {
        return getCurrentOs() == OS.LINUX;
    }

    public static boolean isMacOS() {
        return getCurrentOs() == OS.MACOS;
    }

    public static boolean isArm64() {
        return getCurrentArch() == Arch.ARM64;
    }

    public static boolean isX64() {
        return getCurrentArch() == Arch.X64;
    }

    public static boolean is64Bit() {
        return getCurrentArch().is64Bit();
    }

    public static String getOsArchProperty() {
        String arch = System.getProperty("os.arch");
        return arch == null || arch.isEmpty() ? "unknown" : arch;
    }

    /**
     * JNI libraries must match the JVM architecture. Rosetta can run a separate
     * x64 process, but it cannot load an x64 .dylib into an arm64 JVM.
     */
    public static boolean canLoadNativeGameLibraries() {
        if (isMacOS()) return false;
        if (isLinux()) return isX64();
        if (isWindows()) return isX64();
        return false;
    }

    public static void logPlatformSupport() {
        System.out.println("DarkBot platform: " + getCurrentOs() + " " + getCurrentArch()
                + " (os.arch=" + getOsArchProperty() + ")");

        if (isMacOS()) {
            System.out.println("macOS has no published native game libraries "
                    + "(DarkTanos/KekkaPlayer). Default API: BACKPAGE_ONLY.");
            if (isArm64()) {
                System.out.println("Apple Silicon: DarkBackpage mac-x64 can run under Rosetta 2. "
                        + "For the full bot (DarkTanos + libdo_lib) use the linux/amd64 Docker environment.");
            }
        } else if (isLinux() && !isX64()) {
            System.out.println("Linux " + getOsArchProperty()
                    + ": DarkTanos.so and libdo_lib.so are published for x86_64 only. "
                    + "Use BACKPAGE_ONLY natively, or the linux/amd64 Docker environment.");
        }
    }

    public static List<String> nativeLibraryCandidates(String libraryBaseName) {
        return nativeLibraryCandidates(libraryBaseName, getCurrentOs(), getCurrentArch());
    }

    public static List<String> nativeLibraryCandidates(String libraryBaseName, OS os, Arch arch) {
        List<String> names = new ArrayList<>();
        String osToken = os.getShortName();
        String archToken = arch.getToken();

        for (String extension : os.getLibraryExtensions()) {
            if (osToken != null && archToken != null) {
                addUnique(names, libraryBaseName + "-" + osToken + "-" + archToken + "." + extension);
            }
            if (osToken != null) {
                addUnique(names, libraryBaseName + "-" + osToken + "." + extension);
            }
            if (archToken != null) {
                addUnique(names, libraryBaseName + "-" + archToken + "." + extension);
            }
            addUnique(names, libraryBaseName + "." + extension);
        }
        return names;
    }

    public static List<String> nativeDependencyCandidates(String fileName) {
        return nativeDependencyCandidates(fileName, getCurrentOs(), getCurrentArch());
    }

    public static List<String> nativeDependencyCandidates(String fileName, OS os, Arch arch) {
        List<String> names = new ArrayList<>();
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        String originalExt = dot > 0 ? fileName.substring(dot + 1) : os.getLibraryExtension();

        String osToken = os.getShortName();
        String archToken = arch.getToken();
        for (String extension : os.getLibraryExtensions()) {
            if (osToken != null && archToken != null) {
                addUnique(names, base + "-" + osToken + "-" + archToken + "." + extension);
            }
        }
        addUnique(names, fileName);
        if (originalExt != null) {
            addUnique(names, base + "." + originalExt);
        }
        for (String extension : os.getLibraryExtensions()) {
            addUnique(names, base + "." + extension);
        }
        return names;
    }

    private static void addUnique(List<String> names, String value) {
        if (value != null && !value.isEmpty() && !names.contains(value)) names.add(value);
    }

    // assume that on failure is not a Windows 7
    public static boolean isWindows7OrLess() {
        if (getCurrentOs() != OS.WINDOWS) return false;

        String osVersion = System.getProperty("os.version");
        if (osVersion == null || osVersion.isEmpty()) return false;

        try {
            double version = Double.parseDouble(osVersion);
            return version <= 6.1; // Windows 7 version
        } catch (NumberFormatException e) {
            System.err.println("Unable to parse os version! " + osVersion);
            return false;
        }
    }

    public enum Arch {
        X64("x64", true),
        ARM64("arm64", true),
        X86("x86", false),
        ARM32("arm", false),
        UNKNOWN("unknown", false);

        private final String token;
        private final boolean sixtyFourBit;

        Arch(String token, boolean sixtyFourBit) {
            this.token = token;
            this.sixtyFourBit = sixtyFourBit;
        }

        public String getToken() {
            return this == UNKNOWN ? null : token;
        }

        public boolean is64Bit() {
            return sixtyFourBit;
        }

        public static Arch detect(String osArch) {
            if (osArch == null || osArch.isEmpty()) return UNKNOWN;
            String normalized = osArch.toLowerCase(Locale.ROOT).replace('-', '_');
            if (normalized.equals("x86_64") || normalized.equals("amd64") || normalized.equals("x64"))
                return X64;
            if (normalized.equals("aarch64") || normalized.equals("arm64"))
                return ARM64;
            if (normalized.equals("x86") || normalized.equals("i386") || normalized.equals("i486")
                    || normalized.equals("i586") || normalized.equals("i686"))
                return X86;
            if (normalized.startsWith("arm"))
                return ARM32;
            return UNKNOWN;
        }
    }

    public enum OS {
        WINDOWS("win", "win", new String[]{"dll"}, () -> Paths.get(System.getenv("APPDATA"))),
        MACOS("mac", "mac", new String[]{"dylib", "so"}, () -> Paths.get(System.getProperty("user.home"), "Library", "Application Support")),
        LINUX("nix|nux|aix", "linux", new String[]{"so"}, () -> Paths.get(System.getProperty("user.home"), ".local", "share")),
        //SOLARIS("sunos"),
        UNKNOWN(null, null, new String[]{"so"}, () -> Paths.get("cache")); //store data in (current folder -> cache)

        private final String pattern;
        private final String simpleName;
        private final String[] libExtensions;
        private final Supplier<Path> appDataPathSupplier;

        OS(@Language("RegExp") String pattern, String simpleName, String[] libExtensions, Supplier<Path> appDataPathSupplier) {
            this.pattern = pattern;
            this.simpleName = simpleName;
            this.libExtensions = libExtensions;
            this.appDataPathSupplier = appDataPathSupplier;
        }

        public static OS detect(String osName) {
            if (osName == null || osName.isEmpty()) {
                System.out.println("Unknown OS! " + osName);
                return UNKNOWN;
            }

            String normalized = osName.toLowerCase(Locale.ROOT);
            for (OS os : values()) {
                if (os.pattern != null && Pattern.compile(os.pattern).matcher(normalized).find())
                    return os;
            }

            System.out.println("Unknown OS! " + osName);
            return UNKNOWN;
        }

        private static OS getCurrent() {
            return detect(System.getProperty("os.name"));
        }

        public Path getBotDataPath() {
            Path base = appDataPathSupplier.get();
            if (base == null) base = Paths.get("cache");
            return base.resolve("DarkBot");
        }

        public String getLibraryExtension() {
            return libExtensions[0];
        }

        public String[] getLibraryExtensions() {
            return libExtensions.clone();
        }

        public String getShortName() {
            return simpleName;
        }
    }
}
