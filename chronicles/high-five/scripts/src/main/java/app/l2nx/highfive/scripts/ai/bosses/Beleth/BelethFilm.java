/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.bosses.Beleth;

import java.util.List;
import lombok.Builder;

/** What the camera shows when Beleth comes and when he dies. */
final class BelethFilm {
    /** Whom the camera looks at. */
    enum Actor {
        /** Dolls nobody sees, for a camera that looks at a place. */
        DOLL_IN_THE_MIDDLE,
        DOLL_AT_THE_ENTRANCE,
        DOLL_BEFORE_BELETH,
        DOLL_WHERE_HE_RISES,
        DOLL_ON_THE_WAY_TO_THE_COFFIN,
        BELETH
    }

    /**
     * @param atMillis since the beginning of the scene
     * @param turn see {@code CameraMoved}
     */
    @Builder(toBuilder = true)
    record Picture(
            int atMillis,
            Actor actor,
            int distance,
            int yaw,
            int pitch,
            int travelMillis,
            int stayMillis,
            int turn,
            int rise) {
        private Picture turning(int turn, int rise) {
            return toBuilder().turn(turn).rise(rise).build();
        }
    }

    static final List<Picture> OPENING = List.of(
            shot(0, Actor.DOLL_IN_THE_MIDDLE, 400, 75, -25, 0, 2_500),
            shot(0, Actor.DOLL_IN_THE_MIDDLE, 400, 75, -25, 0, 2_500),
            shot(300, Actor.DOLL_IN_THE_MIDDLE, 1_800, -45, -45, 5_000, 5_000),
            shot(5_200, Actor.DOLL_IN_THE_MIDDLE, 2_500, -120, -45, 5_000, 5_000),
            shot(10_100, Actor.DOLL_AT_THE_ENTRANCE, 2_200, 130, 0, 0, 1_500).turning(-20, 15),
            shot(11_500, Actor.DOLL_AT_THE_ENTRANCE, 2_300, 100, 0, 2_000, 4_500)
                    .turning(0, 10),
            shot(15_700, Actor.DOLL_WHERE_HE_RISES, 1_500, 210, 0, 0, 1_500),
            shot(15_700, Actor.DOLL_WHERE_HE_RISES, 900, 255, 0, 5_000, 6_500).turning(0, 10),
            shot(21_700, Actor.DOLL_WHERE_HE_RISES, 900, 255, 0, 0, 1_500).turning(0, 10),
            shot(22_700, Actor.DOLL_WHERE_HE_RISES, 1_000, 255, 0, 7_000, 17_000)
                    .turning(0, 25),
            shot(32_700, Actor.BELETH, 0, 270, -5, 0, 4_000),
            shot(36_200, Actor.BELETH, 800, 270, 10, 3_000, 6_000),
            shot(41_200, Actor.DOLL_BEFORE_BELETH, 100, 270, 15, 0, 5_000),
            shot(41_200, Actor.DOLL_BEFORE_BELETH, 100, 270, 15, 0, 5_000),
            shot(41_300, Actor.DOLL_BEFORE_BELETH, 100, 270, 15, 3_000, 6_000).turning(0, 5),
            shot(44_900, Actor.DOLL_BEFORE_BELETH, 700, 270, 20, 1_500, 8_000),
            shot(51_800, Actor.DOLL_BEFORE_BELETH, 40, 260, 0, 0, 4_000),
            shot(54_800, Actor.DOLL_BEFORE_BELETH, 40, 280, 0, 0, 4_000).turning(5, 0),
            shot(57_800, Actor.DOLL_BEFORE_BELETH, 5, 250, 5, 0, 13_000).turning(20, 15));

    static final List<Picture> END = List.of(
            shot(1_000, Actor.DOLL_BEFORE_BELETH, 400, 290, 25, 0, 10_000),
            shot(1_000, Actor.DOLL_BEFORE_BELETH, 400, 290, 25, 0, 10_000),
            shot(1_000, Actor.DOLL_BEFORE_BELETH, 400, 110, 25, 4_000, 10_000),
            shot(5_000, Actor.DOLL_BEFORE_BELETH, 400, 295, 25, 4_000, 5_000),
            shot(9_500, Actor.DOLL_BEFORE_BELETH, 400, 295, 10, 4_000, 11_000).turning(0, 25),
            shot(18_500, Actor.DOLL_BEFORE_BELETH, 250, 90, 25, 0, 1_000),
            shot(18_500, Actor.DOLL_BEFORE_BELETH, 250, 90, 25, 0, 10_000),
            shot(24_000, Actor.DOLL_ON_THE_WAY_TO_THE_COFFIN, 800, 180, 0, 0, 4_000)
                    .turning(0, 10),
            shot(24_000, Actor.DOLL_ON_THE_WAY_TO_THE_COFFIN, 800, 180, 0, 0, 4_000)
                    .turning(0, 10));

    private BelethFilm() {}

    private static Picture shot(
            int atMillis, Actor actor, int distance, int yaw, int pitch, int travelMillis, int stayMillis) {
        return new Picture(atMillis, actor, distance, yaw, pitch, travelMillis, stayMillis, 0, 0);
    }
}
