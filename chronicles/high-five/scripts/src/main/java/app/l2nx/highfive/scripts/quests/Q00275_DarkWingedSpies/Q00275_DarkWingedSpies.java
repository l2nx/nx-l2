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
package app.l2nx.highfive.scripts.quests.Q00275_DarkWingedSpies;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Dark Winged Spies (275)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00275_DarkWingedSpies implements Script {
    // NPC
    private static final int NERUGA_CHIEF_TANTUS = 30567;

    // Items
    private static final int DARKWING_BAT_FANG = 1478;
    private static final int VARANGKAS_PARASITE = 1479;

    // Monsters
    private static final int DARKWING_BAT = 20316;
    private static final int VARANGKAS_TRACKER = 27043;
    private static final Duration TRACKER_STAYS = Duration.ofMinutes(10);

    // Misc
    private static final int MIN_LEVEL = 11;
    private static final int FANG_PRICE = 60;
    private static final int MAX_BAT_FANG_COUNT = 70;
    private static final int TRACKER_PERCENT = 10;

    private static final int COLLECT_THE_FANGS = 1;
    private static final int BRING_THE_FANGS = 2;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final NpcAi ai;

    private final ScriptState<CalledNpc> trackers = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 275).items(DARKWING_BAT_FANG, VARANGKAS_PARASITE);

        quest.start(NERUGA_CHIEF_TANTUS)
                .requires(player -> player.getRace() == Race.ORC, "30567-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30567-01.htm")
                .offer("30567-02.htm")
                .accept("30567-03.htm");
        quest.talk(NERUGA_CHIEF_TANTUS).atStep(COLLECT_THE_FANGS).open("30567-04.html");
        quest.talk(NERUGA_CHIEF_TANTUS).atStep(BRING_THE_FANGS).run(this::payForTheFangs);

        // Also at the next step: who has lost fangs since then finds them again.
        quest.kill(DARKWING_BAT)
                .atStep(COLLECT_THE_FANGS, BRING_THE_FANGS)
                .byKiller()
                .run(this::takeAFang);
        quest.kill(VARANGKAS_TRACKER)
                .atStep(COLLECT_THE_FANGS, BRING_THE_FANGS)
                .byEveryMember()
                .run(this::takeTheTrackersFangs);

        on.npc(VARANGKAS_TRACKER).sees(this::attackWhoComes);
    }

    private void takeAFang(QuestKill kill) {
        final Player player = kill.player();
        final long held = items.count(player, DARKWING_BAT_FANG);
        if (items.collect(player, kill.npc(), DARKWING_BAT_FANG, 1, MAX_BAT_FANG_COUNT)) {
            complete(kill);
        } else if ((held > 10) && (held < 66) && (ClockBridge.random().nextInt(100) < TRACKER_PERCENT)) {
            callATracker(player);
        }
    }

    private void callATracker(Player player) {
        final Npc tracker = spawns.spawn(VARANGKAS_TRACKER, player.getLocation());
        trackers.of(tracker).set(tracker, player);
        timers.with(tracker).after(TRACKER_STAYS, () -> {
            if (!tracker.isDead()) {
                spawns.despawn(tracker);
            }
        });
        items.give(player, VARANGKAS_PARASITE, 1);
    }

    private void takeTheTrackersFangs(QuestKill kill) {
        final Player player = kill.player();
        if (!trackers.of(kill.npc()).isCalledBy(player)
                || (items.count(player, DARKWING_BAT_FANG) >= 66)
                || !items.has(player, VARANGKAS_PARASITE)) {
            return;
        }

        if (items.collect(player, kill.npc(), DARKWING_BAT_FANG, 5, MAX_BAT_FANG_COUNT)) {
            complete(kill);
        }
        items.takeAll(player, VARANGKAS_PARASITE);
    }

    private void complete(QuestKill kill) {
        if (kill.progress().isAtStep(COLLECT_THE_FANGS)) {
            kill.progress().advanceQuietlyTo(BRING_THE_FANGS);
        }
    }

    private void attackWhoComes(Sight sight) {
        if (sight.seen() instanceof Player player) {
            ai.attack(sight.npc(), player, 1);
        }
    }

    private void payForTheFangs(QuestTalk talk) {
        final Player player = talk.player();
        final long fangs = items.count(player, DARKWING_BAT_FANG);
        if (fangs < MAX_BAT_FANG_COUNT) {
            talk.open("30567-04.html");
            return;
        }

        items.rewardAdena(player, fangs * FANG_PRICE);
        talk.progress().finishRepeatable();
        talk.open("30567-05.html");
    }
}
