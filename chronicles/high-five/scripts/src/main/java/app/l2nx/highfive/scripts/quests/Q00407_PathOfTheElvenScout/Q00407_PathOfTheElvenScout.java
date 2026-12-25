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
package app.l2nx.highfive.scripts.quests.Q00407_PathOfTheElvenScout;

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
 * Path of the Elven Scout (407)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00407_PathOfTheElvenScout implements Script {
    // NPCs
    private static final int MASTER_REORIA = 30328;
    private static final int GUARD_BABENCO = 30334;
    private static final int GUARD_MORETTI = 30337;
    private static final int PRIAS = 30426;

    // Items
    private static final int REISAS_LETTER = 1207;
    private static final int PRIASS_1ND_TORN_LETTER = 1208;
    private static final int PRIASS_2ND_TORN_LETTER = 1209;
    private static final int PRIASS_3ND_TORN_LETTER = 1210;
    private static final int PRIASS_4ND_TORN_LETTER = 1211;
    private static final int[] TORN_LETTERS = {
        PRIASS_1ND_TORN_LETTER, PRIASS_2ND_TORN_LETTER, PRIASS_3ND_TORN_LETTER, PRIASS_4ND_TORN_LETTER
    };
    private static final int MORETTIES_HERB = 1212;
    private static final int MORETTIS_LETTER = 1214;
    private static final int PRIASS_LETTER = 1215;
    private static final int HONORARY_GUARD = 1216;
    private static final int RUSTED_KEY = 1293;

    // Reward
    private static final int REISAS_RECOMMENDATION = 1217;

    // Monsters
    private static final int OL_MAHUM_PATROL = 20053;
    private static final int OL_MAHUM_SENTRY = 27031;

    // Misc
    private static final int MIN_LEVEL = 18;

    // Steps
    private static final int MEET_MORETTI = 1;
    private static final int COLLECT_THE_LETTER = 2;
    private static final int RETURN_TO_MORETTI = 3;
    private static final int FIND_PRIAS = 4;
    private static final int TAKE_THE_KEY = 5;
    private static final int RELEASE_PRIAS = 6;
    private static final int BRING_THE_REPLY = 7;
    private static final int SHOW_THE_CERTIFICATE = 8;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 407)
                .items(
                        REISAS_LETTER,
                        PRIASS_1ND_TORN_LETTER,
                        PRIASS_2ND_TORN_LETTER,
                        PRIASS_3ND_TORN_LETTER,
                        PRIASS_4ND_TORN_LETTER,
                        MORETTIES_HERB,
                        MORETTIS_LETTER,
                        PRIASS_LETTER,
                        HONORARY_GUARD,
                        RUSTED_KEY);

        registerReoria(quest);
        registerMoretti(quest);
        registerPrias(quest);
        quest.talk(GUARD_BABENCO)
                .atStep(
                        COLLECT_THE_LETTER,
                        RETURN_TO_MORETTI,
                        FIND_PRIAS,
                        TAKE_THE_KEY,
                        RELEASE_PRIAS,
                        BRING_THE_REPLY,
                        SHOW_THE_CERTIFICATE)
                .open("30334-01.html");

        quest.kill(OL_MAHUM_PATROL)
                .atStep(COLLECT_THE_LETTER, RETURN_TO_MORETTI)
                .byKiller()
                .run(this::findAPieceOfTheLetter);
        quest.kill(OL_MAHUM_SENTRY)
                .atStep(TAKE_THE_KEY, RELEASE_PRIAS)
                .byKiller()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), RUSTED_KEY, 1, 1, 0.6)) {
                        kill.progress().advanceQuietlyTo(RELEASE_PRIAS);
                    }
                });
    }

    private void registerReoria(QuestRegistration quest) {
        quest.start(MASTER_REORIA)
                .offer("30328-01.htm")
                .requires(click -> click.player().getPlayerClass() != PlayerClass.ELVEN_SCOUT, "30328-02a.htm")
                .requires(click -> click.player().getPlayerClass() == PlayerClass.ELVEN_FIGHTER, "30328-02.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30328-03.htm")
                .requires(click -> !items.has(click.player(), REISAS_RECOMMENDATION), "30328-04.htm")
                .accept("ACCEPT", click -> {
                    items.give(click.player(), REISAS_LETTER, 1);
                    click.open("30328-05.htm");
                });
        quest.talkAfterwards(MASTER_REORIA, player -> items.has(player, REISAS_RECOMMENDATION))
                .open("30328-04.htm");
        quest.talk(MASTER_REORIA).atStep(MEET_MORETTI).open("30328-06.html");
        quest.giveAgain(items, MASTER_REORIA, REISAS_LETTER, MEET_MORETTI);
        quest.talk(MASTER_REORIA)
                .atStep(COLLECT_THE_LETTER, RETURN_TO_MORETTI, FIND_PRIAS, TAKE_THE_KEY, RELEASE_PRIAS, BRING_THE_REPLY)
                .open("30328-08.html");
        quest.talk(MASTER_REORIA).atStep(SHOW_THE_CERTIFICATE).run(talk -> {
            if (items.has(talk.player(), HONORARY_GUARD)) {
                reward(talk);
            } else {
                talk.open("30328-08.html");
            }
        });
    }

    private void registerMoretti(QuestRegistration quest) {
        quest.talk(GUARD_MORETTI).atStep(MEET_MORETTI).run(talk -> {
            if (items.has(talk.player(), REISAS_LETTER)) {
                talk.open("30337-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(GUARD_MORETTI, "30337-02.html").atStep(MEET_MORETTI).open();
        quest.link(GUARD_MORETTI, "30337-03.html").atStep(MEET_MORETTI).run(this::promiseToHelp);
        quest.talk(GUARD_MORETTI).atStep(COLLECT_THE_LETTER, RETURN_TO_MORETTI).run(this::putTheLetterTogether);
        quest.talk(GUARD_MORETTI)
                .atStep(FIND_PRIAS, TAKE_THE_KEY, RELEASE_PRIAS)
                .open("30337-09.html");
        quest.giveAgain(items, GUARD_MORETTI, MORETTIES_HERB, FIND_PRIAS, TAKE_THE_KEY, RELEASE_PRIAS);
        quest.giveAgain(items, GUARD_MORETTI, MORETTIS_LETTER, FIND_PRIAS, TAKE_THE_KEY, RELEASE_PRIAS);
        quest.talk(GUARD_MORETTI).atStep(BRING_THE_REPLY).run(this::handOverTheReply);
        quest.talk(GUARD_MORETTI).atStep(SHOW_THE_CERTIFICATE).open("30337-08.html");
        quest.giveAgain(items, GUARD_MORETTI, HONORARY_GUARD, SHOW_THE_CERTIFICATE);
    }

    private void registerPrias(QuestRegistration quest) {
        quest.talk(PRIAS).atStep(FIND_PRIAS, TAKE_THE_KEY, RELEASE_PRIAS).run(this::releasePrias);
        quest.talk(PRIAS).atStep(BRING_THE_REPLY).open("30426-04.html");
        quest.giveAgain(items, PRIAS, PRIASS_LETTER, BRING_THE_REPLY);
    }

    private void promiseToHelp(QuestClick click) {
        if (!items.take(click.player(), REISAS_LETTER, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(COLLECT_THE_LETTER);
        click.open("30337-03.html");
    }

    private void findAPieceOfTheLetter(QuestKill kill) {
        final Player player = kill.player();
        Arrays.stream(TORN_LETTERS)
                .filter(piece -> !items.has(player, piece))
                .findFirst()
                .ifPresent(piece -> {
                    items.give(player, piece, 1);
                    if (items.hasAll(player, TORN_LETTERS)) {
                        kill.progress().advanceTo(RETURN_TO_MORETTI);
                    } else {
                        quests.playFound(player);
                    }
                });
    }

    private void putTheLetterTogether(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, TORN_LETTERS)) {
            final boolean hasNone = Arrays.stream(TORN_LETTERS).noneMatch(piece -> items.has(player, piece));
            talk.open(hasNone ? "30337-04.html" : "30337-05.html");
            return;
        }

        items.takeAll(player, TORN_LETTERS);
        items.give(player, MORETTIES_HERB, 1);
        items.give(player, MORETTIS_LETTER, 1);
        talk.progress().advanceTo(FIND_PRIAS);
        talk.open("30337-06.html");
    }

    private void releasePrias(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, MORETTIES_HERB, MORETTIS_LETTER)) {
            talk.openNothingHere();
            return;
        }

        if (!items.has(player, RUSTED_KEY)) {
            if (talk.progress().isAtStep(FIND_PRIAS)) {
                talk.progress().advanceTo(TAKE_THE_KEY);
            }
            talk.open("30426-01.html");
            return;
        }

        items.takeAll(player, RUSTED_KEY, MORETTIES_HERB, MORETTIS_LETTER);
        items.give(player, PRIASS_LETTER, 1);
        talk.progress().advanceTo(BRING_THE_REPLY);
        talk.open("30426-02.html");
    }

    private void handOverTheReply(QuestTalk talk) {
        if (!items.take(talk.player(), PRIASS_LETTER, 1)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), HONORARY_GUARD, 1);
        talk.progress().advanceTo(SHOW_THE_CERTIFICATE);
        talk.open("30337-07.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.give(player, REISAS_RECOMMENDATION, 1);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320_534, 19_932);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456_128, 26_630);
        } else {
            quests.rewardExperience(player, 591_724, 33_328);
        }
        items.rewardAdena(player, 163_800);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30328-07.html");
    }
}
