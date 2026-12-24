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
package app.l2nx.highfive.scripts.quests.Q00701_ProofOfExistence;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly.Q10273_GoodDayToFly;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Proof of Existence (701)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00701_ProofOfExistence implements Script {
    // NPC
    private static final int ARTIUS = 32559;

    // Items
    private static final int DEADMANS_REMAINS = 13875;
    private static final int BANSHEE_QUEENS_EYE = 13876;

    // Monsters
    private static final int ENIRA = 25625;
    private static final Map<Integer, Double> FLOATING_DEAD = Map.of(
            22606, 0.518, // Floating Skull
            22607, 0.858, // Floating Skull
            22608, 0.482, // Floating Zombie
            22609, 0.466, // Floating Zombie
            25629, 0.735, // Floating Skull (Enira's Evil Spirit)
            25630, 0.391); // Floating Zombie (Enira's Evil Spirit)

    // Misc
    private static final int MIN_LEVEL = 78;
    private static final int REMAINS_ADENA = 2500;
    private static final int EYE_ADENA = 50000;
    private static final int EYE_BONUS = 23835;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 701).items(DEADMANS_REMAINS, BANSHEE_QUEENS_EYE);

        quest.start(ARTIUS)
                .requires(this::isReady, "32559-02.htm")
                .offer("32559-01.htm")
                .pages("32559-03.htm")
                .accept("32559-04.htm");
        quest.talk(ARTIUS).atStep(HUNT).run(this::pay);
        quest.link(ARTIUS, "32559-08.html").atStep(HUNT).open();
        quest.link(ARTIUS, "32559-09.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("32559-09.html");
        });

        quest.kill(ENIRA).atStep(HUNT).byRandomMember().run(this::collectFromEnira);
        FLOATING_DEAD.forEach((monster, chance) ->
                quest.kill(monster).atStep(HUNT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private boolean isReady(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q10273_GoodDayToFly.class).isCompleted();
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), DEADMANS_REMAINS, 1, NO_LIMIT, chance);
    }

    private void collectFromEnira(QuestKill kill) {
        final int roll = ClockBridge.random().nextInt(1000);
        final int eyes;
        if (roll < 708) {
            eyes = 1 + ClockBridge.random().nextInt(2);
        } else if (roll < 978) {
            eyes = 3 + ClockBridge.random().nextInt(3);
        } else if (roll < 994) {
            eyes = 6 + ClockBridge.random().nextInt(4);
        } else if (roll < 998) {
            eyes = 10 + ClockBridge.random().nextInt(4);
        } else {
            eyes = 14 + ClockBridge.random().nextInt(5);
        }

        items.collect(kill.player(), kill.npc(), BANSHEE_QUEENS_EYE, eyes, NO_LIMIT);
    }

    private void pay(QuestTalk talk) {
        final long remains = items.count(talk.player(), DEADMANS_REMAINS);
        final long eyes = items.count(talk.player(), BANSHEE_QUEENS_EYE);
        if ((remains == 0) && (eyes == 0)) {
            talk.open("32559-05.html");
            return;
        }

        final long eyesAdena = eyes > 0 ? (eyes * EYE_ADENA) + EYE_BONUS : 0;
        items.rewardAdena(talk.player(), (remains * REMAINS_ADENA) + eyesAdena);
        items.takeAll(talk.player(), DEADMANS_REMAINS, BANSHEE_QUEENS_EYE);
        talk.open(eyes > 0 ? "32559-07.html" : "32559-06.html");
    }
}
