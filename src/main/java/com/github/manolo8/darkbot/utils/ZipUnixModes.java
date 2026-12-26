package com.github.manolo8.darkbot.utils;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads Unix file modes from a zip central directory. Java 11's ZipEntry API
 * does not expose these attributes, but DarkBackpage macOS builds store
 * Electron framework symlinks with mode 0120755.
 */
final class ZipUnixModes {
    private static final int CEN_SIG = 0x02014b50;
    private static final int END_SIG = 0x06054b50;

    private ZipUnixModes() {
    }

    static Map<String, Integer> read(Path zipFile) throws IOException {
        Map<String, Integer> modes = new HashMap<>();
        try (RandomAccessFile raf = new RandomAccessFile(zipFile.toFile(), "r")) {
            long endOffset = findEndOfCentralDirectory(raf);
            if (endOffset < 0) return modes;

            raf.seek(endOffset + 10);
            int entryCount = readUnsignedShort(raf);
            raf.seek(endOffset + 16);
            long centralOffset = readUnsignedInt(raf);

            raf.seek(centralOffset);
            for (int i = 0; i < entryCount; i++) {
                int signature = readInt(raf);
                if (signature != CEN_SIG) break;

                raf.skipBytes(2); // version made by
                raf.skipBytes(2); // version needed
                raf.skipBytes(2); // flags
                raf.skipBytes(2); // method
                raf.skipBytes(2); // time
                raf.skipBytes(2); // date
                raf.skipBytes(4); // crc
                raf.skipBytes(4); // compressed size
                raf.skipBytes(4); // uncompressed size
                int nameLen = readUnsignedShort(raf);
                int extraLen = readUnsignedShort(raf);
                int commentLen = readUnsignedShort(raf);
                raf.skipBytes(2); // disk start
                raf.skipBytes(2); // internal attrs
                long externalAttrs = readUnsignedInt(raf);
                raf.skipBytes(4); // local header offset

                byte[] nameBytes = new byte[nameLen];
                raf.readFully(nameBytes);
                raf.skipBytes(extraLen + commentLen);

                int unixMode = (int) ((externalAttrs >>> 16) & 0xFFFF);
                modes.put(new String(nameBytes, StandardCharsets.UTF_8), unixMode);
            }
        }
        return modes;
    }

    private static long findEndOfCentralDirectory(RandomAccessFile raf) throws IOException {
        long length = raf.length();
        if (length < 22) return -1;

        long maxComment = Math.min(0xFFFF, length - 22);
        for (long i = 0; i <= maxComment; i++) {
            long offset = length - 22 - i;
            raf.seek(offset);
            if (readInt(raf) == END_SIG) return offset;
        }
        return -1;
    }

    private static int readUnsignedShort(RandomAccessFile raf) throws IOException {
        int b0 = raf.readUnsignedByte();
        int b1 = raf.readUnsignedByte();
        return b0 | (b1 << 8);
    }

    private static int readInt(RandomAccessFile raf) throws IOException {
        return Integer.reverseBytes(raf.readInt());
    }

    private static long readUnsignedInt(RandomAccessFile raf) throws IOException {
        return readInt(raf) & 0xFFFFFFFFL;
    }
}
