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
package app.l2nx.highfive.scripts.quests.Q00276_TotemOfTheHestui;

import app.l2nx.highfive.chat.NpcStringId;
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
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;

/**
 * Totem of the Hestui (276)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00276_TotemOfTheHestui implements Script {
    // NPC
    private static final int TANAPI = 30571;

    // Items
    private static final int LEATHER_PANTS = 29;
    private static final int KASHA_PARASITE = 1480;
    private static final int KASHA_CRYSTAL = 1481;
    private static final int TOTEM_OF_HESTUI = 1500;

    // Monsters
    private static final int KASHA_BEAR = 20479;
    private static final int KASHA_BEAR_TOTEM = 27044;
    private static final Duration TOTEM_STAYS = Duration.ofMinutes(10);

    // From so many parasites the totem spirit comes, with a roll of 100 at most so high
    private static final NavigableMap<Long, Integer> TOTEM_ROLLS =
            new TreeMap<>(Map.of(39L, 2, 49L, 10, 59L, 15, 69L, 20, 79L, 100));

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int NO_LIMIT = 0;
    private static final int GUIDE_ERRAND = 10_000_000;

    private static final int PURIFY_THE_BEARS = 1;
    private static final int BRING_THE_CRYSTAL = 2;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<CalledNpc> totems = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 276).items(KASHA_PARASITE, KASHA_CRYSTAL);

        quest.start(TANAPI)
                .requires(player -> player.getRace() == Race.ORC, "30571-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30571-01.htm")
                .offer("30571-02.htm")
                .accept("30571-03.htm");
        quest.talk(TANAPI).atStep(PURIFY_THE_BEARS).open("30571-04.html");
        quest.talk(TANAPI).atStep(BRING_THE_CRYSTAL).run(this::reward);

        // Also at the next step: who has lost the crystal since then wins it again.
        quest.kill(KASHA_BEAR)
                .atStep(PURIFY_THE_BEARS, BRING_THE_CRYSTAL)
                .byKiller()
                .run(this::purify);
        quest.kill(KASHA_BEAR_TOTEM)
                .atStep(PURIFY_THE_BEARS, BRING_THE_CRYSTAL)
                .byEveryMember()
                .run(this::takeTheCrystal);
    }

    private void purify(QuestKill kill) {
        final Player player = kill.player();
        if (items.has(player, KASHA_CRYSTAL)) {
            return;
        }

        final Map.Entry<Long, Integer> rolls = TOTEM_ROLLS.floorEntry(items.count(player, KASHA_PARASITE));
        final int roll = ClockBridge.random().nextInt(100);
        if ((rolls != null) && (roll <= rolls.getValue())) {
            callTheTotem(player);
        } else {
            items.collect(player, kill.npc(), KASHA_PARASITE, 1, NO_LIMIT);
        }
    }

    private void callTheTotem(Player player) {
        final Npc totem = spawns.spawn(KASHA_BEAR_TOTEM, player.getLocation());
        totems.of(totem).set(totem, player);
        timers.with(totem).after(TOTEM_STAYS, () -> {
            if (!totem.isDead()) {
                spawns.despawn(totem);
            }
        });
        items.takeAll(player, KASHA_PARASITE);
    }

    private void takeTheCrystal(QuestKill kill) {
        final Player player = kill.player();
        if (totems.of(kill.npc()).isCalledBy(player)
                && items.collect(player, kill.npc(), KASHA_CRYSTAL, 1, 1)
                && kill.progress().isAtStep(PURIFY_THE_BEARS)) {
            kill.progress().advanceQuietlyTo(BRING_THE_CRYSTAL);
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, KASHA_CRYSTAL)) {
            talk.open("30571-04.html");
            return;
        }

        items.reward(player, LEATHER_PANTS, 1);
        items.reward(player, TOTEM_OF_HESTUI, 1);
        talk.progress().finishRepeatable();
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open("30571-05.html");
    }
}
