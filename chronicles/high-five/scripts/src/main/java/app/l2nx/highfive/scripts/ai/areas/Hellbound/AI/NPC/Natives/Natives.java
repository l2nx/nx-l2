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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Natives;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The natives of Hellbound: they starve while the island is poor, a traitor opens the town for marks, and slaves are bought free.
 *
 * @author DS, GKR
 */
@RequiredArgsConstructor
public final class Natives implements Script {
    private static final int NATIVE = 32362;
    private static final int INSURGENT = 32363;
    private static final int TRAITOR = 32364;
    private static final int SLAVE = 32357;

    private static final int LEVEL_OF_PLENTY = 6;
    private static final Duration UNTIL_IT_STARVES = Duration.ofMinutes(10);

    private static final int MARK_OF_BETRAYAL = 9676;
    private static final int PRICE_OF_THE_TOWN = 10;
    private static final int TRUST_LOST_BY_TREASON = 50;
    private static final List<Integer> GATE_OF_THE_TOWN = List.of(19250003, 19250004);

    private static final int LEVEL_OF_FREEDOM = 9;
    private static final int DARIONS_BADGE = 9674;
    private static final int PRICE_OF_FREEDOM = 5;
    private static final int TRUST_FOR_FREEDOM = 100;
    private static final Duration UNTIL_THE_SLAVE_LEAVES = Duration.ofSeconds(3);

    private final Items items;
    private final Hellbound hellbound;
    private final Speech speech;
    private final Timers timers;
    private final Death death;
    private final Spawns spawns;

    private final ScriptState<Slave> slaves = ScriptState.of(Slave.class, Slave::new);

    private static final class Slave {
        private boolean free;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(NATIVE)
                .firstTalk(talk -> talk.open(isPlenty() ? "32362-01.htm" : "32362.htm"))
                .spawn(this::starve);
        on.npc(INSURGENT).firstTalk(talk -> talk.open(isPlenty() ? "32363-01.htm" : "32363.htm"));
        on.npc(TRAITOR).link("open_door", this::openTheTown);
        on.npc(SLAVE).firstTalk(this::greetBySlave).link("FreeSlaves", this::buyFree);
    }

    private boolean isPlenty() {
        return hellbound.level() >= LEVEL_OF_PLENTY;
    }

    private void starve(Npc one) {
        if (!isPlenty()) {
            timers.with(one).after(UNTIL_IT_STARVES, () -> {
                speech.say(one, NpcStringId.HUN_HUNGRY);
                death.kill(one, null);
            });
        }
    }

    private void openTheTown(Click click) {
        final Player player = click.player();
        if (!items.take(player, MARK_OF_BETRAYAL, PRICE_OF_THE_TOWN)) {
            click.open(items.has(player, MARK_OF_BETRAYAL) ? "32364-01.htm" : "32364-02.htm");
            return;
        }
        speech.say(click.npc(), NpcStringId.ALRIGHT_NOW_LEODAS_IS_YOURS);
        hellbound.addTrust(-TRUST_LOST_BY_TREASON);
        // They close by themselves, by the time of their data.
        GATE_OF_THE_TOWN.forEach(door -> Doors.open(Doors.get(door)));
    }

    private void greetBySlave(Talk talk) {
        final int level = hellbound.level();
        if (level == LEVEL_OF_FREEDOM) {
            talk.open(slaves.of(talk.npc()).free ? "32357-02.htm" : "32357-01.htm");
        } else {
            talk.open(level < LEVEL_OF_FREEDOM ? "32357-01a.htm" : "32357-01b.htm");
        }
    }

    private void buyFree(Click click) {
        final Npc slave = click.npc();
        if (slaves.of(slave).free) {
            return;
        }
        if (!items.take(click.player(), DARIONS_BADGE, PRICE_OF_FREEDOM)) {
            click.open("32357-02a.htm");
            return;
        }
        slaves.of(slave).free = true;
        hellbound.addTrust(TRUST_FOR_FREEDOM);
        click.open("32357-02.htm");
        timers.with(slave).after(UNTIL_THE_SLAVE_LEAVES, () -> spawns.despawn(slave));
    }
}
