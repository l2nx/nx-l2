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
package app.l2nx.highfive.scripts.quests.Q00115_TheOtherSideOfTruth;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * The Other Side of Truth (115)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00115_TheOtherSideOfTruth implements Script {
    // NPCs
    private static final int MISA = 32018;
    private static final int RAFFORTY = 32020;
    private static final int KIER = 32022;
    private static final int[] ICE_SCULPTURES = {32021, 32077, 32078, 32079};

    // Items
    private static final int MISAS_LETTER = 8079;
    private static final int RAFFORTYS_LETTER = 8080;
    private static final int PIECE_OF_TABLET = 8081;
    private static final int REPORT_PIECE = 8082;

    // Misc
    private static final int MIN_LEVEL = 53;

    private static final int MEET_MISA = 1;
    private static final int BRING_HER_LETTER = 2;
    private static final int UNDER_SUSPICION = 3;
    private static final int SUDDEN_OFFER = 4;
    private static final int MOMENTARY_WAIT = 5;
    private static final int GO_BACK_TO_MISA = 6;
    private static final int SEARCH_THE_SCULPTURES = 7;
    private static final int MEET_KIER = 8;
    private static final int BRING_THE_REPORT = 9;
    private static final int DECIPHER_THE_REPORT = 10;
    private static final int SEARCH_FOR_THE_TABLET = 11;
    private static final int BRING_THE_TABLET = 12;

    /** One bit for each sculpture. */
    private static final QuestCounter SEARCHED = QuestCounter.named("searchedSculptures");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 115).items(MISAS_LETTER, RAFFORTYS_LETTER, PIECE_OF_TABLET, REPORT_PIECE);

        registerRafforty(quest);
        registerMisa(quest);
        registerKier(quest);
        for (int i = 0; i < ICE_SCULPTURES.length; i++) {
            registerSculpture(quest, ICE_SCULPTURES[i], 1 << i);
        }
    }

    private void registerRafforty(QuestRegistration quest) {
        quest.start(RAFFORTY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32020-03.html")
                .offer("32020-01.htm")
                .accept("32020-02.html");
        quest.talk(RAFFORTY).atStep(MEET_MISA).open("32020-04.html");

        quest.talk(RAFFORTY)
                .atStep(BRING_HER_LETTER)
                .run(talk -> talk.open(items.has(talk.player(), MISAS_LETTER) ? "32020-06.html" : "32020-05.html"));
        quest.link(RAFFORTY, "32020-08.html").atStep(BRING_HER_LETTER).open();
        quest.link(RAFFORTY, "32020-07.html").atStep(BRING_HER_LETTER).run(click -> {
            items.takeAll(click.player(), MISAS_LETTER);
            click.progress().advanceTo(UNDER_SUSPICION);
            click.open("32020-07.html");
        });

        quest.talk(RAFFORTY).atStep(UNDER_SUSPICION).open("32020-16.html");
        quest.link(RAFFORTY, "32020-09.html").atStep(UNDER_SUSPICION).open();
        quest.link(RAFFORTY, "32020-10.html").atStep(UNDER_SUSPICION).run(click -> {
            click.progress().advanceTo(SUDDEN_OFFER);
            click.open("32020-10.html");
        });
        quest.link(RAFFORTY, "32020-11.html").atStep(UNDER_SUSPICION).run(click -> {
            click.progress().advanceTo(SUDDEN_OFFER);
            click.open("32020-11.html");
        });
        quest.link(RAFFORTY, "32020-12.html").atStep(UNDER_SUSPICION).run(click -> {
            click.progress().finishRepeatable();
            click.open("32020-12.html");
        });

        quest.talk(RAFFORTY).atStep(SUDDEN_OFFER).open("32020-17.html");
        quest.link(RAFFORTY, "32020-13.html", "32020-14.html")
                .atStep(SUDDEN_OFFER)
                .open();
        quest.link(RAFFORTY, "32020-15.html").atStep(SUDDEN_OFFER).run(click -> {
            click.progress().advanceTo(MOMENTARY_WAIT);
            click.player().tell(QuestSound.AMBSOUND_WINGFLAP.getEvent());
            click.open("32020-15.html");
        });

        quest.talk(RAFFORTY).atStep(MOMENTARY_WAIT).run(talk -> {
            items.give(talk.player(), RAFFORTYS_LETTER, 1);
            talk.progress().advanceTo(GO_BACK_TO_MISA);
            talk.open("32020-18.html");
        });
        quest.talk(RAFFORTY)
                .atStep(GO_BACK_TO_MISA)
                .run(talk -> openOrGiveAgain(talk, RAFFORTYS_LETTER, "32020-19.html", "32020-20.html"));
        quest.talk(RAFFORTY).atStep(SEARCH_THE_SCULPTURES, MEET_KIER).open("32020-21.html");

        quest.talk(RAFFORTY).atStep(BRING_THE_REPORT).run(talk -> {
            if (items.has(talk.player(), REPORT_PIECE)) {
                talk.open("32020-22.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(RAFFORTY, "32020-23.html").atStep(BRING_THE_REPORT).run(click -> {
            if (!items.take(click.player(), REPORT_PIECE, 1)) {
                click.openNothingHere();
                return;
            }
            click.progress().advanceTo(DECIPHER_THE_REPORT);
            click.open("32020-23.html");
        });

        quest.talk(RAFFORTY).atStep(DECIPHER_THE_REPORT).open("32020-24.html");
        quest.link(RAFFORTY, "finish")
                .atStep(DECIPHER_THE_REPORT)
                .run(click -> askForTheTablet(click, "32020-25.html", "32020-26.html"));
        quest.link(RAFFORTY, "finish2")
                .atStep(DECIPHER_THE_REPORT)
                .run(click -> askForTheTablet(click, "32020-27.html", "32020-28.html"));
        quest.talk(RAFFORTY).atStep(SEARCH_FOR_THE_TABLET, BRING_THE_TABLET).run(talk -> {
            if (items.has(talk.player(), PIECE_OF_TABLET)) {
                reward(talk.player(), talk.progress());
                talk.open("32020-30.html");
            } else {
                talk.open("32020-29.html");
            }
        });
    }

    private void registerMisa(QuestRegistration quest) {
        quest.talk(MISA).atStep(MEET_MISA).run(talk -> {
            items.give(talk.player(), MISAS_LETTER, 1);
            talk.progress().advanceTo(BRING_HER_LETTER);
            talk.open("32018-01.html");
        });
        quest.talk(MISA).atStep(BRING_HER_LETTER).open("32018-02.html");
        quest.giveAgain(items, MISA, MISAS_LETTER, BRING_HER_LETTER);
        quest.talk(MISA).atStep(UNDER_SUSPICION, SUDDEN_OFFER).open("32018-03.html");
        quest.talk(MISA).atStep(GO_BACK_TO_MISA).run(talk -> {
            if (items.has(talk.player(), RAFFORTYS_LETTER)) {
                talk.open("32018-04.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(MISA, "32018-05.html").atStep(GO_BACK_TO_MISA).run(click -> {
            if (!items.take(click.player(), RAFFORTYS_LETTER, 1)) {
                click.openNothingHere();
                return;
            }
            click.progress().advanceTo(SEARCH_THE_SCULPTURES);
            click.open("32018-05.html");
        });
        quest.talk(MISA).atStep(SEARCH_THE_SCULPTURES).open("32018-06.html");
    }

    private void registerKier(QuestRegistration quest) {
        quest.talk(KIER).atStep(MEET_KIER).open("32022-01.html");
        quest.link(KIER, "32022-02.html").atStep(MEET_KIER).run(click -> {
            items.give(click.player(), REPORT_PIECE, 1);
            click.progress().advanceTo(BRING_THE_REPORT);
            click.open("32022-02.html");
        });
        quest.talk(KIER)
                .atStep(BRING_THE_REPORT)
                .run(talk -> openOrGiveAgain(talk, REPORT_PIECE, "32022-03.html", "32022-04.html"));
        quest.talk(KIER).atStep(SEARCH_FOR_THE_TABLET).open("32022-05.html");
    }

    private void registerSculpture(QuestRegistration quest, int sculpture, int bit) {
        quest.talk(sculpture).atStep(SEARCH_THE_SCULPTURES).run(talk -> search(talk, bit));
        quest.link(sculpture, "32021-02.html").atStep(SEARCH_THE_SCULPTURES).run(click -> {
            if (isThirdSearched(click.progress(), bit)) {
                markSearched(click.progress(), bit);
                items.give(click.player(), PIECE_OF_TABLET, 1);
                click.open("32021-02.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.link(sculpture, "32021-03.html").atStep(SEARCH_THE_SCULPTURES).run(click -> {
            if (isThirdSearched(click.progress(), bit)) {
                markSearched(click.progress(), bit);
                click.open("32021-03.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.link(sculpture, "32021-06.html").atStep(SEARCH_THE_SCULPTURES).run(click -> {
            if (isLastSearched(click.progress(), bit)) {
                click.progress().advanceQuietlyTo(MEET_KIER);
                click.open("32021-06.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.talk(sculpture).atStep(MEET_KIER).open("32021-08.html");
        quest.talk(sculpture).atStep(SEARCH_FOR_THE_TABLET, BRING_THE_TABLET).run(talk -> {
            openOrGiveAgain(talk, PIECE_OF_TABLET, "32021-10.html", "32021-09.html");
            if (talk.progress().isAtStep(SEARCH_FOR_THE_TABLET)) {
                talk.progress().advanceTo(BRING_THE_TABLET);
            }
        });
    }

    /** Whichever the player begins with: nothing at the first two, the tablet at the third, the way to Kier at the last. */
    private static void search(QuestTalk talk, int bit) {
        final QuestProgress progress = talk.progress();
        if (isSearched(progress, bit)) {
            talk.open("32021-04.html");
        } else if (isThirdSearched(progress, bit)) {
            talk.open("32021-01.html");
        } else if (isLastSearched(progress, bit)) {
            talk.open("32021-05.html");
        } else {
            markSearched(progress, bit);
            talk.open("32021-07.html");
        }
    }

    private static boolean isSearched(QuestProgress progress, int bit) {
        return (progress.get(SEARCHED) & bit) != 0;
    }

    private static boolean isThirdSearched(QuestProgress progress, int bit) {
        return !isSearched(progress, bit) && (Integer.bitCount(progress.get(SEARCHED)) == 2);
    }

    private static boolean isLastSearched(QuestProgress progress, int bit) {
        return !isSearched(progress, bit) && (Integer.bitCount(progress.get(SEARCHED)) == 3);
    }

    private static void markSearched(QuestProgress progress, int bit) {
        progress.set(SEARCHED, progress.get(SEARCHED) | bit);
    }

    private void openOrGiveAgain(QuestTalk talk, int itemId, String page, String pageWithTheItem) {
        if (items.has(talk.player(), itemId)) {
            talk.open(page);
        } else {
            items.give(talk.player(), itemId, 1);
            talk.open(pageWithTheItem);
        }
    }

    private void askForTheTablet(QuestClick click, String thanks, String request) {
        if (items.has(click.player(), PIECE_OF_TABLET)) {
            reward(click.player(), click.progress());
            click.open(thanks);
            return;
        }

        click.progress().advanceTo(SEARCH_FOR_THE_TABLET);
        click.player().tell(QuestSound.AMBSOUND_THUNDER.getEvent());
        click.open(request);
    }

    private void reward(Player player, QuestProgress progress) {
        items.rewardAdena(player, 115_673);
        quests.rewardExperience(player, 493_595, 40_442);
        progress.finish();
    }
}
