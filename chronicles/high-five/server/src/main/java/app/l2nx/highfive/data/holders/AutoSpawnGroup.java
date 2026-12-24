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
package app.l2nx.highfive.data.holders;

import app.l2nx.highfive.util.StatSet;
import java.util.List;
import lombok.Builder;

/**
 * A spawn of {@code AutoSpawnHandler}. A negative delay selects the handler default; a {@code despawnDelaySeconds} of
 * 0 keeps the NPC until it dies, and {@code respawnDelaySeconds} is then its respawn after a kill.
 */
@Builder(toBuilder = true)
public record AutoSpawnGroup(
        int npcId,
        int count,
        int initialDelaySeconds,
        int respawnDelaySeconds,
        int despawnDelaySeconds,
        boolean broadcastSpawn,
        boolean randomSpawn,
        List<SpawnPoint> locations) {

    public AutoSpawnGroup {
        locations = List.copyOf(locations);
    }

    public static AutoSpawnGroup of(StatSet set, List<SpawnPoint> locations) {
        return AutoSpawnGroup.builder()
                .npcId(set.getInt("npcId"))
                .count(set.getInt("count"))
                .initialDelaySeconds(set.getInt("initialDelaySeconds"))
                .respawnDelaySeconds(set.getInt("respawnDelaySeconds"))
                .despawnDelaySeconds(set.getInt("despawnDelaySeconds"))
                .broadcastSpawn(set.getBoolean("broadcastSpawn"))
                .randomSpawn(set.getBoolean("randomSpawn"))
                .locations(locations)
                .build();
    }
}
