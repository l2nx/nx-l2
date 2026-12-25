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
package app.l2nx.highfive.scripts.quests.lordship;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.PartyDraw;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Hunts of a lord for a {@link Ringleader}. */
@Component
@RequiredArgsConstructor
public class Ringleaders {
    /** One follower of so many brings the ringleader. */
    private static final int FOLLOWERS_FOR_ONE = 9;

    private static final Duration STAY = Duration.ofMinutes(5);

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    public void hunt(ScriptRegistration on, QuestRegistration quest, Ringleader ringleader) {
        quest.kill(ringleader.followers().stream().mapToInt(Integer::intValue).toArray())
                .atStep(ringleader.huntStep(), ringleader.reportStep())
                .byKiller()
                .run(kill -> provoke(kill, ringleader));
        on.npc(ringleader.npcId()).kill(kill -> takeTheTrophy(kill, ringleader));
    }

    private void provoke(QuestKill kill, Ringleader ringleader) {
        if (items.has(kill.player(), ringleader.trophy())
                || (ClockBridge.random().nextInt(FOLLOWERS_FOR_ONE) != 0)) {
            return;
        }

        final Npc called = spawns.spawnNear(ringleader.npcId(), kill.npc().getLocation());
        calls.of(called).set(called, kill.player());
        timers.with(called).after(STAY, () -> {
            // The kill is told a while after the death.
            if (!called.isDead()) {
                spawns.despawn(called);
            }
        });
    }

    /** It belongs to who has called the ringleader, whoever of the party has struck the last blow. */
    private void takeTheTrophy(Kill kill, Ringleader ringleader) {
        final CalledNpc call = calls.of(kill.npc());
        final Player hunter =
                PartyDraw.draw(kill.player(), kill.npc(), member -> member.isOnline() && call.isCalledBy(member));
        if (hunter == null) {
            return;
        }

        final QuestProgress progress = quests.of(hunter, ringleader.quest());
        if (!progress.isAtStep(ringleader.huntStep(), ringleader.reportStep())) {
            return;
        }

        if (!items.has(hunter, ringleader.trophy())) {
            items.give(hunter, ringleader.trophy(), 1);
        }
        if (progress.isAtStep(ringleader.huntStep())) {
            progress.advanceTo(ringleader.reportStep());
        }
    }
}
