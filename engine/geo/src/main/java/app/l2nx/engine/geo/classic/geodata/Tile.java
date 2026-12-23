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

import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_SHORT;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * The cells of one tile file. A tile has 256 x 256 blocks of 8 x 8 cells, two thirds of them flat. They lie in one memory
 * segment outside the heap: a full set of tiles takes close to a gigabyte that never changes, which the garbage
 * collector would copy or mark for nothing, and which G1 would round up to whole regions.
 *
 * @author HorridoJoho, Mobius
 */
public final class Tile {
    private static final int SIDE_BLOCKS = 256;
    private static final int BLOCK_SIDE = 8;
    private static final int BLOCK_CELLS = BLOCK_SIDE * BLOCK_SIDE;
    static final int SIDE_CELLS = SIDE_BLOCKS * BLOCK_SIDE;

    // The types of blocks in a file: one height for all cells, one value a cell, or any number of layers a cell.
    private static final int FLAT = 0;
    private static final int COMPLEX = 1;
    private static final int MULTILAYER = 2;
    private static final int TYPE_BITS = 2;
    private static final int TYPE_MASK = (1 << TYPE_BITS) - 1;

    private static final int MAX_LAYERS = 125;
    // A nearest layer this far above is another floor.
    private static final int MAX_RISE = 1000;

    private static final int BLOCKS = SIDE_BLOCKS * SIDE_BLOCKS;
    private static final long VALUES = BLOCKS * JAVA_INT.byteSize();

    // An int for each block: the type in the low bits, above them the height of a flat block, or where the block starts
    // in the values behind these ints. A complex block has the value of each cell there; a multilayer one where the
    // layers of each cell start behind this table, and where the last ones end, then the values of the layers. A value
    // is a height with the open directions. Equal blocks share their values. Never written: an edit makes another tile,
    // and the memory of this one is freed once nobody reads it.
    private final MemorySegment cells;

    private Tile(MemorySegment cells) {
        this.cells = cells;
    }

    Tile(ByteBuffer file) {
        final int[] blocks = new int[BLOCKS];
        // Enough: a block takes at least as many bytes in the file as it has values here.
        final ShortBuffer values = ShortBuffer.allocate(file.remaining());
        final Map<ShortBuffer, Integer> starts = new HashMap<>();
        for (int block = 0; block < BLOCKS; block++) {
            final byte type = file.get();
            if (type == FLAT) {
                blocks[block] = (file.getShort() << TYPE_BITS) | FLAT;
                continue;
            }

            final int start = values.position();
            switch (type) {
                case COMPLEX -> readComplex(file, values);
                case MULTILAYER -> readMultilayer(file, values);
                default -> throw new IllegalArgumentException("Unknown block type " + type);
            }
            final Integer equal = starts.putIfAbsent(values.slice(start, values.position() - start), start);
            if (equal != null) {
                values.position(start);
            }
            blocks[block] = ((equal == null ? start : equal) << TYPE_BITS) | type;
        }
        cells = allocate(values.position());
        MemorySegment.copy(blocks, 0, cells, JAVA_INT, 0, BLOCKS);
        MemorySegment.copy(values.array(), 0, cells, JAVA_SHORT, VALUES, values.position());
    }

    /** Only an automatic arena counts against {@code MaxDirectMemorySize}; any other would take memory without a limit. */
    private static MemorySegment allocate(int values) {
        return Arena.ofAuto().allocate(VALUES + (values * JAVA_SHORT.byteSize()), JAVA_INT.byteAlignment());
    }

    private static void readComplex(ByteBuffer file, ShortBuffer values) {
        for (int cell = 0; cell < BLOCK_CELLS; cell++) {
            values.put(file.getShort());
        }
    }

    private static void readMultilayer(ByteBuffer file, ShortBuffer values) {
        final int start = values.position();
        final int first = start + BLOCK_CELLS + 1;
        values.position(first);
        for (int cell = 0; cell < BLOCK_CELLS; cell++) {
            values.put(start + cell, (short) (values.position() - first));
            final byte layers = file.get();
            if ((layers <= 0) || (layers > MAX_LAYERS)) {
                throw new IllegalArgumentException("Invalid number of layers " + layers);
            }
            for (int layer = 0; layer < layers; layer++) {
                values.put(file.getShort());
            }
        }
        values.put(start + BLOCK_CELLS, (short) (values.position() - first));
    }

    long memoryUsed() {
        return cells.byteSize();
    }

    private int block(int index) {
        return cells.getAtIndex(JAVA_INT, index);
    }

    private short value(int index) {
        return cells.get(JAVA_SHORT, VALUES + (index * JAVA_SHORT.byteSize()));
    }

    int openDirections(int geoX, int geoY, int z) {
        final int block = block(index(geoX, geoY));
        return (block & TYPE_MASK) == FLAT ? Direction.ALL : directions(value(nearest(block, cell(geoX, geoY), z)));
    }

    /** @return a tile with the edited cell, this one when the cell has just these directions already */
    Tile withOpenDirections(int geoX, int geoY, int z, int directions) {
        if (openDirections(geoX, geoY, z) == directions) {
            return this;
        }

        final int index = index(geoX, geoY);
        final int block = block(index);
        final int cell = cell(geoX, geoY);
        final short[] values;
        final int edited;
        if ((block & TYPE_MASK) == FLAT) {
            // Becomes complex. The height is rounded down to a multiple of 8, the step a cell can hold.
            values = new short[BLOCK_CELLS];
            Arrays.fill(values, (short) (((block >> TYPE_BITS) << 1) | Direction.ALL));
            edited = cell;
        } else {
            final int start = block >>> TYPE_BITS;
            values = new short[(block & TYPE_MASK) == COMPLEX ? BLOCK_CELLS : firstLayer(block, BLOCK_CELLS) - start];
            for (int i = 0; i < values.length; i++) {
                values[i] = value(start + i);
            }
            edited = nearest(block, cell, z) - start;
        }
        values[edited] = (short) ((values[edited] & ~Direction.ALL) | directions);
        return withBlock(index, Math.max(block & TYPE_MASK, COMPLEX), values);
    }

    /** Puts the block behind the others: the values it had may be those of other blocks too. */
    private Tile withBlock(int index, int type, short[] values) {
        final int start = (int) ((cells.byteSize() - VALUES) / JAVA_SHORT.byteSize());
        final MemorySegment edited = allocate(start + values.length);
        MemorySegment.copy(cells, 0, edited, 0, cells.byteSize());
        MemorySegment.copy(values, 0, edited, JAVA_SHORT, cells.byteSize(), values.length);
        edited.setAtIndex(JAVA_INT, index, (start << TYPE_BITS) | type);
        return new Tile(edited);
    }

    int nearestZ(int geoX, int geoY, int z) {
        final int block = block(index(geoX, geoY));
        if ((block & TYPE_MASK) == FLAT) {
            return block >> TYPE_BITS;
        }

        final int cell = cell(geoX, geoY);
        final int nearest = height(value(nearest(block, cell, z)));
        return ((block & TYPE_MASK) == MULTILAYER) && ((nearest - z) > MAX_RISE) ? nextLowerZ(block, cell, z) : nearest;
    }

    private int nextLowerZ(int block, int cell, int z) {
        int lower = Integer.MIN_VALUE;
        for (int layer = firstLayer(block, cell), end = firstLayer(block, cell + 1); layer < end; layer++) {
            final int height = height(value(layer));
            if ((height <= z) && (height > lower)) {
                lower = height;
            }
        }
        return lower == Integer.MIN_VALUE ? z : lower;
    }

    /** The highest layer at or below {@code z}, {@link Geodata#NO_FLOOR} without one. */
    int floorZ(int geoX, int geoY, int z) {
        int floor = Geodata.NO_FLOOR;
        final int block = block(index(geoX, geoY));
        final int cell = cell(geoX, geoY);
        for (int layer = 0, layers = layers(block, cell); layer < layers; layer++) {
            final int height = layerHeight(block, cell, layer);
            if ((height <= z) && (height > floor)) {
                floor = height;
            }
        }
        return floor;
    }

    /** The lowest layer above {@code z}, {@link Geodata#NO_CEILING} without one. */
    int ceilingZ(int geoX, int geoY, int z) {
        int ceiling = Geodata.NO_CEILING;
        final int block = block(index(geoX, geoY));
        final int cell = cell(geoX, geoY);
        for (int layer = 0, layers = layers(block, cell); layer < layers; layer++) {
            final int height = layerHeight(block, cell, layer);
            if ((height > z) && (height < ceiling)) {
                ceiling = height;
            }
        }
        return ceiling;
    }

    private int layers(int block, int cell) {
        return (block & TYPE_MASK) == MULTILAYER ? firstLayer(block, cell + 1) - firstLayer(block, cell) : 1;
    }

    private int layerHeight(int block, int cell, int layer) {
        return switch (block & TYPE_MASK) {
            case FLAT -> block >> TYPE_BITS;
            case COMPLEX -> height(value((block >>> TYPE_BITS) + cell));
            default -> height(value(firstLayer(block, cell) + layer));
        };
    }

    int nextHigherZ(int geoX, int geoY, int z) {
        final int block = block(index(geoX, geoY));
        final int cell = cell(geoX, geoY);
        return switch (block & TYPE_MASK) {
            case FLAT -> Math.max(block >> TYPE_BITS, z);
            case COMPLEX -> Math.max(height(value((block >>> TYPE_BITS) + cell)), z);
            default -> nextHigherLayer(block, cell, z);
        };
    }

    private int nextHigherLayer(int block, int cell, int z) {
        int higher = Integer.MAX_VALUE;
        for (int layer = firstLayer(block, cell), end = firstLayer(block, cell + 1); layer < end; layer++) {
            final int height = height(value(layer));
            if ((height >= z) && (height < higher)) {
                higher = height;
            }
        }
        return higher == Integer.MAX_VALUE ? z : higher;
    }

    // The value of the cell; of two layers equally near the first one counts.
    private int nearest(int block, int cell, int z) {
        if ((block & TYPE_MASK) == COMPLEX) {
            return (block >>> TYPE_BITS) + cell;
        }

        final int first = firstLayer(block, cell);
        final int end = firstLayer(block, cell + 1);
        int nearest = first;
        int nearestDistance = Integer.MAX_VALUE;
        for (int layer = first; layer < end; layer++) {
            final int distance = Math.abs(height(value(layer)) - z);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = layer;
            }
        }
        return nearest;
    }

    private int firstLayer(int block, int cell) {
        final int start = block >>> TYPE_BITS;
        return start + BLOCK_CELLS + 1 + value(start + cell);
    }

    /** Writes the tile as its file stands, edits included. */
    void write(Path target) throws IOException {
        try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(target))) {
            for (int index = 0; index < BLOCKS; index++) {
                final int block = block(index);
                final int type = block & TYPE_MASK;
                out.write(type);
                if (type == FLAT) {
                    writeShort(out, block >> TYPE_BITS);
                } else {
                    writeCells(out, block, type == MULTILAYER);
                }
            }
        }
    }

    private void writeCells(OutputStream out, int block, boolean multilayer) throws IOException {
        for (int cell = 0; cell < BLOCK_CELLS; cell++) {
            if (!multilayer) {
                writeShort(out, value((block >>> TYPE_BITS) + cell));
                continue;
            }

            final int first = firstLayer(block, cell);
            final int end = firstLayer(block, cell + 1);
            out.write(end - first);
            for (int layer = first; layer < end; layer++) {
                writeShort(out, value(layer));
            }
        }
    }

    private static void writeShort(OutputStream out, int value) throws IOException {
        out.write(value);
        out.write(value >> 8);
    }

    private static int height(short value) {
        return (short) (value & ~Direction.ALL) >> 1;
    }

    private static int directions(short value) {
        return value & Direction.ALL;
    }

    private static int index(int geoX, int geoY) {
        return (((geoX / BLOCK_SIDE) % SIDE_BLOCKS) * SIDE_BLOCKS) + ((geoY / BLOCK_SIDE) % SIDE_BLOCKS);
    }

    private static int cell(int geoX, int geoY) {
        return ((geoX % BLOCK_SIDE) * BLOCK_SIDE) + (geoY % BLOCK_SIDE);
    }
}
