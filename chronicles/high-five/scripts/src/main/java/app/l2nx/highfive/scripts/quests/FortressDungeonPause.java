/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.script.ServerValue;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** After a run the dungeon under a fortress is closed for everybody, whoever was in it. */
public final class FortressDungeonPause {
    static final Duration LENGTH = Duration.ofHours(4);

    /** By the template of the dungeon: 22 to 42 of Awl under Foot, 80 to 100 of Light within the Darkness. */
    private static final Map<Integer, ServerValue> ENDS = IntStream.concat(
                    IntStream.rangeClosed(22, 42), IntStream.rangeClosed(80, 100))
            .boxed()
            .collect(Collectors.toUnmodifiableMap(
                    template -> template, template -> ServerValue.named("FortressDungeonPause", "endOf" + template)));

    private FortressDungeonPause() {}

    public static void begin(int templateId) {
        ENDS.get(templateId).set(ClockBridge.wallMillis() + LENGTH.toMillis());
    }

    public static boolean isOn(int templateId) {
        return ENDS.get(templateId).get() > ClockBridge.wallMillis();
    }
}
