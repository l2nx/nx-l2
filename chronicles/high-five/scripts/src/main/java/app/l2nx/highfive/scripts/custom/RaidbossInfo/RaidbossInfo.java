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
package app.l2nx.highfive.scripts.custom.RaidbossInfo;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * @author Kerberos, Nyaran
 */
@RequiredArgsConstructor
public final class RaidbossInfo implements Script {
    private static final int[] GUILDSMEN = Stream.of(
                    IntStream.of(31729, 31732, 31733, 31734, 31738),
                    IntStream.rangeClosed(31775, 31841),
                    IntStream.rangeClosed(32337, 32340))
            .flatMapToInt(ids -> ids)
            .toArray();

    private final RaidBossSpawnManager bosses;

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks guildsmen = on.npc(GUILDSMEN)
                .talk(talk -> talk.open("info.htm"))
                .pages(
                        "level20.htm",
                        "level30.htm",
                        "level40.htm",
                        "level50.htm",
                        "level60.htm",
                        "level70.htm",
                        "level80.htm");
        for (int boss : bosses.bossIds()) {
            guildsmen.link(String.valueOf(boss), click -> showTheWay(click.player(), boss));
        }
    }

    private void showTheWay(Player player, int boss) {
        final Location place = bosses.placeOf(boss);
        if (place != null) {
            Radar.mark(player, place.getX(), place.getY(), place.getZ());
        }
    }
}
