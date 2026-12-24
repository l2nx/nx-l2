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
package app.l2nx.highfive.scripts.ai.others.TeleportToUndergroundColiseum;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Paddies and the Coliseum Helper lead into the Underground Coliseum, the helper and the arena managers lead back to
 * Fantasy Isle.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class TeleportToUndergroundColiseum implements Script {
    private static final int COLISEUM_HELPER = 32491;
    private static final int PADDIES = 32378;
    private static final int[] MANAGERS = {32377, 32513, 32514, 32515, 32516};

    private static final List<Location> COLISEUM = List.of(
            new Location(-81896, -49589, -10352),
            new Location(-82271, -49196, -10352),
            new Location(-81886, -48784, -10352),
            new Location(-81490, -49167, -10352));

    private static final List<Location> FANTASY_ISLE = List.of(
            new Location(-59161, -56954, -2036),
            new Location(-59155, -56831, -2036),
            new Location(-59299, -56955, -2036),
            new Location(-59224, -56837, -2036),
            new Location(-59134, -56899, -2036));

    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(COLISEUM_HELPER, PADDIES).talk(talk -> leadToOneOf(talk.player(), COLISEUM));
        on.npc(MANAGERS)
                .talk(talk -> leadToOneOf(talk.player(), FANTASY_ISLE))
                .link("return", click -> leadToOneOf(click.player(), FANTASY_ISLE));
        on.npc(COLISEUM_HELPER).link("return", click -> leadToOneOf(click.player(), FANTASY_ISLE));
    }

    private void leadToOneOf(Player player, List<Location> places) {
        movements.teleport(player, places.get(ClockBridge.random().nextInt(places.size())), 0);
    }
}
