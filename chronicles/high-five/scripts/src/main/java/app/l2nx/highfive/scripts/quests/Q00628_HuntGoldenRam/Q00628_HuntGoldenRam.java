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
package app.l2nx.highfive.scripts.quests.Q00628_HuntGoldenRam;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Hunt of the Golden Ram Mercenary Force (628)
 * @author netvirus, Zoey76
 */
@RequiredArgsConstructor
public final class Q00628_HuntGoldenRam implements Script {
    // NPCs
    private static final int KAHMAN = 31554;

    // Items
    private static final int GOLDEN_RAM_BADGE_RECRUIT = 7246;
    private static final int GOLDEN_RAM_BADGE_SOLDIER = 7247;
    private static final int SPLINTER_STAKATO_CHITIN = 7248;
    private static final int NEEDLE_STAKATO_CHITIN = 7249;

    // Misc
    private static final int REQUIRED_ITEM_COUNT = 100;
    private static final int MIN_LEVEL = 66;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_SPLINTER_CHITIN = Map.of(
            21508, 0.5, // splinter_stakato
            21509, 0.43, // splinter_stakato_worker
            21510, 0.521, // splinter_stakato_soldier
            21511, 0.575, // splinter_stakato_drone
            21512, 0.746); // splinter_stakato_drone_a
    private static final Map<Integer, Double> CHANCES_OF_NEEDLE_CHITIN = Map.of(
            21513, 0.5, // needle_stakato
            21514, 0.43, // needle_stakato_worker
            21515, 0.52, // needle_stakato_soldier
            21516, 0.531, // needle_stakato_drone
            21517, 0.744); // needle_stakato_drone_a

    private static final int RECRUIT_TEST = 1;
    private static final int SOLDIER_TEST = 2;
    private static final int SOLDIER = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 628).items(SPLINTER_STAKATO_CHITIN, NEEDLE_STAKATO_CHITIN);

        quest.start(KAHMAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31554-02.htm")
                .offer("31554-01.htm")
                .accept("accept", this::welcome);
        quest.talk(KAHMAN).atStep(RECRUIT_TEST).run(this::showRecruitTest);
        quest.talk(KAHMAN).atStep(SOLDIER_TEST).run(this::checkSoldierTest);
        quest.talk(KAHMAN).atStep(SOLDIER).run(this::greetSoldier);
        quest.link(KAHMAN, "31554-08.html").atStep(RECRUIT_TEST).run(this::promoteToRecruit);
        quest.link(KAHMAN, "31554-12.html", "31554-13.html").atAnyStep().open();
        quest.link(KAHMAN, "31554-14.html").atAnyStep().run(this::leave);

        // Every member on the quest is in the draw, also one who has no use for the trophy.
        CHANCES_OF_SPLINTER_CHITIN.forEach((monster, chance) -> quest.kill(monster)
                .atAnyStep()
                .byRandomMemberWithKillerLots(1)
                .run(kill -> {
                    if (kill.progress().isAtStep(RECRUIT_TEST, SOLDIER_TEST)) {
                        collect(kill, SPLINTER_STAKATO_CHITIN, chance);
                    }
                }));
        CHANCES_OF_NEEDLE_CHITIN.forEach((monster, chance) -> quest.kill(monster)
                .atAnyStep()
                .byRandomMemberWithKillerLots(1)
                .run(kill -> {
                    if (kill.progress().isAtStep(SOLDIER_TEST)) {
                        collect(kill, NEEDLE_STAKATO_CHITIN, chance);
                    }
                }));
    }

    private void welcome(QuestClick click) {
        if (items.has(click.player(), GOLDEN_RAM_BADGE_SOLDIER)) {
            click.progress().advanceQuietlyTo(SOLDIER);
            click.open("31554-05.htm");
        } else if (items.has(click.player(), GOLDEN_RAM_BADGE_RECRUIT)) {
            click.progress().advanceQuietlyTo(SOLDIER_TEST);
            click.open("31554-04.htm");
        } else {
            click.open("31554-03.htm");
        }
    }

    private void collect(QuestKill kill, int item, double chance) {
        items.collect(kill.player(), kill.npc(), item, 1, REQUIRED_ITEM_COUNT, chance);
    }

    private void showRecruitTest(QuestTalk talk) {
        talk.open(hasEnough(talk.player(), SPLINTER_STAKATO_CHITIN) ? "31554-07.html" : "31554-06.html");
    }

    private void checkSoldierTest(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, GOLDEN_RAM_BADGE_RECRUIT)) {
            startOver(talk);
        } else if (hasEnough(player, SPLINTER_STAKATO_CHITIN) && hasEnough(player, NEEDLE_STAKATO_CHITIN)) {
            items.takeAll(player, GOLDEN_RAM_BADGE_RECRUIT, SPLINTER_STAKATO_CHITIN, NEEDLE_STAKATO_CHITIN);
            items.give(player, GOLDEN_RAM_BADGE_SOLDIER, 1);
            talk.progress().advanceTo(SOLDIER);
            talk.open("31554-10.html");
        } else {
            talk.open("31554-09.html");
        }
    }

    private void greetSoldier(QuestTalk talk) {
        if (items.has(talk.player(), GOLDEN_RAM_BADGE_SOLDIER)) {
            talk.open("31554-11.html");
        } else {
            startOver(talk);
        }
    }

    // The badge of the step is gone.
    private void startOver(QuestTalk talk) {
        talk.progress().advanceQuietlyTo(RECRUIT_TEST);
        showRecruitTest(talk);
    }

    private void promoteToRecruit(QuestClick click) {
        if (hasEnough(click.player(), SPLINTER_STAKATO_CHITIN)) {
            items.give(click.player(), GOLDEN_RAM_BADGE_RECRUIT, 1);
            items.takeAll(click.player(), SPLINTER_STAKATO_CHITIN);
            click.progress().advanceTo(SOLDIER_TEST);
            click.open("31554-08.html");
        }
    }

    private void leave(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("31554-14.html");
    }

    private boolean hasEnough(Player player, int item) {
        return items.count(player, item) >= REQUIRED_ITEM_COUNT;
    }
}
