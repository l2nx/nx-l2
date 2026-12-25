/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.boot.settings.Setting;
import app.l2nx.engine.geo.classic.ClassicGeoEngine;
import app.l2nx.engine.geo.classic.geodata.Direction;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import app.l2nx.highfive.config.GeoSettings;
import app.l2nx.highfive.geo.DoorsAndFences;
import app.l2nx.highfive.geo.Geo;
import java.awt.Rectangle;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * One tile of open ground with walls. The build has no geodata, and without any nobody asks on the way whether a door is
 * closed.
 *
 * @param x any place of the tile
 * @param height a multiple of 8, the step of the format
 * @param walls in world coordinates; nobody leaves a cell of them
 * @param slope the cells east of {@code x} that rise, each by {@link #RISE}; the ground stays as high behind them
 */
public record Ground(int x, int y, int height, List<Rectangle> walls, int slope) {
    public static final int RISE = 8;

    private static final int TILE = 32_768;
    private static final int CELL = 16;
    private static final int BLOCKS = 256;
    private static final int BLOCK_CELLS = 8;

    public Ground(int x, int y, int height, List<Rectangle> walls) {
        this(x, y, height, walls, 0);
    }

    private int heightAt(int cellX) {
        return height + (Math.clamp(Math.floorDiv(cellX - x, CELL), 0, slope) * RISE);
    }

    /** The world has no other ground until {@link #leave}. */
    Geodata enter() {
        final Geodata ofTheServer = Geo.geodata();
        try {
            final Path directory = Files.createTempDirectory("ground");
            final Path tile =
                    directory.resolve(Geodata.fileName(Math.floorDiv(x, TILE) + 20, Math.floorDiv(y, TILE) + 18));
            Files.write(tile, cells());
            bind(Geodata.load(directory));
            Files.delete(tile);
            Files.delete(directory);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return ofTheServer;
    }

    static void leave(Geodata ofTheServer) {
        bind(ofTheServer);
    }

    private static void bind(Geodata geodata) {
        Geo.bind(
                new ClassicGeoEngine(
                        geodata,
                        new DoorsAndFences(),
                        Setting.of(GeoSettings.class).get().ofTheEngine()),
                geodata);
    }

    private byte[] cells() {
        final int west = Math.floorDiv(x, TILE) * TILE;
        final int north = Math.floorDiv(y, TILE) * TILE;
        final ByteBuffer file = ByteBuffer.allocate(BLOCKS * BLOCKS * (1 + (BLOCK_CELLS * BLOCK_CELLS * Short.BYTES)))
                .order(ByteOrder.LITTLE_ENDIAN);
        for (int block = 0; block < (BLOCKS * BLOCKS); block++) {
            final int blockX = west + ((block / BLOCKS) * BLOCK_CELLS * CELL);
            final int blockY = north + ((block % BLOCKS) * BLOCK_CELLS * CELL);
            final Rectangle area = new Rectangle(blockX, blockY, BLOCK_CELLS * CELL, BLOCK_CELLS * CELL);
            if (walls.stream().noneMatch(area::intersects)
                    && (heightAt(blockX) == heightAt(blockX + (BLOCK_CELLS * CELL) - 1))) {
                file.put((byte) 0).putShort((short) heightAt(blockX));
                continue;
            }
            file.put((byte) 1);
            for (int cell = 0; cell < (BLOCK_CELLS * BLOCK_CELLS); cell++) {
                final int cellX = blockX + ((cell / BLOCK_CELLS) * CELL) + (CELL / 2);
                final int cellY = blockY + ((cell % BLOCK_CELLS) * CELL) + (CELL / 2);
                final boolean wall = walls.stream().anyMatch(place -> place.contains(cellX, cellY));
                file.putShort((short) ((heightAt(cellX) << 1) | (wall ? 0 : Direction.ALL)));
            }
        }
        final byte[] content = new byte[file.flip().remaining()];
        file.get(content);
        return content;
    }
}
