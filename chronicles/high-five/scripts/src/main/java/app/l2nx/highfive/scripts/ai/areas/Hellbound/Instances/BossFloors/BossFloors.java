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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.Instances.BossFloors;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Two floors of the Tower of Infinitum, where a party with seal breakers fights a boss: the fifth with the Demon Prince, the tenth with
 * Ranku.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class BossFloors implements Script {
    private static final int TEMPLATE_ID_DEMON_PRINCE = 142;
    private static final int TEMPLATE_ID_RANKU = 143;
    private static final int LEAST_LEVEL = 78;
    private static final int NEAR_THE_LEADER = 500;
    private static final String NO_PARTY = "gk-noparty.htm";
    private static final String NO_LEADER = "gk-noleader.htm";

    private static final List<Floor> FLOORS = List.of(
            Floor.builder()
                    .template(TEMPLATE_ID_DEMON_PRINCE)
                    .device(32748)
                    .boss(25540)
                    .sealBreaker(15515)
                    .entry(new Location(-22208, 277056, -8239))
                    .exit(new Location(-19024, 277122, -8256))
                    .cubic(32375)
                    .placeOfTheCubic(new Location(-22144, 278744, -8239))
                    .build(),
            Floor.builder()
                    .template(TEMPLATE_ID_RANKU)
                    .device(32752)
                    .boss(25542)
                    .sealBreaker(15516)
                    .entry(new Location(-19008, 277024, -15000))
                    .exit(new Location(-19008, 277122, -13376))
                    .cubic(32374)
                    .placeOfTheCubic(new Location(-19056, 278732, -15000))
                    .build());

    private final Reflections reflections;
    private final Parties parties;
    private final Items items;
    private final Movements movements;
    private final Spawns spawns;

    @Builder(toBuilder = true)
    private record Floor(
            int template,
            int device,
            int boss,
            int sealBreaker,
            Location entry,
            Location exit,
            int cubic,
            Location placeOfTheCubic) {}

    @Override
    public void register(ScriptRegistration on) {
        List.of(NO_PARTY, NO_LEADER).forEach(on::requirePage);
        for (Floor floor : FLOORS) {
            final ReflectionScope<Object> run = reflections.of(floor.template(), Object.class, Object::new);
            on.requireItem(floor.sealBreaker());
            on.npc(floor.device()).talk(talk -> enter(talk, floor, run));
            run.npc(on, floor.boss()).died(Reentries::lockRunOf).kill(kill -> end(kill.npc(), floor, run));
            run.npc(on, floor.cubic()).talk(talk -> leadOut(talk, floor, run));
        }
    }

    private void enter(Talk talk, Floor floor, ReflectionScope<Object> run) {
        final Player player = talk.player();
        if (!player.isGM()) {
            if (player.getParty() == null) {
                talk.open(NO_PARTY);
                return;
            }
            if (!parties.leadsParty(player)) {
                talk.open(NO_LEADER);
                return;
            }
        }

        final List<Player> party = parties.partyOf(player);
        final EntryOutcome outcome = run.enterTogether(
                player,
                party,
                floor.entry(),
                _ -> true,
                EntryRule.fromLevel(LEAST_LEVEL),
                EntryRule.near(NEAR_THE_LEADER),
                EntryRule.meeting(
                        member -> items.has(member, floor.sealBreaker()),
                        MessageKey.C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED));
        if (outcome == EntryOutcome.NEW) {
            party.forEach(member -> items.take(member, floor.sealBreaker(), 1));
        }
    }

    private void end(Npc boss, Floor floor, ReflectionScope<Object> run) {
        run.setExit(boss, floor.exit());
        run.endIn(boss, GameSettings.REFLECTION.get().closesAfter());
        run.closeOnceEmpty(boss);
        spawns.spawn(floor.cubic(), floor.placeOfTheCubic(), boss.getInstanceId());
    }

    private void leadOut(Talk talk, Floor floor, ReflectionScope<Object> run) {
        run.release(talk.npc(), talk.player());
        movements.teleportNear(talk.player(), floor.exit());
    }
}
