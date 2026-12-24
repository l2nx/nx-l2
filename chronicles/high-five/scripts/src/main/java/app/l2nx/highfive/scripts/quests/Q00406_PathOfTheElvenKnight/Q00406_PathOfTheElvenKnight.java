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
package app.l2nx.highfive.scripts.quests.Q00406_PathOfTheElvenKnight;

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
 * Path Of The Elven Knight (406)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00406_PathOfTheElvenKnight implements Script {
    // NPCs
    private static final int BLACKSMITH_KLUTO = 30317;
    private static final int MASTER_SORIUS = 30327;

    // Items
    private static final int SORIUS_LETTER = 1202;
    private static final int KLUTO_BOX = 1203;
    private static final int TOPAZ_PIECE = 1205;
    private static final int EMERALD_PIECE = 1206;
    private static final int KLUTO_MEMO = 1276;

    // Reward
    private static final int ELVEN_KNIGHT_BROOCH = 1204;

    // Monsters
    private static final int[] UNDEAD = {
        20035, // Tracker Skeleton
        20042, // Tracker Skeleton Leader
        20045, // Skeleton Scout
        20051, // Skeleton Bowman
        20054, // Ruin Spartoi
        20060 // Salamander Noble
    };
    private static final int OL_MAHUM_NOVICE = 20782;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int PIECES = 20;
    private static final String INVITATION = "30327-05.htm";

    private static final int BRING_THE_TOPAZ = 2;
    private static final int MEET_KLUTO = 3;
    private static final int HUNT_OL_MAHUMS = 4;
    private static final int BRING_THE_EMERALDS = 5;
    private static final int BRING_THE_BOX = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 406).items(SORIUS_LETTER, KLUTO_BOX, TOPAZ_PIECE, EMERALD_PIECE, KLUTO_MEMO);

        quest.start(MASTER_SORIUS)
                .offer("30327-01.htm")
                .link("ACCEPT", this::answer)
                .requires(click -> INVITATION.equals(answer(click.player())), "30327-02.htm")
                .accept("30327-06.htm");
        quest.talkAfterwards(MASTER_SORIUS, player -> items.has(player, ELVEN_KNIGHT_BROOCH))
                .open("30327-04.htm");
        // At any step: who has lost the letter, the memo or the box goes back for it, and the items tell how far.
        quest.talk(MASTER_SORIUS).atAnyStep().run(this::talkToSorius);
        quest.talk(BLACKSMITH_KLUTO).atAnyStep().run(this::talkToKluto);
        quest.link(BLACKSMITH_KLUTO, "30317-02.html").atAnyStep().run(this::takeTheMemo);

        quest.kill(UNDEAD).atAnyStep().byKiller().run(this::collectTopaz);
        quest.kill(OL_MAHUM_NOVICE).atAnyStep().byKiller().run(this::collectEmeralds);
    }

    private String answer(Player player) {
        if (player.getPlayerClass() == PlayerClass.ELVEN_KNIGHT) {
            return "30327-02a.htm";
        }
        if (player.getPlayerClass() != PlayerClass.ELVEN_FIGHTER) {
            return "30327-02.htm";
        }
        if (player.getLevel() < MIN_LEVEL) {
            return "30327-03.htm";
        }
        return items.has(player, ELVEN_KNIGHT_BROOCH) ? "30327-04.htm" : INVITATION;
    }

    private void talkToSorius(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, KLUTO_BOX)) {
            reward(talk);
        } else if (!items.has(player, TOPAZ_PIECE)) {
            talk.open("30327-07.html");
        } else if (items.count(player, TOPAZ_PIECE) < PIECES) {
            talk.open("30327-08.html");
        } else if (wasSentToKluto(player)) {
            talk.open("30327-11.html");
        } else {
            items.give(player, SORIUS_LETTER, 1);
            talk.progress().advanceTo(MEET_KLUTO);
            talk.open("30327-09.html");
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 163800);
        if (!items.has(player, ELVEN_KNIGHT_BROOCH)) {
            items.give(player, ELVEN_KNIGHT_BROOCH, 1);
        }
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320534, 23152);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456128, 29850);
        } else {
            quests.rewardExperience(player, 591724, 33328);
        }
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30327-10.html");
    }

    private void talkToKluto(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, KLUTO_BOX)) {
            talk.open("30317-06.html");
        } else if (!wasSentToKluto(player) || (items.count(player, TOPAZ_PIECE) < PIECES)) {
            talk.openNothingHere();
        } else if (items.has(player, SORIUS_LETTER)) {
            talk.open("30317-01.html");
        } else if (!items.has(player, EMERALD_PIECE)) {
            talk.open("30317-03.html");
        } else if (items.count(player, EMERALD_PIECE) < PIECES) {
            talk.open("30317-04.html");
        } else {
            items.give(player, KLUTO_BOX, 1);
            items.takeAll(player, TOPAZ_PIECE, EMERALD_PIECE, KLUTO_MEMO);
            talk.progress().advanceTo(BRING_THE_BOX);
            talk.open("30317-05.html");
        }
    }

    private void takeTheMemo(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, SORIUS_LETTER, 1)) {
            return;
        }

        if (!items.has(player, KLUTO_MEMO)) {
            items.give(player, KLUTO_MEMO, 1);
        }
        click.progress().advanceTo(HUNT_OL_MAHUMS);
        click.open("30317-02.html");
    }

    private void collectTopaz(QuestKill kill) {
        final Player player = kill.player();
        if (!items.has(player, KLUTO_BOX)
                && (items.count(player, TOPAZ_PIECE) < PIECES)
                && items.collect(player, kill.npc(), TOPAZ_PIECE, 1, PIECES, 0.7)
                && !wasSentToKluto(player)) {
            kill.progress().advanceQuietlyTo(BRING_THE_TOPAZ);
        }
    }

    private void collectEmeralds(QuestKill kill) {
        final Player player = kill.player();
        if (items.has(player, KLUTO_MEMO)
                && (items.count(player, EMERALD_PIECE) < PIECES)
                && items.collect(player, kill.npc(), EMERALD_PIECE, 1, PIECES, 0.5)) {
            kill.progress().advanceQuietlyTo(BRING_THE_EMERALDS);
        }
    }

    private boolean wasSentToKluto(Player player) {
        return items.has(player, SORIUS_LETTER) || items.has(player, KLUTO_MEMO);
    }
}
