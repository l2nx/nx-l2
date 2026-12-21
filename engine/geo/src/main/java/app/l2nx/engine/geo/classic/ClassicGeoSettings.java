/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
