/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic.fixture;

import app.l2nx.engine.geo.classic.geodata.Direction;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * Writes the {@code .l2j} file of tile 20_18, whose cell (0, 0) starts at the world origin: open ground at height 0,
 * except for the cells a test sets.
 */
public final class TestTile {
    public static final int TILE_X = 20;
    public static final int TILE_Y = 18;
    private static final int BLOCKS = 256;
    private static final int BLOCK_CELLS = 8;
    public static final int SIDE_CELLS = BLOCKS * BLOCK_CELLS;
    private static final Layer GROUND = new Layer(0, Direction.ALL);

    private final Map<Integer, Map<Integer, List<Layer>>> cellsByBlock = new HashMap<>();

    /** Heights are multiples of 8, the step of the format. */
    @Builder(toBuilder = true)
    public record Layer(int height, int directions) {}

    /** The world coordinate of the centre of a cell. */
    public static int world(int cell) {
        return (cell * 16) + 8;
    }

    public TestTile cell(int x, int y, Layer... layers) {
        cellsByBlock
                .computeIfAbsent(((x / BLOCK_CELLS) * BLOCKS) + (y / BLOCK_CELLS), _ -> new HashMap<>())
                .put(((x % BLOCK_CELLS) * BLOCK_CELLS) + (y % BLOCK_CELLS), List.of(layers));
        return this;
    }

    /** Sets every cell of a rectangle, both corners included. */
    public TestTile cells(int fromX, int fromY, int toX, int toY, Layer... layers) {
        for (int x = fromX; x <= toX; x++) {
            for (int y = fromY; y <= toY; y++) {
                cell(x, y, layers);
            }
        }
        return this;
    }

    public void write(Path directory) throws IOException {
        write(directory, TILE_X, TILE_Y);
    }

    /** As another tile than 20_18: its cell (0, 0) starts elsewhere. */
    public void write(Path directory, int tileX, int tileY) throws IOException {
        final ByteBuffer file = ByteBuffer.allocate(1 << 20).order(ByteOrder.LITTLE_ENDIAN);
        for (int block = 0; block < (BLOCKS * BLOCKS); block++) {
            final Map<Integer, List<Layer>> cells = cellsByBlock.get(block);
            if (cells == null) {
                file.put((byte) 0).putShort((short) GROUND.height());
                continue;
            }
            final boolean multilayer = cells.values().stream().anyMatch(layers -> layers.size() > 1);
            file.put((byte) (multilayer ? 2 : 1));
            for (int cell = 0; cell < (BLOCK_CELLS * BLOCK_CELLS); cell++) {
                final List<Layer> layers = cells.getOrDefault(cell, List.of(GROUND));
                if (multilayer) {
                    file.put((byte) layers.size());
                }
                layers.forEach(layer -> file.putShort((short) ((layer.height() << 1) | layer.directions())));
            }
        }
        final byte[] content = new byte[file.flip().remaining()];
        file.get(content);
        Files.write(directory.resolve(tileX + "_" + tileY + ".l2j"), content);
    }
}
