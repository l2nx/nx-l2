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
package app.l2nx.highfive.scripts.ai.areas.StakatoNest.StakatoNestTeleporter;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00240_ImTheOnlyOneYouCanTrust.Q00240_ImTheOnlyOneYouCanTrust;
import app.l2nx.highfive.world.movement.Movements;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Kintaijin takes a player he trusts into the Stakato Nest, with the members of the party nearby.
 *
 * @author Charus
 */
@RequiredArgsConstructor
public final class StakatoNestTeleporter implements Script {
    private static final int KINTAIJIN = 32640;
    private static final int NEARBY = 1000;
    private static final Map<String, Location> PLACES = Map.of(
            "1", new Location(80456, -52322, -5640),
            "2", new Location(88718, -46214, -4640),
            "3", new Location(87464, -54221, -5120),
            "4", new Location(80848, -49426, -5128),
            "5", new Location(87682, -43291, -4128));

    private final Quests quests;
    private final Movements movements;
    private final Parties parties;

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks kintaijin = on.npc(KINTAIJIN)
                .talk(talk -> talk.open(
                        quests.of(talk.player(), Q00240_ImTheOnlyOneYouCanTrust.class)
                                        .isCompleted()
                                ? "32640.htm"
                                : "32640-no.htm"));
        PLACES.forEach((link, place) -> kintaijin.link(link, click -> send(click.player(), place)));
    }

    private void send(Player player, Location place) {
        // All are measured before the first of them moves.
        final List<Player> companions = parties.partyOf(player).stream()
                .filter(member -> (member != player) && isNearby(player, member))
                .toList();
        companions.forEach(member -> movements.teleportNear(member, place));
        movements.teleport(player, place);
    }

    private static boolean isNearby(Player player, Player member) {
        return !member.isDead()
                && (member.getInstanceId() == player.getInstanceId())
                && member.isInsideRadius3D(player, NEARBY);
    }
}
