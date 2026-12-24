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
package app.l2nx.engine.geo.classic;

import java.util.List;
import lombok.Builder;

/**
 * @param pathBufferSizes sides of the square search areas in cells; a path that needs a larger one is not found
 * @param lowWeight cost of a step on open ground
 * @param mediumWeight cost of a step next to an obstructed or steep cell
 * @param highWeight cost of a step onto an obstructed or steep cell
 * @param diagonalWeight cost of a diagonal step on open ground
 * @param advancedDiagonalStrategy whether the search steps diagonally
 * @param maxPostfilterPasses most straightening passes over a found path, 0 for none
 */
@Builder(toBuilder = true)
public record ClassicGeoSettings(
        boolean pathfinding,
        List<Integer> pathBufferSizes,
        float lowWeight,
        float mediumWeight,
        float highWeight,
        float diagonalWeight,
        boolean advancedDiagonalStrategy,
        int maxPostfilterPasses) {
    public ClassicGeoSettings {
        pathBufferSizes = List.copyOf(pathBufferSizes);
    }
}
