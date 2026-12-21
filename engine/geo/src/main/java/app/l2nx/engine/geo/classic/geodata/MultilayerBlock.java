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
import java.io.OutputStream;
import java.nio.ByteBuffer;

/**
 * @author HorridoJoho, Mobius
 */
final class MultilayerBlock implements Block {
    static final byte TYPE = 2;

    private static final int MAX_LAYERS = 125;
    // A nearest layer this far above is another floor.
    private static final int MAX_RISE = 1000;

    // Per cell the number of its layers and their values, as in the file.
    private final byte[] data;

    MultilayerBlock(ByteBuffer file) {
        final int start = file.position();
        for (int cell = 0; cell < CELLS; cell++) {
            final byte layers = file.get();
            if ((layers <= 0) || (layers > MAX_LAYERS)) {
                throw new IllegalArgumentException("Invalid number of layers " + layers);
            }
            file.position(file.position() + (layers * Short.BYTES));
        }

        data = new byte[file.position() - start];
        file.get(start, data);
    }

    @Override
    public int openDirections(int cell, int z) {
        return Block.directions(value(nearestLayer(cell, z)));
    }

    @Override
    public Block setOpenDirections(int cell, int z, int directions) {
        final int layer = nearestLayer(cell, z);
        final short value = Block.withDirections(value(layer), directions);
        data[layer] = (byte) value;
        data[layer + 1] = (byte) (value >> 8);
        return this;
    }

    @Override
    public int nearestZ(int cell, int z) {
        final int nearest = Block.height(value(nearestLayer(cell, z)));
        return (nearest - z) > MAX_RISE ? nextLowerZ(cell, z) : nearest;
    }

    private int nextLowerZ(int cell, int z) {
        final int start = cellOffset(cell);
        final int end = cellEnd(start);
        int lower = Integer.MIN_VALUE;
        for (int layer = start + 1; layer < end; layer += Short.BYTES) {
            final int height = Block.height(value(layer));
            if ((height <= z) && (height > lower)) {
                lower = height;
            }
        }
        return lower == Integer.MIN_VALUE ? z : lower;
    }

    @Override
    public int nextHigherZ(int cell, int z) {
        final int start = cellOffset(cell);
        final int end = cellEnd(start);
        int higher = Integer.MAX_VALUE;
        for (int layer = start + 1; layer < end; layer += Short.BYTES) {
            final int height = Block.height(value(layer));
            if ((height >= z) && (height < higher)) {
                higher = height;
            }
        }
        return higher == Integer.MAX_VALUE ? z : higher;
    }

    @Override
    public void write(OutputStream out) throws IOException {
        out.write(TYPE);
        out.write(data);
    }

    // Offset of the layer value; of two layers equally near the first one counts.
    private int nearestLayer(int cell, int z) {
        final int start = cellOffset(cell);
        final int end = cellEnd(start);
        int nearest = start + 1;
        int nearestDistance = Integer.MAX_VALUE;
        for (int layer = start + 1; layer < end; layer += Short.BYTES) {
            final int distance = Math.abs(Block.height(value(layer)) - z);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = layer;
            }
        }
        return nearest;
    }

    private int cellOffset(int cell) {
        int offset = 0;
        for (int skipped = 0; skipped < cell; skipped++) {
            offset = cellEnd(offset);
        }
        return offset;
    }

    private int cellEnd(int offset) {
        return offset + 1 + (data[offset] * Short.BYTES);
    }

    private short value(int layer) {
        return (short) ((data[layer] & 0xff) | (data[layer + 1] << 8));
    }
}
