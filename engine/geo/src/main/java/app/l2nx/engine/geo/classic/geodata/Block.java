/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic.geodata;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;

/**
 * 8 x 8 cells, indexed with y running fastest. A cell value is a little-endian short: the doubled height with its
 * four low bits replaced by the open {@link Direction}s.
 */
sealed interface Block permits FlatBlock, ComplexBlock, MultilayerBlock {
    int SIDE = 8;
    int CELLS = SIDE * SIDE;

    static Block read(ByteBuffer file) {
        final byte type = file.get();
        return switch (type) {
            case FlatBlock.TYPE -> new FlatBlock(file);
            case ComplexBlock.TYPE -> new ComplexBlock(file);
            case MultilayerBlock.TYPE -> new MultilayerBlock(file);
            default -> throw new IllegalArgumentException("Unknown block type " + type);
        };
    }

    static int cell(int geoX, int geoY) {
        return ((geoX % SIDE) * SIDE) + (geoY % SIDE);
    }

    static int height(short value) {
        return (short) (value & ~Direction.ALL) >> 1;
    }

    static int directions(short value) {
        return value & Direction.ALL;
    }

    static short withDirections(short value, int directions) {
        return (short) ((value & ~Direction.ALL) | directions);
    }

    static void writeShort(OutputStream out, int value) throws IOException {
        out.write(value);
        out.write(value >> 8);
    }

    int openDirections(int cell, int z);

    /** @return the block that holds the cell from now on, which the caller must store: a flat one is replaced */
    Block setOpenDirections(int cell, int z, int directions);

    int nearestZ(int cell, int z);

    int nextHigherZ(int cell, int z);

    /** Writes the block as it stands in a file, type included. */
    void write(OutputStream out) throws IOException;
}
