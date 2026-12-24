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
package app.l2nx.highfive.scripts.quests.Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10292_SevenSignsGirlOfDoubt.Q10292_SevenSignsGirlOfDoubt;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, Forbidden Book of the Elmore-Aden Kingdom (10293)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom implements Script {
    // NPCs
    private static final int SOPHIA_AT_THE_ENTRANCE = 32596;
    private static final int ELCADIA = 32784;
    private static final int ELCADIA_IN_THE_LIBRARY = 32785;
    private static final int SOLINAS_BOOK = 32809;
    private static final int[] OTHER_BOOKS = {32810, 32811, 32812, 32813};
    private static final int SOPHIA_IN_THE_LIBRARY = 32861;
    private static final int SOPHIA_UNDERGROUND = 32863;

    // Item
    private static final int SOLINAS_BIOGRAPHY = 17213;

    // Misc
    private static final int MIN_LEVEL = 81;

    private static final int GO_TO_THE_LIBRARY = 1;
    private static final int TELL_ELCADIA_OF_THE_SEARCH = 2;
    private static final int ASK_ABOUT_SOLINA = 3;
    private static final int TELL_ELCADIA_IT_IS_FORBIDDEN = 4;
    private static final int SAY_THE_PASSWORD = 5;
    private static final int SEARCH_UNDERGROUND = 6;
    private static final int BRING_THE_BOOK = 7;
    private static final int RETURN_TO_THE_TENT = 8;
    private static final int[] REST_OF_THE_SEARCH = {
        TELL_ELCADIA_OF_THE_SEARCH,
        ASK_ABOUT_SOLINA,
        TELL_ELCADIA_IT_IS_FORBIDDEN,
        SAY_THE_PASSWORD,
        SEARCH_UNDERGROUND,
        BRING_THE_BOOK
    };

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10293).items(SOLINAS_BIOGRAPHY);

        registerTent(quest);
        registerElcadiaInTheLibrary(quest);
        registerSophia(quest);
        registerBooks(quest);

        on.npc(SOPHIA_UNDERGROUND)
                .firstTalk(talk -> talk.open(
                        quests.of(talk.player(), Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom.class)
                                        .isAtStep(GO_TO_THE_LIBRARY, REST_OF_THE_SEARCH)
                                ? "32863-01.html"
                                : "32863-04.html"))
                .pages("32863-02.html", "32863-03.html");
    }

    private void registerTent(QuestRegistration quest) {
        quest.start(ELCADIA)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q10292_SevenSignsGirlOfDoubt.class)
                                        .isCompleted(),
                        "32784-11.htm")
                .offer("32784-01.htm")
                .pages("32784-03.htm", "32784-05.html")
                .accept("32784-04.html");
        quest.talkAfterwards(ELCADIA).open("32784-02.html");

        quest.talk(ELCADIA).atStep(GO_TO_THE_LIBRARY).open("32784-06.html");
        quest.talk(ELCADIA).atStep(RETURN_TO_THE_TENT).open("32784-07.html");
        quest.link(ELCADIA, "32784-08.html").atStep(RETURN_TO_THE_TENT).open();
        quest.link(ELCADIA, "REWARD").atStep(RETURN_TO_THE_TENT).run(this::reward);
    }

    private void registerElcadiaInTheLibrary(QuestRegistration quest) {
        quest.talk(ELCADIA_IN_THE_LIBRARY).atStep(GO_TO_THE_LIBRARY).open("32785-01.html");
        quest.link(ELCADIA_IN_THE_LIBRARY, "32785-02.html")
                .atStep(GO_TO_THE_LIBRARY)
                .open();
        quest.talk(ELCADIA_IN_THE_LIBRARY).atStep(TELL_ELCADIA_OF_THE_SEARCH).run(talk -> {
            talk.progress().advanceTo(ASK_ABOUT_SOLINA);
            talk.open("32785-04.html");
        });
        quest.talk(ELCADIA_IN_THE_LIBRARY).atStep(ASK_ABOUT_SOLINA).open("32785-05.html");
        quest.talk(ELCADIA_IN_THE_LIBRARY).atStep(TELL_ELCADIA_IT_IS_FORBIDDEN).open("32785-06.html");
        quest.link(ELCADIA_IN_THE_LIBRARY, "32785-07.html")
                .atStep(TELL_ELCADIA_IT_IS_FORBIDDEN)
                .run(advanceAndOpen(SAY_THE_PASSWORD, "32785-07.html"));
        quest.talk(ELCADIA_IN_THE_LIBRARY).atStep(SAY_THE_PASSWORD).open("32785-08.html");
        quest.talk(ELCADIA_IN_THE_LIBRARY).atStep(SEARCH_UNDERGROUND).open("32785-09.html");
        quest.talk(ELCADIA_IN_THE_LIBRARY).atStep(BRING_THE_BOOK).run(talk -> {
            talk.progress().advanceTo(RETURN_TO_THE_TENT);
            talk.open("32785-11.html");
        });
        quest.talk(ELCADIA_IN_THE_LIBRARY).atStep(RETURN_TO_THE_TENT).open("32785-12.html");
    }

    private void registerSophia(QuestRegistration quest) {
        quest.talk(SOPHIA_AT_THE_ENTRANCE)
                .atStep(GO_TO_THE_LIBRARY, REST_OF_THE_SEARCH)
                .open("32596-01.html");
        quest.link(SOPHIA_AT_THE_ENTRANCE, "32596-03.html", "32596-04.html")
                .atStep(GO_TO_THE_LIBRARY, REST_OF_THE_SEARCH)
                .open();
        quest.talk(SOPHIA_AT_THE_ENTRANCE).atStep(RETURN_TO_THE_TENT).open("32596-05.html");

        quest.talk(SOPHIA_IN_THE_LIBRARY).atStep(GO_TO_THE_LIBRARY).open("32861-01.html");
        quest.link(SOPHIA_IN_THE_LIBRARY, "32861-02.html", "32861-03.html")
                .atStep(GO_TO_THE_LIBRARY)
                .open();
        quest.link(SOPHIA_IN_THE_LIBRARY, "32861-04.html")
                .atStep(GO_TO_THE_LIBRARY)
                .run(advanceAndOpen(TELL_ELCADIA_OF_THE_SEARCH, "32861-04.html"));
        quest.talk(SOPHIA_IN_THE_LIBRARY).atStep(TELL_ELCADIA_OF_THE_SEARCH).open("32861-05.html");
        quest.talk(SOPHIA_IN_THE_LIBRARY).atStep(ASK_ABOUT_SOLINA).open("32861-06.html");
        quest.link(SOPHIA_IN_THE_LIBRARY, "32861-07.html")
                .atStep(ASK_ABOUT_SOLINA)
                .open();
        quest.link(SOPHIA_IN_THE_LIBRARY, "32861-08.html")
                .atStep(ASK_ABOUT_SOLINA)
                .run(advanceAndOpen(TELL_ELCADIA_IT_IS_FORBIDDEN, "32861-08.html"));
        quest.talk(SOPHIA_IN_THE_LIBRARY).atStep(TELL_ELCADIA_IT_IS_FORBIDDEN).open("32861-09.html");
        quest.talk(SOPHIA_IN_THE_LIBRARY).atStep(SAY_THE_PASSWORD).open("32861-10.html");
        quest.link(SOPHIA_IN_THE_LIBRARY, "32861-11.html")
                .atStep(SAY_THE_PASSWORD)
                .run(advanceAndOpen(SEARCH_UNDERGROUND, "32861-11.html"));
        quest.talk(SOPHIA_IN_THE_LIBRARY)
                .atStep(SEARCH_UNDERGROUND, BRING_THE_BOOK)
                .open("32861-12.html");
        quest.link(SOPHIA_IN_THE_LIBRARY, "32861-13.html")
                .atStep(SEARCH_UNDERGROUND, BRING_THE_BOOK)
                .open();
        quest.talk(SOPHIA_IN_THE_LIBRARY).atStep(RETURN_TO_THE_TENT).open("32861-14.html");
    }

    private void registerBooks(QuestRegistration quest) {
        quest.talk(SOLINAS_BOOK).atStep(SEARCH_UNDERGROUND).open("32809-01.html");
        quest.link(SOLINAS_BOOK, "32809-02.html").atStep(SEARCH_UNDERGROUND).run(click -> {
            items.give(click.player(), SOLINAS_BIOGRAPHY, 1);
            click.progress().advanceTo(BRING_THE_BOOK);
            click.open("32809-02.html");
        });
        for (int book : OTHER_BOOKS) {
            quest.talk(book).atStep(SEARCH_UNDERGROUND).open(book + "-01.html");
            quest.link(book, book + "-02.html").atStep(SEARCH_UNDERGROUND).open();
        }
    }

    private static Consumer<QuestClick> advanceAndOpen(int step, String page) {
        return click -> {
            click.progress().advanceTo(step);
            click.open(page);
        };
    }

    private void reward(QuestClick click) {
        if (PlayerClasses.of(click.player()).isSubclassInPlay()) {
            click.open("32784-10.html");
            return;
        }

        quests.rewardExperience(click.player(), 15_000_000, 1_500_000);
        click.progress().finish();
        click.open("32784-09.html");
    }
}
