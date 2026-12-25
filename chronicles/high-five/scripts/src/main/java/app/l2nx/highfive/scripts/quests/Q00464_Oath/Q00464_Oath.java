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
package app.l2nx.highfive.scripts.quests.Q00464_Oath;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ItemOpened;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Oath (464)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00464_Oath implements Script {
    // NPC
    private static final int LIBRARIAN_SOPHIA = 32596;

    // Items
    private static final int STRONGBOX_OF_PROMISE = 15537;
    private static final int BOOK_OF_SILENCE = 15538;
    private static final int BOOK_WITH_AN_OWNER = 15539;

    /** The monks of the Monastery of Silence, with the permille of a strongbox. */
    private static final Map<Integer, Integer> MONKS = Map.ofEntries(
            Map.entry(22789, 5),
            Map.entry(22790, 5),
            Map.entry(22791, 4),
            Map.entry(22792, 4),
            Map.entry(22793, 5),
            Map.entry(22794, 6),
            Map.entry(22795, 8),
            Map.entry(22796, 9),
            Map.entry(22797, 7),
            Map.entry(22798, 9),
            Map.entry(22799, 9),
            Map.entry(22800, 10));

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final int WILL_OF_THE_BOOK = 1;
    /** Each owner has a step of their own, in the order of {@link #OWNERS}. */
    private static final int FIRST_OWNER = 2;

    /**
     * @param letter of the pages on which Sophia names them
     */
    @Builder(toBuilder = true)
    private record Owner(int npcId, String letter, long experience, int skillPoints, long adena) {}

    private static final List<Owner> OWNERS = List.of(
            Owner.builder()
                    .npcId(30657) // Cardinal Seresin
                    .letter("")
                    .experience(15_449)
                    .skillPoints(17_696)
                    .adena(42_910)
                    .build(),
            Owner.builder()
                    .npcId(30839) // Trader Holly
                    .letter("a")
                    .experience(189_377)
                    .skillPoints(21_692)
                    .adena(52_599)
                    .build(),
            Owner.builder()
                    .npcId(30899) // Gatekeeper Flauen
                    .letter("b")
                    .experience(249_180)
                    .skillPoints(28_542)
                    .adena(69_210)
                    .build(),
            Owner.builder()
                    .npcId(31350) // Priest Dominic
                    .letter("c")
                    .experience(249_180)
                    .skillPoints(28_542)
                    .adena(69_210)
                    .build(),
            Owner.builder()
                    .npcId(30539) // Priest Chichirin
                    .letter("d")
                    .experience(19_408)
                    .skillPoints(47_062)
                    .adena(169_442)
                    .build(),
            Owner.builder()
                    .npcId(30297) // Grand Master Tobias
                    .letter("e")
                    .experience(24_146)
                    .skillPoints(58_551)
                    .adena(210_806)
                    .build(),
            Owner.builder()
                    .npcId(31960) // Blacksmith Buryun
                    .letter("f")
                    .experience(15_449)
                    .skillPoints(17_696)
                    .adena(42_910)
                    .build(),
            Owner.builder()
                    .npcId(31588) // Saint of Light Agnes
                    .letter("g")
                    .experience(15_449)
                    .skillPoints(17_696)
                    .adena(42_910)
                    .build());

    private final Quests quests;
    private final Items items;
    private final Drops drops;

    @Override
    public void register(ScriptRegistration on) {
        MONKS.forEach((monk, permille) -> on.npc(monk).kill(kill -> leaveAStrongbox(kill, permille)));

        final QuestRegistration quest = quests.define(on, 464).items(BOOK_OF_SILENCE, BOOK_WITH_AN_OWNER);
        quest.startDailyByItem(STRONGBOX_OF_PROMISE, "strongbox-03.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "strongbox-00.htm")
                .begin("strongbox-02.html", this::openTheStrongbox);

        quest.talk(LIBRARIAN_SOPHIA)
                .atStep(WILL_OF_THE_BOOK)
                .run(talk -> askForTheBook(talk, BOOK_OF_SILENCE, "32596-01.html"));
        quest.link(LIBRARIAN_SOPHIA, "32596-02.html", "32596-03.html")
                .atStep(WILL_OF_THE_BOOK)
                .open();
        quest.link(LIBRARIAN_SOPHIA, "32596-04.html").atStep(WILL_OF_THE_BOOK).run(this::hearOfTheOwner);

        for (int place = 0; place < OWNERS.size(); place++) {
            registerAnOwner(quest, FIRST_OWNER + place, OWNERS.get(place));
        }
    }

    private void registerAnOwner(QuestRegistration quest, int step, Owner owner) {
        quest.talk(LIBRARIAN_SOPHIA)
                .atStep(step)
                .run(talk -> askForTheBook(talk, BOOK_WITH_AN_OWNER, "32596-05" + owner.letter() + ".html"));
        quest.talk(owner.npcId()).atStep(step).open(owner.npcId() + "-01.html");
        quest.link(owner.npcId(), "end_quest").atStep(step).run(click -> returnTheBook(click, owner));
    }

    private void leaveAStrongbox(Kill kill, int permille) {
        if (ClockBridge.random().nextInt(1000) < permille) {
            drops.drop(kill.npc(), kill.player(), STRONGBOX_OF_PROMISE, 1);
        }
    }

    private void openTheStrongbox(ItemOpened opened) {
        final Player player = opened.player();
        items.take(player, STRONGBOX_OF_PROMISE, 1);
        items.give(player, BOOK_OF_SILENCE, 1);
        opened.open("strongbox-01.htm");
    }

    /** The books are no quest items in the data, so that giveAgain does not take them; nobody can trade or sell them, though. */
    private void askForTheBook(QuestTalk talk, int book, String page) {
        if (!items.owns(talk.player(), book)) {
            items.give(talk.player(), book, 1);
        }
        talk.open(page);
    }

    private void hearOfTheOwner(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, BOOK_OF_SILENCE, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(player, BOOK_WITH_AN_OWNER, 1);
        final int place = ClockBridge.random().nextInt(OWNERS.size());
        click.progress().advanceTo(FIRST_OWNER + place);
        click.open("32596-04" + OWNERS.get(place).letter() + ".html");
    }

    private void returnTheBook(QuestClick click, Owner owner) {
        final Player player = click.player();
        if (!items.take(player, BOOK_WITH_AN_OWNER, 1)) {
            click.openNothingHere();
            return;
        }

        quests.rewardExperience(player, owner.experience(), owner.skillPoints());
        items.rewardAdena(player, owner.adena());
        click.progress().finish();
        click.open(owner.npcId() + "-02.html");
    }
}
