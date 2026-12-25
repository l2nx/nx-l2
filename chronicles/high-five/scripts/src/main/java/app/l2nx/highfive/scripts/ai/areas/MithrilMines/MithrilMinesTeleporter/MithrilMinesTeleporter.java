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
package app.l2nx.highfive.scripts.ai.areas.MithrilMines.MithrilMinesTeleporter;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.world.movement.Movements;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * The teleport crystals of the mithril mines.
 *
 * @author Charus
 */
@RequiredArgsConstructor
public final class MithrilMinesTeleporter implements Script {
    private static final int TELEPORT_CRYSTAL = 32652;

    /** Three crystals of one kind: only the place tells which page one has. */
    private static final Map<String, Location> CRYSTALS = Map.of(
            "32652-01.htm", new Location(173147, -173762, 3480),
            "32652-02.htm", new Location(181941, -174614, -3568),
            "32652-03.htm", new Location(179560, -182956, -256));

    private static final Map<String, Location> PLACES = Map.of(
            "1", new Location(171946, -173352, 3440),
            "2", new Location(175499, -181586, -904),
            "3", new Location(173462, -174011, 3480),
            "4", new Location(179299, -182831, -224),
            "5", new Location(178591, -184615, -360),
            "6", new Location(175499, -181586, -904));

    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks crystals = on.npc(TELEPORT_CRYSTAL).firstTalk(this::welcome);
        PLACES.forEach((link, place) -> crystals.link(link, click -> movements.teleport(click.player(), place)));
    }

    private void welcome(Talk talk) {
        CRYSTALS.forEach((page, crystal) -> {
            if (talk.npc().isInsideRadius2D(crystal, Npc.INTERACTION_DISTANCE)) {
                talk.open(page);
            }
        });
    }
}
