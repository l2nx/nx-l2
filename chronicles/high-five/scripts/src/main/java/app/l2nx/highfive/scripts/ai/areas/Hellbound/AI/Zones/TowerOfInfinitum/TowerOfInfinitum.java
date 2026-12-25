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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TowerOfInfinitum;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.movement.Movements;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * A party with the pass climbs the tower of Infinitum, and its leader moves it from floor to floor.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class TowerOfInfinitum implements Script {
    private static final int JERIAN = 32302;
    private static final int LEVEL_OF_THE_TOWER = 10;
    private static final int PASS = 2357;
    private static final int NEAR_JERIAN = 300;
    private static final Location ENTRANCE = new Location(-22204, 277056, -15023);
    private static final int NEAR_A_DEVICE = 1000;
    private static final int HEIGHT_OF_A_FLOOR = 100;

    private static final Map<Integer, Ways> DEVICES = Map.of(
            32745, new Ways(new Location(-22208, 277122, -13376), null),
            32746, new Ways(new Location(-22208, 277106, -11648), new Location(-22208, 277074, -15040)),
            32747, new Ways(new Location(-22208, 277120, -9920), new Location(-22208, 277120, -13376)),
            32748, new Ways(new Location(-19024, 277126, -8256), new Location(-22208, 277106, -11648)),
            32749, new Ways(new Location(-19024, 277106, -9920), new Location(-22208, 277122, -9920)),
            32750, new Ways(new Location(-19008, 277100, -11648), new Location(-19024, 277122, -8256)),
            32751, new Ways(new Location(-19008, 277100, -13376), new Location(-19008, 277106, -9920)),
            32752, new Ways(new Location(14602, 283179, -7500), new Location(-19008, 277100, -11648)));

    private final Hellbound hellbound;
    private final Movements movements;
    private final Parties parties;

    /** @param down {@code null} on the lowest floor */
    private record Ways(Location up, Location down) {}

    @Override
    public void register(ScriptRegistration on) {
        on.npc(JERIAN).link("enter", this::enter);
        DEVICES.forEach((deviceId, ways) -> {
            on.npc(deviceId).link("up", click -> move(click, ways.up));
            if (ways.down != null) {
                on.npc(deviceId).link("down", click -> move(click, ways.down));
            }
        });
        List.of("32302-02.htm", "32302-02a.htm", "32302-02b.htm", "gk-noparty.htm", "gk-noreq.htm")
                .forEach(on::requirePage);
    }

    private void enter(Click click) {
        final Player leader = click.player();
        if (hellbound.level() < LEVEL_OF_THE_TOWER) {
            click.open("32302-02b.htm");
        } else if ((leader.getParty() == null) || !parties.leadsParty(leader)) {
            click.open("32302-02a.htm");
        } else if (!parties.partyOf(leader).stream().allMatch(member -> mayEnter(member, click.npc()))) {
            click.open("32302-02.htm");
        } else {
            moveTheParty(leader, ENTRANCE);
        }
    }

    private static boolean mayEnter(Player member, Npc jerian) {
        return LocationUtil.checkIfInRange(NEAR_JERIAN, member, jerian, true) && member.isAffectedBySkill(PASS);
    }

    private void move(Click click, Location floor) {
        final Player leader = click.player();
        if (leader.getParty() == null) {
            click.open("gk-noparty.htm");
        } else if (!parties.leadsParty(leader)
                || !parties.partyOf(leader).stream().allMatch(member -> isOnTheFloorOf(member, click.npc()))) {
            click.open("gk-noreq.htm");
        } else {
            moveTheParty(leader, floor);
        }
    }

    private static boolean isOnTheFloorOf(Player member, Npc device) {
        return LocationUtil.checkIfInRange(NEAR_A_DEVICE, member, device, false)
                && (Math.abs(member.getZ() - device.getZ()) <= HEIGHT_OF_A_FLOOR);
    }

    private void moveTheParty(Player leader, Location place) {
        parties.partyOf(leader).forEach(member -> movements.teleportNear(member, place));
    }
}
