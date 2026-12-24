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
package app.l2nx.highfive.scripts.quests.Q00699_GuardianOfTheSkies;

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
 * Guardian of the Skies
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00699_GuardianOfTheSkies implements Script {
    // NPC
    private static final int LEKON = 32557;

    // Monsters
    private static final int VALDSTONE = 25623;
    private static final Map<Integer, Double> VULTURE_RIDERS = Map.of(
            22614, 0.840, // Vulture Rider lvl 1
            22615, 0.857, // Vulture Rider lvl 2
            25633, 0.719); // Vulture Rider lvl 3

    // Item
    private static final int VULTURES_GOLDEN_FEATHER = 13871;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int FEATHER_ADENA = 1500;
    private static final int BONUS = 8335;
    private static final int BONUS_ABOVE = 10;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 699).items(VULTURES_GOLDEN_FEATHER);

        quest.start(LEKON)
                .requires(this::isReady, "32557-02.htm")
                .offer("32557-01.htm")
                .pages("32557-03.htm")
                .accept("32557-04.htm");
        quest.talk(LEKON).atStep(HUNT).run(this::pay);
        quest.link(LEKON, "32557-08.html").atStep(HUNT).open();
        quest.link(LEKON, "32557-09.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("32557-09.html");
        });

        quest.kill(VALDSTONE).atStep(HUNT).byKiller().run(this::collectFromValdstone);
        VULTURE_RIDERS.forEach(
                (rider, chance) -> quest.kill(rider).atStep(HUNT).byKiller().run(kill -> collect(kill, chance)));
    }

    private boolean isReady(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q10273_GoodDayToFly.class).isCompleted();
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), VULTURES_GOLDEN_FEATHER, 1, NO_LIMIT, chance);
    }

    private void collectFromValdstone(QuestKill kill) {
        final int roll = ClockBridge.random().nextInt(1000);
        final int least;
        if (roll < 215) {
            least = 90;
        } else if (roll < 446) {
            least = 80;
        } else if (roll < 715) {
            least = 70;
        } else {
            least = 60;
        }

        final int feathers = least + ClockBridge.random().nextInt(10);
        items.collect(kill.player(), kill.npc(), VULTURES_GOLDEN_FEATHER, feathers, NO_LIMIT);
    }

    private void pay(QuestTalk talk) {
        final long feathers = items.count(talk.player(), VULTURES_GOLDEN_FEATHER);
        if (feathers == 0) {
            talk.open("32557-05.html");
            return;
        }

        final boolean bonus = feathers > BONUS_ABOVE;
        items.rewardAdena(talk.player(), (feathers * FEATHER_ADENA) + (bonus ? BONUS : 0));
        items.takeAll(talk.player(), VULTURES_GOLDEN_FEATHER);
        talk.open(bonus ? "32557-07.html" : "32557-06.html");
    }
}
