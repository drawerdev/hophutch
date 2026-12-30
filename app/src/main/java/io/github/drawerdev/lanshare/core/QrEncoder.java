// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

/**
 * Self-contained ISO/IEC 18004 compliant QR Code encoder for Byte mode (ECC Level M, Versions 1..10).
 * Requires zero external runtime dependencies. Compatible with Android API 9+.
 */
public final class QrEncoder {

    /**
     * Matrix representing a generated QR code.
     */
    public static final class QrMatrix {
        private final int size;
        private final boolean[][] modules;

        public QrMatrix(int size, boolean[][] modules) {
            this.size = size;
            this.modules = modules;
        }

        public int getSize() {
            return size;
        }

        public boolean get(int x, int y) {
            if (x < 0 || x >= size || y < 0 || y >= size) {
                return false;
            }
            return modules[y][x];
        }

        public boolean isDark(int x, int y) {
            return get(x, y);
        }

        public boolean[][] toArray() {
            boolean[][] copy = new boolean[size][size];
            for (int y = 0; y < size; y++) {
                System.arraycopy(modules[y], 0, copy[y], 0, size);
            }
            return copy;
        }
    }

    private static final int MODE_BYTE = 0x4; // 0100b
    private static final int ECC_LEVEL_M = 0;  // Level M format indicator: 00b

    // Version definitions for Level M (Versions 1 to 10)
    // Structure: {totalCodewords, dataCodewords, ecCodewordsPerBlock, group1Blocks, group1Data, group2Blocks, group2Data, remainderBits}
    private static final int[][] VERSION_INFO = new int[][]{
            // V1: 21x21
            {26, 16, 10, 1, 16, 0, 0, 0},
            // V2: 25x25
            {44, 28, 16, 1, 28, 0, 0, 7},
            // V3: 29x29
            {70, 44, 26, 1, 44, 0, 0, 7},
            // V4: 33x33
            {100, 64, 18, 2, 32, 0, 0, 7},
            // V5: 37x37
            {134, 86, 24, 2, 43, 0, 0, 7},
            // V6: 41x41
            {172, 108, 16, 4, 27, 0, 0, 7},
            // V7: 45x45
            {196, 124, 18, 4, 31, 0, 0, 0},
            // V8: 49x49
            {242, 154, 22, 2, 38, 2, 39, 0},
            // V9: 53x53
            {292, 182, 22, 3, 36, 2, 37, 0},
            // V10: 57x57
            {346, 216, 26, 4, 43, 1, 44, 0}
    };

    // Alignment pattern center coordinates for Versions 1..10
    private static final int[][] ALIGNMENT_PATTERN_COORDS = new int[][]{
            {},                 // V1 (none)
            {6, 18},            // V2
            {6, 22},            // V3
            {6, 26},            // V4
            {6, 30},            // V5
            {6, 34},            // V6
            {6, 22, 38},        // V7
            {6, 24, 42},        // V8
            {6, 26, 46},        // V9
            {6, 28, 50}         // V10
    };

    // 18-bit BCH version information for Versions 7..10
    private static final int[] VERSION_BCH = new int[]{
            0x07C94, // V7
            0x085BC, // V8
            0x09A99, // V9
            0x0A4D3  // V10
    };

    // GF(256) tables with primitive polynomial 0x11D (x^8 + x^4 + x^3 + x^2 + 1)
    private static final int[] EXP = new int[512];
    private static final int[] LOG = new int[256];

    static {
        int val = 1;
        for (int i = 0; i < 255; i++) {
            EXP[i] = val;
            EXP[i + 255] = val;
            LOG[val] = i;
            val <<= 1;
            if ((val & 0x100) != 0) {
                val ^= 0x11D;
            }
        }
    }

    private QrEncoder() {
    }

    /**
     * Encodes a string into a QR code boolean 2D array [row][col] (true=dark, false=light).
     * Automatically picks the smallest version (1..10) at ECC Level M.
     *
     * @param text input text
     * @return 2D boolean array representing the QR code matrix
     */
    public static boolean[][] encode(String text) {
        return encodeToMatrix(text).toArray();
    }

    /**
     * Encodes a string into a QrMatrix.
     *
     * @param text input text
     * @return QrMatrix
     */
    public static QrMatrix encodeToMatrix(String text) {
        byte[] data = Utf8.encode(text);
        int version = selectVersion(data.length);
        return encodeInternal(data, version);
    }

    /**
     * Encodes raw UTF-8 bytes into a QrMatrix with a specific version (1..10).
     *
     * @param data    input payload bytes
     * @param version QR version (1..10)
     * @return QrMatrix
     */
    public static QrMatrix encodeToMatrix(byte[] data, int version) {
        if (data == null) {
            data = new byte[0];
        }
        if (version < 1 || version > 10) {
            throw new IllegalArgumentException("Version must be 1..10: " + version);
        }
        return encodeInternal(data, version);
    }

    private static int selectVersion(int byteLength) {
        for (int v = 1; v <= 10; v++) {
            int charCountBits = (v < 10) ? 8 : 16;
            int capacityBytes = (VERSION_INFO[v - 1][1] * 8 - 4 - charCountBits) / 8;
            if (byteLength <= capacityBytes) {
                return v;
            }
        }
        throw new IllegalArgumentException("Data too long (" + byteLength + " bytes) for QR Code Version 1..10 Level M");
    }

    private static QrMatrix encodeInternal(byte[] data, int version) {
        int[] vInfo = VERSION_INFO[version - 1];
        int totalCodewords = vInfo[0];
        int dataCodewords = vInfo[1];
        int ecCodewordsPerBlock = vInfo[2];
        int g1Blocks = vInfo[3];
        int g1Data = vInfo[4];
        int g2Blocks = vInfo[5];
        int g2Data = vInfo[6];
        int remainderBits = vInfo[7];

        // 1. Bitstream encoding (Byte mode)
        int charCountBits = (version < 10) ? 8 : 16;
        BitBuffer buffer = new BitBuffer();
        buffer.appendBits(MODE_BYTE, 4);
        buffer.appendBits(data.length, charCountBits);
        for (int i = 0; i < data.length; i++) {
            buffer.appendBits(data[i] & 0xFF, 8);
        }

        // Terminator (up to 4 zero bits)
        int totalDataBits = dataCodewords * 8;
        int terminatorBits = Math.min(4, totalDataBits - buffer.getBitLength());
        if (terminatorBits > 0) {
            buffer.appendBits(0, terminatorBits);
        }

        // Byte alignment padding
        int padToByte = (8 - (buffer.getBitLength() % 8)) % 8;
        if (padToByte > 0) {
            buffer.appendBits(0, padToByte);
        }

        // Pad bytes (0xEC, 0x11 alternating)
        byte[] encodedData = buffer.toByteArray();
        byte[] fullData = new byte[dataCodewords];
        System.arraycopy(encodedData, 0, fullData, 0, Math.min(encodedData.length, dataCodewords));
        boolean padToggle = true;
        for (int i = encodedData.length; i < dataCodewords; i++) {
            fullData[i] = (byte) (padToggle ? 0xEC : 0x11);
            padToggle = !padToggle;
        }

        // 2. Reed-Solomon Error Correction per block
        int totalBlocks = g1Blocks + g2Blocks;
        byte[][] dataBlocks = new byte[totalBlocks][];
        byte[][] ecBlocks = new byte[totalBlocks][];

        int dataOffset = 0;
        int[] rsGenerator = computeRsGenerator(ecCodewordsPerBlock);

        for (int b = 0; b < totalBlocks; b++) {
            int blockSize = (b < g1Blocks) ? g1Data : g2Data;
            byte[] blockData = new byte[blockSize];
            System.arraycopy(fullData, dataOffset, blockData, 0, blockSize);
            dataOffset += blockSize;
            dataBlocks[b] = blockData;
            ecBlocks[b] = computeRsRemainder(blockData, rsGenerator, ecCodewordsPerBlock);
        }

        // 3. Interleaving data and EC codewords
        byte[] interleaved = new byte[totalCodewords];
        int interIndex = 0;
        int maxDataLen = Math.max(g1Data, g2Data);

        for (int i = 0; i < maxDataLen; i++) {
            for (int b = 0; b < totalBlocks; b++) {
                if (i < dataBlocks[b].length) {
                    interleaved[interIndex++] = dataBlocks[b][i];
                }
            }
        }

        for (int i = 0; i < ecCodewordsPerBlock; i++) {
            for (int b = 0; b < totalBlocks; b++) {
                interleaved[interIndex++] = ecBlocks[b][i];
            }
        }

        // Convert interleaved codewords to a bit stream
        BitBuffer finalBits = new BitBuffer();
        for (int i = 0; i < interleaved.length; i++) {
            finalBits.appendBits(interleaved[i] & 0xFF, 8);
        }
        if (remainderBits > 0) {
            finalBits.appendBits(0, remainderBits);
        }

        // 4. Matrix layout and function patterns
        int size = 17 + 4 * version;
        boolean[][] modules = new boolean[size][size];
        boolean[][] reserved = new boolean[size][size];

        setupFunctionPatterns(modules, reserved, version, size);

        // 5. Place data modules along zigzag paths
        placeDataModules(modules, reserved, finalBits, size);

        // 6. Evaluate all 8 masks, choose lowest penalty
        int bestMask = 0;
        int minPenalty = Integer.MAX_VALUE;
        boolean[][] bestMatrix = new boolean[size][size];

        for (int mask = 0; mask < 8; mask++) {
            boolean[][] candidate = new boolean[size][size];
            for (int y = 0; y < size; y++) {
                System.arraycopy(modules[y], 0, candidate[y], 0, size);
            }
            applyMask(candidate, reserved, mask, size);
            drawFormatBits(candidate, mask, size);

            int penalty = calculatePenalty(candidate, size);
            if (penalty < minPenalty) {
                minPenalty = penalty;
                bestMask = mask;
                for (int y = 0; y < size; y++) {
                    System.arraycopy(candidate[y], 0, bestMatrix[y], 0, size);
                }
            }
        }

        return new QrMatrix(size, bestMatrix);
    }

    private static void setupFunctionPatterns(boolean[][] m, boolean[][] r, int version, int size) {
        // Finder patterns & separators
        drawFinderPattern(m, r, 0, 0, size);
        drawFinderPattern(m, r, size - 7, 0, size);
        drawFinderPattern(m, r, 0, size - 7, size);

        // Timing patterns
        for (int i = 8; i < size - 8; i++) {
            boolean timing = (i % 2 == 0);
            if (!r[6][i]) {
                m[6][i] = timing;
                r[6][i] = true;
            }
            if (!r[i][6]) {
                m[i][6] = timing;
                r[i][6] = true;
            }
        }

        // Alignment patterns for Versions 2..10
        int[] alignCoords = ALIGNMENT_PATTERN_COORDS[version - 1];
        if (alignCoords.length > 0) {
            for (int i = 0; i < alignCoords.length; i++) {
                for (int j = 0; j < alignCoords.length; j++) {
                    int cy = alignCoords[i];
                    int cx = alignCoords[j];
                    if (r[cy][cx]) {
                        continue;
                    }
                    drawAlignmentPattern(m, r, cx, cy);
                }
            }
        }

        // Dark module at (col 8, row 4*V + 9)
        int darkRow = 4 * version + 9;
        m[darkRow][8] = true;
        r[darkRow][8] = true;

        // Reserve format bits areas
        // Top-left
        for (int i = 0; i <= 8; i++) {
            r[8][i] = true;
            r[i][8] = true;
        }
        // Top-right and bottom-left
        for (int i = 0; i < 8; i++) {
            r[8][size - 1 - i] = true;
            r[size - 1 - i][8] = true;
        }

        // Version info for Versions 7..10
        if (version >= 7) {
            drawVersionInfo(m, r, version, size);
        }
    }

    private static void drawFinderPattern(boolean[][] m, boolean[][] r, int x, int y, int size) {
        // 7x7 pattern with 1 module separator
        for (int dy = -1; dy <= 7; dy++) {
            for (int dx = -1; dx <= 7; dx++) {
                int px = x + dx;
                int py = y + dy;
                if (px < 0 || px >= size || py < 0 || py >= size) {
                    continue;
                }
                r[py][px] = true;
                if (dx >= 0 && dx <= 6 && dy >= 0 && dy <= 6) {
                    if (dx == 0 || dx == 6 || dy == 0 || dy == 6 || (dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4)) {
                        m[py][px] = true;
                    } else {
                        m[py][px] = false;
                    }
                } else {
                    m[py][px] = false; // separator
                }
            }
        }
    }

    private static void drawAlignmentPattern(boolean[][] m, boolean[][] r, int cx, int cy) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                int px = cx + dx;
                int py = cy + dy;
                r[py][px] = true;
                if (Math.abs(dx) == 2 || Math.abs(dy) == 2 || (dx == 0 && dy == 0)) {
                    m[py][px] = true;
                } else {
                    m[py][px] = false;
                }
            }
        }
    }

    private static void drawVersionInfo(boolean[][] m, boolean[][] r, int version, int size) {
        int vBits = VERSION_BCH[version - 7];
        for (int i = 0; i < 18; i++) {
            boolean bit = ((vBits >> i) & 1) != 0;
            int a = i / 3;
            int b = i % 3;

            // Bottom-left block: rows (size - 11 + b), cols a
            int y1 = size - 11 + b;
            int x1 = a;
            m[y1][x1] = bit;
            r[y1][x1] = true;

            // Top-right block: rows a, cols (size - 11 + b)
            int y2 = a;
            int x2 = size - 11 + b;
            m[y2][x2] = bit;
            r[y2][x2] = true;
        }
    }

    private static void placeDataModules(boolean[][] m, boolean[][] r, BitBuffer bits, int size) {
        int bitIdx = 0;
        int bitLen = bits.getBitLength();

        boolean upward = true;
        for (int rightCol = size - 1; rightCol > 0; rightCol -= 2) {
            if (rightCol == 6) {
                rightCol--; // Skip vertical timing column
            }
            for (int step = 0; step < size; step++) {
                int y = upward ? (size - 1 - step) : step;
                for (int colOffset = 0; colOffset < 2; colOffset++) {
                    int x = rightCol - colOffset;
                    if (!r[y][x]) {
                        boolean bit = false;
                        if (bitIdx < bitLen) {
                            bit = bits.getBit(bitIdx++);
                        }
                        m[y][x] = bit;
                    }
                }
            }
            upward = !upward;
        }
    }

    private static void applyMask(boolean[][] m, boolean[][] r, int mask, int size) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (!r[y][x] && isMaskBit(mask, x, y)) {
                    m[y][x] = !m[y][x];
                }
            }
        }
    }

    private static boolean isMaskBit(int mask, int x, int y) {
        switch (mask) {
            case 0:
                return (x + y) % 2 == 0;
            case 1:
                return y % 2 == 0;
            case 2:
                return x % 3 == 0;
            case 3:
                return (x + y) % 3 == 0;
            case 4:
                return (y / 2 + x / 3) % 2 == 0;
            case 5:
                return ((x * y) % 2 + (x * y) % 3) == 0;
            case 6:
                return (((x * y) % 2 + (x * y) % 3) % 2) == 0;
            case 7:
                return (((x + y) % 2 + (x * y) % 3) % 2) == 0;
            default:
                return false;
        }
    }

    private static void drawFormatBits(boolean[][] m, int mask, int size) {
        int data = (ECC_LEVEL_M << 3) | mask;
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = (rem << 1) ^ ((rem >> 9) * 0x537);
        }
        int bits = ((data << 10) | rem) ^ 0x5412;

        // Top-left copy
        for (int i = 0; i <= 5; i++) {
            m[i][8] = ((bits >> (14 - i)) & 1) != 0;
        }
        m[7][8] = ((bits >> 8) & 1) != 0;
        m[8][8] = ((bits >> 7) & 1) != 0;
        m[8][7] = ((bits >> 6) & 1) != 0;
        for (int i = 0; i <= 5; i++) {
            m[8][5 - i] = ((bits >> (5 - i)) & 1) != 0;
        }

        // Top-right and bottom-left copy
        // Top-right: row 8, cols (size - 1) down to (size - 8)
        for (int i = 0; i < 8; i++) {
            m[8][size - 1 - i] = ((bits >> i) & 1) != 0;
        }
        // Bottom-left: col 8, rows (size - 7) down to (size - 1)
        for (int i = 0; i < 7; i++) {
            m[size - 7 + i][8] = ((bits >> (8 + i)) & 1) != 0;
        }
    }

    private static int calculatePenalty(boolean[][] m, int size) {
        int penalty = 0;

        // Rule 1: Adjacent modules in row/col with the same color (5 or more)
        for (int y = 0; y < size; y++) {
            int runColor = -1;
            int runLength = 0;
            for (int x = 0; x < size; x++) {
                int color = m[y][x] ? 1 : 0;
                if (color == runColor) {
                    runLength++;
                } else {
                    if (runLength >= 5) {
                        penalty += 3 + (runLength - 5);
                    }
                    runColor = color;
                    runLength = 1;
                }
            }
            if (runLength >= 5) {
                penalty += 3 + (runLength - 5);
            }
        }

        for (int x = 0; x < size; x++) {
            int runColor = -1;
            int runLength = 0;
            for (int y = 0; y < size; y++) {
                int color = m[y][x] ? 1 : 0;
                if (color == runColor) {
                    runLength++;
                } else {
                    if (runLength >= 5) {
                        penalty += 3 + (runLength - 5);
                    }
                    runColor = color;
                    runLength = 1;
                }
            }
            if (runLength >= 5) {
                penalty += 3 + (runLength - 5);
            }
        }

        // Rule 2: 2x2 blocks of modules with same color
        for (int y = 0; y < size - 1; y++) {
            for (int x = 0; x < size - 1; x++) {
                boolean c = m[y][x];
                if (c == m[y + 1][x] && c == m[y][x + 1] && c == m[y + 1][x + 1]) {
                    penalty += 3;
                }
            }
        }

        // Rule 3: 1:1:3:1:1 proportion patterns (dark-light-dark-dark-dark-light-dark)
        // With 4 light modules before or after
        for (int y = 0; y < size; y++) {
            for (int x = 0; x <= size - 11; x++) {
                if (isFinderLike(m, y, x, true)) {
                    penalty += 40;
                }
            }
        }
        for (int x = 0; x < size; x++) {
            for (int y = 0; y <= size - 11; y++) {
                if (isFinderLike(m, y, x, false)) {
                    penalty += 40;
                }
            }
        }

        // Rule 4: Balance of dark vs light modules
        int darkCount = 0;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (m[y][x]) {
                    darkCount++;
                }
            }
        }
        int totalModules = size * size;
        int diff = Math.abs(darkCount * 20 - totalModules * 10) / totalModules;
        penalty += diff * 10;

        return penalty;
    }

    private static boolean isFinderLike(boolean[][] m, int y, int x, boolean horizontal) {
        // Pattern 1: 0 0 0 0 1 0 1 1 1 0 1
        // Pattern 2: 1 0 1 1 1 0 1 0 0 0 0
        boolean p1 = true;
        boolean p2 = true;
        boolean[] pat1 = {false, false, false, false, true, false, true, true, true, false, true};
        boolean[] pat2 = {true, false, true, true, true, false, true, false, false, false, false};

        for (int i = 0; i < 11; i++) {
            boolean mod = horizontal ? m[y][x + i] : m[y + i][x];
            if (mod != pat1[i]) {
                p1 = false;
            }
            if (mod != pat2[i]) {
                p2 = false;
            }
            if (!p1 && !p2) {
                return false;
            }
        }
        return true;
    }

    private static int gMul(int a, int b) {
        if (a == 0 || b == 0) {
            return 0;
        }
        return EXP[LOG[a] + LOG[b]];
    }

    private static int[] computeRsGenerator(int ecCount) {
        int[] poly = new int[ecCount + 1];
        poly[0] = 1;
        for (int i = 0; i < ecCount; i++) {
            int factor = EXP[i];
            for (int j = i; j >= 0; j--) {
                poly[j + 1] ^= gMul(poly[j], factor);
            }
        }
        return poly;
    }

    private static byte[] computeRsRemainder(byte[] data, int[] generator, int ecCount) {
        int[] rem = new int[ecCount];
        for (int i = 0; i < data.length; i++) {
            int factor = (data[i] & 0xFF) ^ rem[0];
            System.arraycopy(rem, 1, rem, 0, ecCount - 1);
            rem[ecCount - 1] = 0;
            if (factor != 0) {
                for (int j = 0; j < ecCount; j++) {
                    rem[j] ^= gMul(generator[j + 1], factor);
                }
            }
        }
        byte[] ec = new byte[ecCount];
        for (int i = 0; i < ecCount; i++) {
            ec[i] = (byte) rem[i];
        }
        return ec;
    }

    /**
     * Bit accumulator helper.
     */
    private static final class BitBuffer {
        private byte[] bytes = new byte[32];
        private int bitLength = 0;

        public void appendBits(int value, int numBits) {
            for (int i = numBits - 1; i >= 0; i--) {
                int bit = (value >> i) & 1;
                appendBit(bit);
            }
        }

        public void appendBit(int bit) {
            int byteIndex = bitLength / 8;
            if (byteIndex >= bytes.length) {
                byte[] bigger = new byte[bytes.length * 2];
                System.arraycopy(bytes, 0, bigger, 0, bytes.length);
                bytes = bigger;
            }
            if (bit != 0) {
                bytes[byteIndex] |= (1 << (7 - (bitLength % 8)));
            }
            bitLength++;
        }

        public int getBitLength() {
            return bitLength;
        }

        public boolean getBit(int index) {
            return ((bytes[index / 8] >> (7 - (index % 8))) & 1) != 0;
        }

        public byte[] toByteArray() {
            int byteCount = (bitLength + 7) / 8;
            byte[] result = new byte[byteCount];
            System.arraycopy(bytes, 0, result, 0, byteCount);
            return result;
        }
    }
}
