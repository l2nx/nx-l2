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
package app.l2nx.highfive.scripts.quests.Q00117_TheOceanOfDistantStars;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * The Ocean of Distant Stars (117)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00117_TheOceanOfDistantStars implements Script {
    // NPCs
    private static final int OBI = 32052;
    private static final int ABEY = 32053;
    private static final int GHOST_OF_A_RAILROAD_ENGINEER = 32054;
    private static final int GHOST_OF_AN_ANCIENT_RAILROAD_ENGINEER = 32055;
    private static final int BOX = 32076;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_THE_BOOK = Map.of(
            22023, 0.179, // Bandit Warrior
            22024, 0.1); // Bandit Inspector

    // Items
    private static final int ENGRAVED_HAMMER = 8488;
    private static final int BOOK_OF_GREY_STAR = 8495;

    // Misc
    private static final int MIN_LEVEL = 39;

    private static final int LISTEN_AT_NIGHT = 1;
    private static final int ASK_OBI_FOR_THE_HAMMER = 2;
    private static final int ASK_ABEY = 3;
    private static final int SEARCH_THE_BOX = 4;
    private static final int SHOW_ABEY_THE_HAMMER = 5;
    private static final int SHOW_OBI_THE_HAMMER = 6;
    private static final int FIND_THE_BOOK = 7;
    private static final int BRING_THE_BOOK = 8;
    private static final int RETURN_THE_HAMMER = 9;
    private static final int MEET_THE_FRIEND = 10;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 117).items(ENGRAVED_HAMMER, BOOK_OF_GREY_STAR);

        registerAbey(quest);
        registerObi(quest);
        registerTheBox(quest);
        registerTheGhosts(quest);

        CHANCES_OF_THE_BOOK.forEach((monster, chance) -> quest.kill(monster)
                .atStep(FIND_THE_BOOK, BRING_THE_BOOK)
                .byRandomMember(player -> !items.has(player, BOOK_OF_GREY_STAR))
                .run(kill -> collect(kill, chance)));
    }

    private void registerAbey(QuestRegistration quest) {
        quest.start(ABEY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32053-03.htm")
                .offer("32053-01.htm")
                .accept("32053-02.htm");
        quest.talk(ABEY).atStep(LISTEN_AT_NIGHT).open("32053-04.html");
        quest.talk(ABEY).atStep(ASK_ABEY).open("32053-05.html");
        advanceByLink(quest, ABEY, "32053-06.html", ASK_ABEY, SEARCH_THE_BOX);
        quest.talk(ABEY).atStep(SEARCH_THE_BOX).open("32053-07.html");
        quest.talk(ABEY)
                .atStep(SHOW_ABEY_THE_HAMMER)
                .run(talk -> talk.open(items.has(talk.player(), ENGRAVED_HAMMER) ? "32053-08.html" : "32053-07.html"));
        quest.link(ABEY, "32053-09.html").atStep(SHOW_ABEY_THE_HAMMER).run(this::showTheHammer);
        quest.talk(ABEY).atStep(SHOW_OBI_THE_HAMMER).open("32053-10.html");
    }

    private void registerObi(QuestRegistration quest) {
        quest.talk(OBI).atStep(ASK_OBI_FOR_THE_HAMMER).open("32052-01.html");
        advanceByLink(quest, OBI, "32052-02.html", ASK_OBI_FOR_THE_HAMMER, ASK_ABEY);
        quest.talk(OBI).atStep(ASK_ABEY).open("32052-03.html");
        quest.talk(OBI).atStep(SHOW_OBI_THE_HAMMER).open("32052-04.html");
        advanceByLink(quest, OBI, "32052-05.html", SHOW_OBI_THE_HAMMER, FIND_THE_BOOK);
        quest.talk(OBI)
                .atStep(FIND_THE_BOOK, BRING_THE_BOOK)
                .run(talk ->
                        talk.open(items.has(talk.player(), BOOK_OF_GREY_STAR) ? "32052-06.html" : "32052-08.html"));
        quest.link(OBI, "32052-07.html").atStep(FIND_THE_BOOK, BRING_THE_BOOK).run(this::handOverTheBook);
        quest.talk(OBI).atStep(RETURN_THE_HAMMER).open("32052-09.html");
    }

    private void registerTheBox(QuestRegistration quest) {
        quest.talk(BOX).atStep(SEARCH_THE_BOX).open("32076-01.html");
        quest.link(BOX, "32076-02.html").atStep(SEARCH_THE_BOX).run(click -> {
            click.progress().advanceTo(SHOW_ABEY_THE_HAMMER);
            items.give(click.player(), ENGRAVED_HAMMER, 1);
            click.open("32076-02.html");
        });
        quest.talk(BOX).atStep(SHOW_ABEY_THE_HAMMER).open("32076-03.html");
        quest.giveAgain(
                items,
                BOX,
                ENGRAVED_HAMMER,
                SHOW_ABEY_THE_HAMMER,
                SHOW_OBI_THE_HAMMER,
                FIND_THE_BOOK,
                BRING_THE_BOOK,
                RETURN_THE_HAMMER);
    }

    private void registerTheGhosts(QuestRegistration quest) {
        quest.talk(GHOST_OF_AN_ANCIENT_RAILROAD_ENGINEER)
                .atStep(LISTEN_AT_NIGHT)
                .open("32055-01.html");
        advanceByLink(
                quest, GHOST_OF_AN_ANCIENT_RAILROAD_ENGINEER, "32055-02.html", LISTEN_AT_NIGHT, ASK_OBI_FOR_THE_HAMMER);
        quest.talk(GHOST_OF_AN_ANCIENT_RAILROAD_ENGINEER)
                .atStep(ASK_OBI_FOR_THE_HAMMER)
                .open("32055-03.html");
        quest.talk(GHOST_OF_AN_ANCIENT_RAILROAD_ENGINEER)
                .atStep(RETURN_THE_HAMMER)
                .open("32055-04.html");
        quest.link(GHOST_OF_AN_ANCIENT_RAILROAD_ENGINEER, "32055-05.html")
                .atStep(RETURN_THE_HAMMER)
                .run(this::returnTheHammer);
        quest.talk(GHOST_OF_AN_ANCIENT_RAILROAD_ENGINEER)
                .atStep(MEET_THE_FRIEND)
                .open("32055-07.html");

        quest.talk(GHOST_OF_A_RAILROAD_ENGINEER).atStep(MEET_THE_FRIEND).open("32054-01.html");
        quest.link(GHOST_OF_A_RAILROAD_ENGINEER, "32054-02.html")
                .atStep(MEET_THE_FRIEND)
                .open();
        quest.link(GHOST_OF_A_RAILROAD_ENGINEER, "32054-03.html")
                .atStep(MEET_THE_FRIEND)
                .run(this::reward);
    }

    private static void advanceByLink(QuestRegistration quest, int npc, String page, int from, int to) {
        quest.link(npc, page).atStep(from).run(click -> {
            click.progress().advanceTo(to);
            click.open(page);
        });
    }

    private void showTheHammer(QuestClick click) {
        if (!items.has(click.player(), ENGRAVED_HAMMER)) {
            click.open("32053-07.html");
            return;
        }

        click.progress().advanceTo(SHOW_OBI_THE_HAMMER);
        click.open("32053-09.html");
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), BOOK_OF_GREY_STAR, 1, 1, chance)) {
            kill.progress().advanceQuietlyTo(BRING_THE_BOOK);
        }
    }

    private void handOverTheBook(QuestClick click) {
        if (!items.has(click.player(), BOOK_OF_GREY_STAR)) {
            click.open("32052-08.html");
            return;
        }

        click.progress().advanceTo(RETURN_THE_HAMMER);
        items.takeAll(click.player(), BOOK_OF_GREY_STAR);
        click.open("32052-07.html");
    }

    private void returnTheHammer(QuestClick click) {
        if (!items.has(click.player(), ENGRAVED_HAMMER)) {
            click.open("32055-06.html");
            return;
        }

        click.progress().advanceTo(MEET_THE_FRIEND);
        items.takeAll(click.player(), ENGRAVED_HAMMER);
        click.open("32055-05.html");
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        items.rewardAdena(player, 17647);
        quests.rewardExperience(player, 107387, 7369);
        click.progress().finish();
        click.open("32054-03.html");
    }
}
