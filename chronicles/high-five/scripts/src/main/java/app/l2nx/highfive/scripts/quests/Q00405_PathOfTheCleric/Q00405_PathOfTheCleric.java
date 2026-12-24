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
package app.l2nx.highfive.scripts.quests.Q00405_PathOfTheCleric;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Cleric (405)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00405_PathOfTheCleric implements Script {
    // NPCs
    private static final int GALLINT = 30017;
    private static final int ZIGAUNT = 30022;
    private static final int VIVYAN = 30030;
    private static final int TRADER_SIMPLON = 30253;
    private static final int GUARD_PRAGA = 30333;
    private static final int LIONEL = 30408;

    // Items
    private static final int LETTER_OF_ORDER_1ST = 1191;
    private static final int LETTER_OF_ORDER_2ND = 1192;
    private static final int LIONELS_BOOK = 1193;
    private static final int BOOK_OF_VIVYAN = 1194;
    private static final int BOOK_OF_SIMPLON = 1195;
    private static final int BOOK_OF_PRAGA = 1196;
    private static final int CERTIFICATE_OF_GALLINT = 1197;
    private static final int PENDANT_OF_MOTHER = 1198;
    private static final int NECKLACE_OF_MOTHER = 1199;
    private static final int LEMONIELLS_COVENANT = 1200;

    // Reward
    private static final int MARK_OF_FAITH = 1201;

    // Monster
    private static final int RUIN_ZOMBIE = 20026;
    private static final int RUIN_ZOMBIE_LEADER = 20029;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int BOOKS_OF_SIMPLON = 3;

    private static final int COLLECT_THE_BOOKS = 1;
    private static final int BRING_THE_BOOKS = 2;
    private static final int MEET_LIONEL = 3;
    private static final int MEET_GALLINT = 4;
    private static final int BRING_THE_CERTIFICATE = 5;
    private static final int RETURN = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 405)
                .items(
                        LETTER_OF_ORDER_1ST,
                        LETTER_OF_ORDER_2ND,
                        LIONELS_BOOK,
                        BOOK_OF_VIVYAN,
                        BOOK_OF_SIMPLON,
                        BOOK_OF_PRAGA,
                        CERTIFICATE_OF_GALLINT,
                        PENDANT_OF_MOTHER,
                        NECKLACE_OF_MOTHER,
                        LEMONIELLS_COVENANT);

        quest.start(ZIGAUNT)
                .requires(player -> !items.has(player, MARK_OF_FAITH), "30022-04.htm")
                .offer("30022-01.htm")
                .requires(click -> click.player().getPlayerClass() != PlayerClass.CLERIC, "30022-02a.htm")
                .requires(click -> click.player().getPlayerClass() == PlayerClass.MAGE, "30022-02.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30022-03.htm")
                .accept("ACCEPT", this::begin);
        quest.talkAfterwards(ZIGAUNT, player -> items.has(player, MARK_OF_FAITH))
                .open("30022-04.htm");
        quest.talk(ZIGAUNT).atStep(COLLECT_THE_BOOKS, BRING_THE_BOOKS).run(this::takeTheBooks);
        quest.talk(ZIGAUNT)
                .atStep(MEET_LIONEL, MEET_GALLINT, BRING_THE_CERTIFICATE)
                .open("30022-07.html");
        quest.talk(ZIGAUNT).atStep(RETURN).run(this::reward);

        quest.talk(VIVYAN).atStep(COLLECT_THE_BOOKS, BRING_THE_BOOKS).run(this::askVivyan);
        quest.talk(TRADER_SIMPLON).atStep(COLLECT_THE_BOOKS, BRING_THE_BOOKS).run(this::askSimplon);
        quest.talk(GUARD_PRAGA).atStep(COLLECT_THE_BOOKS, BRING_THE_BOOKS).run(this::askPraga);
        quest.kill(RUIN_ZOMBIE, RUIN_ZOMBIE_LEADER)
                .atStep(COLLECT_THE_BOOKS, BRING_THE_BOOKS)
                .byKiller()
                .run(this::findThePendant);

        quest.talk(LIONEL).atStep(COLLECT_THE_BOOKS, BRING_THE_BOOKS).open("30408-02.html");
        quest.talk(LIONEL)
                .atStep(MEET_LIONEL, MEET_GALLINT, BRING_THE_CERTIFICATE, RETURN)
                .run(this::askLionel);
        quest.talk(GALLINT)
                .atStep(MEET_LIONEL, MEET_GALLINT, BRING_THE_CERTIFICATE)
                .run(this::handOverLionelsBook);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), LETTER_OF_ORDER_1ST, 1);
        click.open("30022-05.htm");
    }

    private void askVivyan(QuestTalk talk) {
        if (items.has(talk.player(), BOOK_OF_VIVYAN)) {
            talk.open("30030-02.html");
            return;
        }

        items.give(talk.player(), BOOK_OF_VIVYAN, 1);
        advanceWithAllBooks(talk);
        talk.open("30030-01.html");
    }

    private void askSimplon(QuestTalk talk) {
        if (items.has(talk.player(), BOOK_OF_SIMPLON)) {
            talk.open("30253-02.html");
            return;
        }

        items.give(talk.player(), BOOK_OF_SIMPLON, BOOKS_OF_SIMPLON);
        advanceWithAllBooks(talk);
        talk.open("30253-01.html");
    }

    private void askPraga(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, BOOK_OF_PRAGA)) {
            talk.open("30333-04.html");
        } else if (!items.has(player, NECKLACE_OF_MOTHER)) {
            items.give(player, NECKLACE_OF_MOTHER, 1);
            talk.open("30333-01.html");
        } else if (!items.has(player, PENDANT_OF_MOTHER)) {
            talk.open("30333-02.html");
        } else {
            items.give(player, BOOK_OF_PRAGA, 1);
            items.take(player, PENDANT_OF_MOTHER, 1);
            items.take(player, NECKLACE_OF_MOTHER, 1);
            advanceWithAllBooks(talk);
            talk.open("30333-03.html");
        }
    }

    private void advanceWithAllBooks(QuestTalk talk) {
        if (items.hasAll(talk.player(), BOOK_OF_VIVYAN, BOOK_OF_PRAGA)
                && (items.count(talk.player(), BOOK_OF_SIMPLON) >= BOOKS_OF_SIMPLON)) {
            talk.progress().advanceTo(BRING_THE_BOOKS);
        }
    }

    private void findThePendant(QuestKill kill) {
        if (items.has(kill.player(), NECKLACE_OF_MOTHER)) {
            items.collect(kill.player(), kill.npc(), PENDANT_OF_MOTHER, 1, 1);
        }
    }

    private void takeTheBooks(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, BOOK_OF_VIVYAN, BOOK_OF_SIMPLON, BOOK_OF_PRAGA)) {
            talk.open("30022-06.html");
            return;
        }

        items.takeAll(player, LETTER_OF_ORDER_1ST);
        items.give(player, LETTER_OF_ORDER_2ND, 1);
        items.takeAll(player, BOOK_OF_VIVYAN, BOOK_OF_SIMPLON, BOOK_OF_PRAGA);
        talk.progress().advanceTo(MEET_LIONEL);
        talk.open("30022-08.html");
    }

    /** Who has lost the book or the certificate gets the book again. */
    private void askLionel(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, LEMONIELLS_COVENANT)) {
            talk.open("30408-05.html");
        } else if (items.has(player, CERTIFICATE_OF_GALLINT)) {
            items.takeAll(player, CERTIFICATE_OF_GALLINT);
            items.give(player, LEMONIELLS_COVENANT, 1);
            talk.progress().advanceTo(RETURN);
            talk.open("30408-04.html");
        } else if (items.has(player, LIONELS_BOOK)) {
            talk.open("30408-03.html");
        } else {
            items.give(player, LIONELS_BOOK, 1);
            talk.progress().advanceTo(MEET_GALLINT);
            talk.open("30408-01.html");
        }
    }

    private void handOverLionelsBook(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, CERTIFICATE_OF_GALLINT) || !items.has(player, LIONELS_BOOK)) {
            talk.open("30017-02.html");
            return;
        }

        items.takeAll(player, LIONELS_BOOK);
        items.give(player, CERTIFICATE_OF_GALLINT, 1);
        talk.progress().advanceTo(BRING_THE_CERTIFICATE);
        talk.open("30017-01.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, LEMONIELLS_COVENANT)) {
            talk.open("30022-07.html");
            return;
        }

        items.rewardAdena(player, 163800);
        items.give(player, MARK_OF_FAITH, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320534, 23152);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456128, 28630);
        } else {
            quests.rewardExperience(player, 591724, 35328);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30022-09.html");
    }
}
