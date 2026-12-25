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
package app.l2nx.highfive.scripts.ai.areas.PaganTemple.PaganTeleporters;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.world.movement.Movements;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The gatekeepers of the Pagan Temple open its doors, which close by themselves, and the mirrors of Triol lead through
 * it.
 *
 * @author Plim
 */
@RequiredArgsConstructor
public final class PaganTeleporters implements Script {
    private static final int OUTSIDE_THE_TEMPLE = 32034;
    private static final int INSIDE_THE_TEMPLE = 32035;
    private static final int OUTSIDE_THE_SANCTUARY = 32036;
    private static final int INSIDE_THE_SANCTUARY = 32037;
    private static final int MIRROR_TO_THE_TEMPLE = 32039;
    private static final int MIRROR_OUT_OF_THE_TEMPLE = 32040;

    private static final List<Integer> DOOR_OF_THE_TEMPLE = List.of(19160001);
    private static final List<Integer> DOORS_OF_THE_SANCTUARY = List.of(19160010, 19160011);

    private static final Location IN_THE_TEMPLE = new Location(-12766, -35840, -10856);
    private static final Location OUT_OF_THE_TEMPLE = new Location(36640, -51218, 718);

    private static final int VISITORS_MARK = 8064;
    private static final int FADED_VISITORS_MARK = 8065;
    private static final int PAGANS_MARK = 8067;

    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(OUTSIDE_THE_TEMPLE).talk(this::letIntoTheTemple);
        on.npc(INSIDE_THE_TEMPLE).talk(talk -> open(talk, DOOR_OF_THE_TEMPLE, "FadedMark.htm"));
        on.npc(OUTSIDE_THE_SANCTUARY).talk(this::letIntoTheSanctuary);
        on.npc(INSIDE_THE_SANCTUARY).talk(talk -> open(talk, DOORS_OF_THE_SANCTUARY, "FadedMark.htm"));
        on.npc(MIRROR_TO_THE_TEMPLE).firstTalk(talk -> movements.teleport(talk.player(), IN_THE_TEMPLE));
        on.npc(MIRROR_OUT_OF_THE_TEMPLE).firstTalk(talk -> movements.teleport(talk.player(), OUT_OF_THE_TEMPLE));
    }

    private void letIntoTheTemple(Talk talk) {
        final Player player = talk.player();
        if (items.has(player, VISITORS_MARK)
                || items.has(player, FADED_VISITORS_MARK)
                || items.has(player, PAGANS_MARK)) {
            open(talk, DOOR_OF_THE_TEMPLE, "FadedMark.htm");
        } else {
            talk.open("noItem.htm");
        }
    }

    private void letIntoTheSanctuary(Talk talk) {
        if (items.has(talk.player(), PAGANS_MARK)) {
            open(talk, DOORS_OF_THE_SANCTUARY, "openDoor.htm");
        } else {
            talk.open("noMark.htm");
        }
    }

    private static void open(Talk talk, List<Integer> doors, String page) {
        // An open one keeps its time: a click on a double door would make it longer.
        doors.stream().map(Doors::get).filter(door -> !door.isOpen()).forEach(Doors::open);
        talk.open(page);
    }
}
