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
 * A block without layers and walls: one height for all its cells, every direction open.
 * @author HorridoJoho, Mobius
 */
final class FlatBlock implements Block {
    static final byte TYPE = 0;

    private final short height;

    FlatBlock(ByteBuffer file) {
        height = file.getShort();
    }

    @Override
    public int openDirections(int cell, int z) {
        return Direction.ALL;
    }

    @Override
    public Block setOpenDirections(int cell, int z, int directions) {
        return directions == Direction.ALL ? this : new ComplexBlock(height).setOpenDirections(cell, z, directions);
    }

    @Override
    public int nearestZ(int cell, int z) {
        return height;
    }

    @Override
    public int nextHigherZ(int cell, int z) {
        return Math.max(height, z);
    }

    @Override
    public void write(OutputStream out) throws IOException {
        out.write(TYPE);
        Block.writeShort(out, height);
    }
}
