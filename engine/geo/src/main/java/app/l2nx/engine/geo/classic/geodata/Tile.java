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

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * @author HorridoJoho, Mobius
 */
final class Tile {
    private static final int SIDE_BLOCKS = 256;
    static final int SIDE_CELLS = SIDE_BLOCKS * Block.SIDE;

    private final Block[] blocks = new Block[SIDE_BLOCKS * SIDE_BLOCKS];

    Tile(ByteBuffer file) {
        for (int block = 0; block < blocks.length; block++) {
            blocks[block] = Block.read(file);
        }
    }

    int openDirections(int geoX, int geoY, int z) {
        return blockAt(geoX, geoY).openDirections(Block.cell(geoX, geoY), z);
    }

    void setOpenDirections(int geoX, int geoY, int z, int directions) {
        final int index = index(geoX, geoY);
        blocks[index] = blocks[index].setOpenDirections(Block.cell(geoX, geoY), z, directions);
    }

    // TODO: at the edge of a tile a cell beside the step lies in the next one, but the opposite edge of this one is
    // read (https://github.com/l2nx/nx-l2/issues/312).
    boolean canStep(int geoX, int geoY, int z, int directions) {
        if (!isOpen(geoX, geoY, z, directions)) {
            return false;
        }

        final int alongX = directions & (Direction.EAST | Direction.WEST);
        final int alongY = directions & (Direction.SOUTH | Direction.NORTH);
        if ((alongX == 0) || (alongY == 0)) {
            return true;
        }

        final int besideX = alongX == Direction.EAST ? geoX + 1 : geoX - 1;
        final int besideY = alongY == Direction.SOUTH ? geoY + 1 : geoY - 1;
        return isOpen(geoX, besideY, z, alongX) && isOpen(besideX, geoY, z, alongY);
    }

    private boolean isOpen(int geoX, int geoY, int z, int directions) {
        return (openDirections(geoX, geoY, z) & directions) == directions;
    }

    int nearestZ(int geoX, int geoY, int z) {
        return blockAt(geoX, geoY).nearestZ(Block.cell(geoX, geoY), z);
    }

    int nextHigherZ(int geoX, int geoY, int z) {
        return blockAt(geoX, geoY).nextHigherZ(Block.cell(geoX, geoY), z);
    }

    void write(Path target) throws IOException {
        try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(target))) {
            for (Block block : blocks) {
                block.write(out);
            }
        }
    }

    private Block blockAt(int geoX, int geoY) {
        return blocks[index(geoX, geoY)];
    }

    private static int index(int geoX, int geoY) {
        return (((geoX / Block.SIDE) % SIDE_BLOCKS) * SIDE_BLOCKS) + ((geoY / Block.SIDE) % SIDE_BLOCKS);
    }
}
