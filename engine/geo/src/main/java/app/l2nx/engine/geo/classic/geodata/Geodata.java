/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.engine.geo.classic.geodata;

import java.io.IOException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;

/**
 * Cells of 16 x 16 world units from the {@code .l2j} tile files, addressed by geo coordinates counted over the whole
 * grid. Without a tile every direction is open and the height is the one asked for. Any thread may ask, one at a time
 * may edit: a question is answered from one tile as it was before or after an edit, two questions may see one each.
 */
@Slf4j
public final class Geodata {
    private static final int GRID_SIDE = 32;
    private static final int WORLD_MIN_X = -655360;
    private static final int WORLD_MIN_Y = -589824;
    public static final int NO_FLOOR = Integer.MIN_VALUE;
    public static final int NO_CEILING = Integer.MAX_VALUE;

    public static final int CELL_SIZE = 16;
    private static final int CELL_CENTRE = 8;
    private static final int GRID_CELLS = GRID_SIDE * Tile.SIDE_CELLS;
    private static final int WORLD_SIDE = GRID_CELLS * CELL_SIZE;

    private final Path directory;
    private final AtomicReferenceArray<Tile> tiles = new AtomicReferenceArray<>(GRID_SIDE * GRID_SIDE);
    private int loadedTiles;

    private Geodata(Path directory) {
        this.directory = directory;
    }

    /**
     * Loads every tile file of the directory; one that cannot be read is logged and stays without geodata.
     *
     * @throws IllegalStateException when the direct memory of the JVM is too small for them
     */
    public static Geodata load(Path directory) {
        final Geodata geodata = new Geodata(directory);
        try {
            geodata.loadTiles();
        } catch (OutOfMemoryError e) {
            throw new IllegalStateException(
                    "The geodata in " + directory + " does not fit in direct memory: " + geodata.loadedTiles
                            + " tiles take " + megabytes(geodata.memoryUsed()) + " MB, all of them up to "
                            + megabytes(geodata.memoryNeeded()) + " MB. Raise -XX:MaxDirectMemorySize",
                    e);
        }
        log.info("Loaded {} geodata tiles, {} MB.", geodata.loadedTiles, megabytes(geodata.memoryUsed()));
        return geodata;
    }

    private void loadTiles() {
        for (int tileX = 0; tileX < GRID_SIDE; tileX++) {
            for (int tileY = 0; tileY < GRID_SIDE; tileY++) {
                if (Files.exists(file(tileX, tileY))) {
                    loadTile(tileX, tileY);
                }
            }
        }
    }

    /** An upper bound: a block takes at most 36% more than in the file. */
    private long memoryNeeded() {
        long files = 0;
        for (int tileX = 0; tileX < GRID_SIDE; tileX++) {
            for (int tileY = 0; tileY < GRID_SIDE; tileY++) {
                files += file(tileX, tileY).toFile().length();
            }
        }
        return files + (files * 2 / 5);
    }

    private static long megabytes(long bytes) {
        return bytes >> 20;
    }

    /** Direct memory in bytes. Any thread may ask: a tile that is being replaced counts as the old or the new one. */
    public long memoryUsed() {
        long used = 0;
        for (int i = 0; i < tiles.length(); i++) {
            final Tile tile = tiles.getAcquire(i);
            used += tile == null ? 0 : tile.memoryUsed();
        }
        return used;
    }

    public static String fileName(int tileX, int tileY) {
        return tileX + "_" + tileY + ".l2j";
    }

    /** Whether the grid of tiles and the heights of the format reach there. */
    public static boolean isInWorld(int x, int y, int z) {
        return (x >= WORLD_MIN_X)
                && (x < (WORLD_MIN_X + WORLD_SIDE))
                && (y >= WORLD_MIN_Y)
                && (y < (WORLD_MIN_Y + WORLD_SIDE))
                && (z >= Short.MIN_VALUE)
                && (z <= Short.MAX_VALUE);
    }

    public static int toGeoX(int x) {
        return (x - WORLD_MIN_X) / CELL_SIZE;
    }

    public static int toGeoY(int y) {
        return (y - WORLD_MIN_Y) / CELL_SIZE;
    }

    /** The world coordinate of the centre of a cell. */
    public static int toWorldX(int geoX) {
        return (geoX * CELL_SIZE) + WORLD_MIN_X + CELL_CENTRE;
    }

    /** The world coordinate of the centre of a cell. */
    public static int toWorldY(int geoY) {
        return (geoY * CELL_SIZE) + WORLD_MIN_Y + CELL_CENTRE;
    }

    public boolean isEmpty() {
        return loadedTiles == 0;
    }

    public boolean hasTile(int tileX, int tileY) {
        return tiles.getAcquire(index(tileX, tileY)) != null;
    }

    /** Any thread may read a tile; it is in use after {@link #putTile}. */
    public Tile readTile(int tileX, int tileY) throws IOException {
        if (!isInGrid(tileX) || !isInGrid(tileY)) {
            throw new IllegalArgumentException("There is no tile " + tileX + "_" + tileY);
        }
        final byte[] file = Files.readAllBytes(file(tileX, tileY));
        try {
            return inDirectMemory(() -> new Tile(ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)));
        } catch (BufferUnderflowException | IllegalArgumentException e) {
            throw new IOException(fileName(tileX, tileY) + " holds no geodata of a tile", e);
        }
    }

    /** Drops the edits of the tile that was there. */
    public void putTile(int tileX, int tileY, Tile tile) {
        final int index = index(tileX, tileY);
        if (tiles.getAcquire(index) == null) {
            loadedTiles++;
        }
        tiles.setRelease(index, tile);
    }

    /** Writes a loaded tile, edits included, from any thread. The file is whole at any moment, whoever else writes it. */
    public void saveTile(int tileX, int tileY, Path target) throws IOException {
        final Path written = target.resolveSibling(target.getFileName() + "." + UUID.randomUUID() + ".tmp");
        try {
            tiles.getAcquire(index(tileX, tileY)).write(written);
            Files.move(written, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(written);
        }
    }

    public boolean covers(int geoX, int geoY) {
        return tileAt(geoX, geoY) != null;
    }

    /** The open {@link Direction}s of the layer nearest to {@code z}. */
    public int openDirections(int geoX, int geoY, int z) {
        final Tile tile = tileAt(geoX, geoY);
        return tile == null ? Direction.ALL : tile.openDirections(geoX, geoY, z);
    }

    /** Opens directions in the layer nearest to {@code z}. */
    public void open(int geoX, int geoY, int z, int directions) {
        edit(geoX, geoY, z, now -> now | directions);
    }

    /** Closes directions in the layer nearest to {@code z}. */
    public void close(int geoX, int geoY, int z, int directions) {
        edit(geoX, geoY, z, now -> now & ~directions);
    }

    private void edit(int geoX, int geoY, int z, IntUnaryOperator change) {
        final Tile tile = tileAt(geoX, geoY);
        if (tile != null) {
            final int directions = change.applyAsInt(tile.openDirections(geoX, geoY, z));
            final Tile edited = inDirectMemory(() -> tile.withOpenDirections(geoX, geoY, z, directions));
            tiles.setRelease(index(geoX / Tile.SIDE_CELLS, geoY / Tile.SIDE_CELLS), edited);
        }
    }

    /** A lack of direct memory fails the edit and leaves the cells as they were; as an error it would end the server. */
    private static <T> T inDirectMemory(Supplier<T> change) {
        try {
            return change.get();
        } catch (OutOfMemoryError e) {
            throw new IllegalStateException(
                    "No direct memory for the new cells. Try again; if it keeps failing, raise -XX:MaxDirectMemorySize",
                    e);
        }
    }

    /** Whether a step leads out of the cell this way; a diagonal one also needs both cells beside it to let it by. */
    public boolean canStep(int geoX, int geoY, int z, int directions) {
        if (!isOpen(geoX, geoY, z, directions)) {
            return false;
        }

        final int alongX = directions & (Direction.EAST | Direction.WEST);
        final int alongY = directions & (Direction.SOUTH | Direction.NORTH);
        if ((alongX == 0) || (alongY == 0) || !covers(geoX, geoY)) {
            return true;
        }

        final int besideX = alongX == Direction.EAST ? geoX + 1 : geoX - 1;
        final int besideY = alongY == Direction.SOUTH ? geoY + 1 : geoY - 1;
        return isOpen(geoX, besideY, z, alongX) && isOpen(besideX, geoY, z, alongY);
    }

    private boolean isOpen(int geoX, int geoY, int z, int directions) {
        return (openDirections(geoX, geoY, z) & directions) == directions;
    }

    public int nearestZ(int geoX, int geoY, int z) {
        final Tile tile = tileAt(geoX, geoY);
        return tile == null ? z : tile.nearestZ(geoX, geoY, z);
    }

    /** The highest layer at or below {@code z}, {@link #NO_FLOOR} without one: in rock, or where nothing is loaded. */
    public int floorZ(int geoX, int geoY, int z) {
        final Tile tile = tileAt(geoX, geoY);
        return tile == null ? NO_FLOOR : tile.floorZ(geoX, geoY, z);
    }

    /** The lowest layer above {@code z}, {@link #NO_CEILING} without one. */
    public int ceilingZ(int geoX, int geoY, int z) {
        final Tile tile = tileAt(geoX, geoY);
        return tile == null ? NO_CEILING : tile.ceilingZ(geoX, geoY, z);
    }

    /** The lowest layer at or above {@code z}, or {@code z} without one. */
    public int nextHigherZ(int geoX, int geoY, int z) {
        final Tile tile = tileAt(geoX, geoY);
        return tile == null ? z : tile.nextHigherZ(geoX, geoY, z);
    }

    private Tile tileAt(int geoX, int geoY) {
        if ((geoX < 0) || (geoX >= GRID_CELLS) || (geoY < 0) || (geoY >= GRID_CELLS)) {
            return null;
        }
        return tiles.getAcquire(index(geoX / Tile.SIDE_CELLS, geoY / Tile.SIDE_CELLS));
    }

    private void loadTile(int tileX, int tileY) {
        final Path file = file(tileX, tileY);
        final Tile tile;
        try {
            tile = new Tile(ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN));
        } catch (IOException | RuntimeException e) {
            log.warn("Failed to load {}", file, e);
            return;
        }
        putTile(tileX, tileY, tile);
    }

    private Path file(int tileX, int tileY) {
        return directory.resolve(fileName(tileX, tileY));
    }

    private static boolean isInGrid(int tile) {
        return (tile >= 0) && (tile < GRID_SIDE);
    }

    private static int index(int tileX, int tileY) {
        return (tileX * GRID_SIDE) + tileY;
    }
}
