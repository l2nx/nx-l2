/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.scripts.ai.bosses.Valakas;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.message.view.CameraMoved;
import java.util.List;
import lombok.Builder;

/** What the camera shows when Valakas comes and when he dies. */
final class ValakasFilm {
    /**
     * @param atMillis since the beginning of the scene
     * @param turn see {@code CameraMoved}
     */
    @Builder(toBuilder = true)
    record Picture(
            int atMillis, int distance, int yaw, int pitch, int travelMillis, int stayMillis, int turn, int rise) {
        private Picture turning(int turn, int rise) {
            return toBuilder().turn(turn).rise(rise).build();
        }

        CameraMoved of(Npc valakas) {
            return CameraMoved.of(valakas, distance, yaw, pitch, travelMillis, stayMillis)
                    .turning(turn, rise)
                    .inWidescreen();
        }
    }

    static final List<Picture> COMING = List.of(
            shot(1_700, 1_800, 180, -1, 1_500, 10_000),
            shot(3_200, 1_300, 180, -5, 3_000, 10_000).turning(0, -5),
            shot(6_500, 500, 180, -8, 600, 10_000).turning(0, 60),
            shot(9_400, 800, 180, -8, 2_700, 10_000).turning(0, 30),
            shot(12_100, 200, 250, 70, 0, 10_000).turning(30, 80),
            shot(12_430, 1_100, 250, 70, 2_500, 10_000).turning(30, 80),
            shot(15_430, 700, 150, 30, 0, 10_000).turning(-10, 60),
            shot(16_830, 1_200, 150, 20, 2_900, 10_000).turning(-10, 30),
            shot(23_530, 750, 170, -10, 3_400, 4_000).turning(10, -15));

    static final List<Picture> END = List.of(
            shot(300, 2_000, 130, -1, 0, 10_000),
            shot(600, 1_100, 210, -5, 3_000, 10_000).turning(-13, 0),
            shot(3_800, 1_300, 200, -8, 3_000, 10_000).turning(0, 15),
            shot(8_200, 1_000, 190, 0, 500, 10_000).turning(0, 10),
            shot(8_700, 1_700, 120, 0, 2_500, 10_000).turning(12, 40),
            shot(13_300, 1_700, 20, 0, 700, 10_000).turning(10, 10),
            shot(14_000, 1_700, 10, 0, 1_000, 10_000).turning(20, 70),
            shot(16_500, 1_700, 10, 0, 300, 250).turning(20, -20));

    private ValakasFilm() {}

    private static Picture shot(int atMillis, int distance, int yaw, int pitch, int travelMillis, int stayMillis) {
        return new Picture(atMillis, distance, yaw, pitch, travelMillis, stayMillis, 0, 0);
    }
}
