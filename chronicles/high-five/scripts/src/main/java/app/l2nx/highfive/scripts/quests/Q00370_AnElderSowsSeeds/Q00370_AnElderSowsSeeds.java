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
package app.l2nx.highfive.scripts.quests.Q00370_AnElderSowsSeeds;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Arrays;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * An Elder Sows Seeds (370)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00370_AnElderSowsSeeds implements Script {
    // NPC
    private static final int CASIAN = 30612;

    // Items
    private static final int SPELLBOOK_PAGE = 5916;
    private static final int CHAPTER_OF_FIRE = 5917;
    private static final int CHAPTER_OF_WATER = 5918;
    private static final int CHAPTER_OF_WIND = 5919;
    private static final int CHAPTER_OF_EARTH = 5920;
    private static final int[] CHAPTERS = {CHAPTER_OF_WATER, CHAPTER_OF_EARTH, CHAPTER_OF_WIND, CHAPTER_OF_FIRE};

    // Monsters
    private static final Map<Integer, Double> CHANCES = Map.of(
            20082, 0.09, // Ant Recruit
            20084, 0.101, // Ant Patrol
            20086, 0.09, // Ant Guard
            20089, 0.10, // Noble Ant
            20090, 0.22); // Noble Ant Leader

    // Misc
    private static final int MIN_LEVEL = 28;
    private static final int NO_LIMIT = 0;
    private static final long ADENA_PER_BOOK = 3600;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 370);

        quest.start(CASIAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30612-05.html")
                .offer("30612-01.htm")
                .pages("30612-02.htm", "30612-03.htm")
                .accept("30612-04.htm");
        quest.talk(CASIAN).atAnyStep().open("30612-06.html");
        quest.link(CASIAN, "30612-06.html", "30612-07.html", "30612-09.html")
                .atAnyStep()
                .open();
        quest.link(CASIAN, "REWARD").atAnyStep().run(this::exchange);
        quest.link(CASIAN, "30612-10.html").atAnyStep().run(this::quit);

        CHANCES.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), SPELLBOOK_PAGE, 1, NO_LIMIT, chance);
    }

    private void exchange(QuestClick click) {
        final long books = payForBooks(click.player());
        if (books == 0) {
            click.open("30612-11.html");
            return;
        }

        for (int chapter : CHAPTERS) {
            items.take(click.player(), chapter, books);
        }
        click.open("30612-08.html");
    }

    private void quit(QuestClick click) {
        payForBooks(click.player());
        // The chapters that make no whole book are lost with the quest.
        items.takeAll(click.player(), CHAPTERS);
        click.progress().finishRepeatable();
        click.open("30612-10.html");
    }

    /** @return how many whole books were paid for; the chapters are still to be taken */
    private long payForBooks(Player player) {
        final long books = Arrays.stream(CHAPTERS)
                .mapToLong(chapter -> items.count(player, chapter))
                .min()
                .orElseThrow();
        if (books > 0) {
            items.rewardAdena(player, books * ADENA_PER_BOOK);
        }
        return books;
    }
}
