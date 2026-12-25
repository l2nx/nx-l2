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
package app.l2nx.highfive.scripts.ai.areas.IsleOfPrayer;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * The monsters of the isle of prayer leave shards of the seeds of evil.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class IsleOfPrayer implements Script {
    private static final int YELLOW = 9593;
    private static final int GREEN = 9594;
    private static final int BLUE = 9595;
    private static final int RED = 9596;
    private static final int ALWAYS = 10_000;

    private static final Map<Integer, Shard> SHARDS = Map.ofEntries(
            Map.entry(22257, new Shard(YELLOW, 2088)),
            Map.entry(22258, new Shard(YELLOW, 2148)),
            Map.entry(22259, new Shard(YELLOW, 2643)),
            Map.entry(22260, new Shard(YELLOW, 2293)),
            Map.entry(22261, new Shard(GREEN, 1172)),
            Map.entry(22262, new Shard(GREEN, 1174)),
            Map.entry(22263, new Shard(GREEN, 1404)),
            Map.entry(22264, new Shard(GREEN, 1208)),
            Map.entry(22265, new Shard(RED, 576)),
            Map.entry(22266, new Shard(RED, 494)),
            Map.entry(22267, new Shard(RED, 771)),
            Map.entry(22268, new Shard(BLUE, 988)),
            Map.entry(22269, new Shard(BLUE, 996)),
            Map.entry(22270, new Shard(BLUE, 1009)),
            Map.entry(22271, new Shard(BLUE, 1009)));

    private final Drops drops;

    /** @param chance of {@link #ALWAYS} */
    private record Shard(int itemId, int chance) {}

    @Override
    public void register(ScriptRegistration on) {
        SHARDS.forEach((monsterId, shard) -> on.npc(monsterId).kill(kill -> {
            if (ClockBridge.random().nextInt(ALWAYS) < shard.chance) {
                drops.drop(kill.npc(), kill.player(), shard.itemId, 1);
            }
        }));
    }
}
