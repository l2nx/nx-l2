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
package app.l2nx.highfive.scripts.quests.Q00413_PathOfTheShillienOracle;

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
import java.util.Arrays;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Shillien Oracle (413)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00413_PathOfTheShillienOracle implements Script {
    // NPCs
    private static final int MAGISTER_SIDRA = 30330;
    private static final int PRIEST_ADONIUS = 30375;
    private static final int MAGISTER_TALBOT = 30377;

    // Items
    private static final int SIDRAS_LETTER = 1262;
    private static final int BLANK_SHEET = 1263;
    private static final int BLOODY_RUNE = 1264;
    private static final int GARMIELS_BOOK = 1265;
    private static final int PRAYER_OF_ADONIUS = 1266;
    private static final int PENITENTS_MARK = 1267;
    private static final int ASHEN_BONES = 1268;
    private static final int ANDARIEL_BOOK = 1269;

    // Reward
    private static final int ORB_OF_ABYSS = 1270;

    // Monsters
    private static final int[] UNDEAD = {
        20457, // Zombie Soldier
        20458, // Zombie Warrior
        20514, // Shield Skeleton
        20515, // Skeleton Infantryman
    };
    private static final int DARK_SUCCUBUS = 20776;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int RUNES = 5;
    private static final int BONES = 10;

    private static final int COLLECT_THE_RUNES = 2;
    private static final int BRING_THE_RUNES = 3;
    private static final int BRING_THE_PRAYER = 4;
    private static final int COLLECT_THE_BONES = 5;
    private static final int BRING_THE_BONES = 6;
    private static final int RETURN = 7;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 413)
                .items(
                        SIDRAS_LETTER,
                        BLANK_SHEET,
                        BLOODY_RUNE,
                        GARMIELS_BOOK,
                        PRAYER_OF_ADONIUS,
                        PENITENTS_MARK,
                        ASHEN_BONES,
                        ANDARIEL_BOOK);

        quest.start(MAGISTER_SIDRA)
                .offer("30330-01.htm")
                .link("ACCEPT", this::answerToTheWish)
                .accept("30330-06.htm", this::begin);
        quest.talkAfterwards(MAGISTER_SIDRA, player -> items.has(player, ORB_OF_ABYSS))
                .open("30330-04.htm");
        // At any step: the items tell how far the player is.
        quest.talk(MAGISTER_SIDRA).atAnyStep().run(this::talkToSidra);
        quest.talk(PRIEST_ADONIUS).atAnyStep().run(this::talkToAdonius);
        quest.talk(MAGISTER_TALBOT).atAnyStep().run(this::talkToTalbot);

        quest.link(MAGISTER_SIDRA, "30330-06a.html").atAnyStep().open();
        quest.link(PRIEST_ADONIUS, "30375-02.html", "30375-03.html").atAnyStep().open();
        quest.link(PRIEST_ADONIUS, "30375-04.html").atAnyStep().run(this::takeTheMark);
        quest.link(MAGISTER_TALBOT, "30377-02.html").atAnyStep().run(this::takeTheSheets);

        quest.kill(UNDEAD).atAnyStep().byKiller().run(this::collectABone);
        quest.kill(DARK_SUCCUBUS).atAnyStep().byKiller().run(this::writeARune);
    }

    private String answerToTheWish(Player player) {
        if (player.getPlayerClass() == PlayerClass.SHILLIEN_ORACLE) {
            return "30330-02a.htm";
        }
        if (player.getPlayerClass() != PlayerClass.DARK_MAGE) {
            return "30330-03.htm";
        }
        if (player.getLevel() < MIN_LEVEL) {
            return "30330-02.htm";
        }
        return items.has(player, ORB_OF_ABYSS) ? "30330-04.htm" : "30330-05.htm";
    }

    private void begin(QuestClick click) {
        if (!items.has(click.player(), SIDRAS_LETTER)) {
            items.give(click.player(), SIDRAS_LETTER, 1);
        }
        click.open("30330-06.htm");
    }

    private void takeTheMark(QuestClick click) {
        if (items.take(click.player(), PRAYER_OF_ADONIUS, 1)) {
            items.give(click.player(), PENITENTS_MARK, 1);
            click.progress().advanceTo(COLLECT_THE_BONES);
        }

        click.open("30375-04.html");
    }

    private void takeTheSheets(QuestClick click) {
        if (items.take(click.player(), SIDRAS_LETTER, 1)) {
            items.give(click.player(), BLANK_SHEET, RUNES);
            click.progress().advanceTo(COLLECT_THE_RUNES);
        }

        click.open("30377-02.html");
    }

    private void talkToSidra(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, SIDRAS_LETTER)) {
            talk.open("30330-07.html");
        } else if (hasAny(player, BLANK_SHEET, BLOODY_RUNE)) {
            talk.open("30330-08.html");
        } else if (!items.has(player, ANDARIEL_BOOK)
                && hasAny(player, PRAYER_OF_ADONIUS, GARMIELS_BOOK, PENITENTS_MARK, ASHEN_BONES)) {
            talk.open("30330-09.html");
        } else if (hasAny(player, ANDARIEL_BOOK, GARMIELS_BOOK)) {
            reward(talk);
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 163800);
        items.give(player, ORB_OF_ABYSS, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320534, 26532);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456128, 33230);
        } else {
            quests.rewardExperience(player, 591724, 39928);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30330-10.html");
    }

    private void talkToAdonius(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, PRAYER_OF_ADONIUS)) {
            talk.open("30375-01.html");
        } else if (items.has(player, PENITENTS_MARK)) {
            final long bones = items.count(player, ASHEN_BONES);
            if ((bones == 0) && !items.has(player, ANDARIEL_BOOK)) {
                talk.open("30375-05.html");
            } else if ((bones > 0) && (bones < BONES)) {
                talk.open("30375-06.html");
            } else {
                items.take(player, PENITENTS_MARK, 1);
                items.takeAll(player, ASHEN_BONES);
                items.give(player, ANDARIEL_BOOK, 1);
                talk.progress().advanceTo(RETURN);
                talk.open("30375-07.html");
            }
        } else if (items.has(player, ANDARIEL_BOOK)) {
            talk.open("30375-08.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void talkToTalbot(QuestTalk talk) {
        final Player player = talk.player();
        final long runes = items.count(player, BLOODY_RUNE);
        if (items.has(player, SIDRAS_LETTER)) {
            talk.open("30377-01.html");
        } else if ((runes == 0) && (items.count(player, BLANK_SHEET) >= RUNES)) {
            talk.open("30377-03.html");
        } else if ((runes > 0) && (runes < RUNES)) {
            talk.open("30377-04.html");
        } else if (runes >= RUNES) {
            items.takeAll(player, BLOODY_RUNE, BLANK_SHEET);
            items.give(player, GARMIELS_BOOK, 1);
            items.give(player, PRAYER_OF_ADONIUS, 1);
            talk.progress().advanceTo(BRING_THE_PRAYER);
            talk.open("30377-05.html");
        } else if (hasAny(player, PRAYER_OF_ADONIUS, PENITENTS_MARK, ASHEN_BONES)) {
            talk.open("30377-06.html");
        } else if (items.hasAll(player, ANDARIEL_BOOK, GARMIELS_BOOK)) {
            talk.open("30377-07.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void collectABone(QuestKill kill) {
        if (items.has(kill.player(), PENITENTS_MARK)
                && (items.count(kill.player(), ASHEN_BONES) < BONES)
                && items.collect(kill.player(), kill.npc(), ASHEN_BONES, 1, BONES)) {
            kill.progress().advanceQuietlyTo(BRING_THE_BONES);
        }
    }

    private void writeARune(QuestKill kill) {
        if (!items.has(kill.player(), BLANK_SHEET)) {
            return;
        }

        final boolean allWritten = items.collect(kill.player(), kill.npc(), BLOODY_RUNE, 1, RUNES);
        items.take(kill.player(), BLANK_SHEET, 1);
        if (allWritten) {
            kill.progress().advanceQuietlyTo(BRING_THE_RUNES);
        }
    }

    private boolean hasAny(Player player, int... itemIds) {
        return Arrays.stream(itemIds).anyMatch(itemId -> items.has(player, itemId));
    }
}
