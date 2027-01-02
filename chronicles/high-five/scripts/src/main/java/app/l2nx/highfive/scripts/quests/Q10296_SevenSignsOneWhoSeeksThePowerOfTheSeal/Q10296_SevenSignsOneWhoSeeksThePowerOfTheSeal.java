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
package app.l2nx.highfive.scripts.quests.Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10295_SevenSignsSolinasTomb.Q10295_SevenSignsSolinasTomb;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, One Who Seeks the Power of the Seal (10296)
 * @author Adry_85
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal implements Script {
    // NPCs
    private static final int HARDIN = 30832;
    private static final int WOOD = 32593;
    private static final int FRANZ = 32597;
    private static final int ELCADIA_IN_THE_TENT = 32784;
    private static final int ELCADIA_IN_THE_MONASTERY = 32787;
    private static final int ERISS_EVIL_THOUGHTS = 32792;
    private static final int ODD_GLOBE = 32815;

    // Reward
    private static final int CERTIFICATE_OF_DAWN = 17265;

    // Misc
    private static final int MIN_LEVEL = 81;

    private static final int LISTEN_TO_ERIS = 1;
    private static final int DEFEAT_THE_INTRUDER = 2;
    private static final int RETURN_TO_THE_TENT = 3;
    private static final int MEET_HARDIN = 4;
    private static final int REPORT_TO_FRANZ = 5;

    /** 1 once Etis van Etina is dead: the step stays until Elcadia has spoken of him. */
    private static final QuestCounter ETIS_DEFEATED = QuestCounter.named("etisDefeated");

    private final Quests quests;
    private final Items items;

    /** For the script of the monastery, which has no instance of this one. */
    public static void defeatEtis(Quests quests, Player player) {
        final QuestProgress progress = progressOf(quests, player);
        if (progress.isAtStep(DEFEAT_THE_INTRUDER)) {
            progress.set(ETIS_DEFEATED, 1);
        }
    }

    /** For the script of the tent: also who has left the monastery without a word to Elcadia. */
    public static boolean isExpectedInTheTent(Quests quests, Player player) {
        return isExpectedInTheTent(progressOf(quests, player));
    }

    private static QuestProgress progressOf(Quests quests, Player player) {
        return quests.of(player, Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.class);
    }

    private static boolean isExpectedInTheTent(QuestProgress progress) {
        return progress.isAtStep(RETURN_TO_THE_TENT) || hasJustDefeatedEtis(progress);
    }

    private static boolean hasJustDefeatedEtis(QuestProgress progress) {
        return progress.isAtStep(DEFEAT_THE_INTRUDER) && (progress.get(ETIS_DEFEATED) == 1);
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10296);

        registerMonastery(quest);
        registerTent(quest);

        quest.talk(HARDIN)
                .atStep(LISTEN_TO_ERIS, DEFEAT_THE_INTRUDER, RETURN_TO_THE_TENT)
                .open("30832-01.html");
        quest.talk(HARDIN).atStep(MEET_HARDIN).open("30832-02.html");
        quest.link(HARDIN, "30832-03.html").atStep(MEET_HARDIN).open();
        quest.link(HARDIN, "30832-04.html").atStep(MEET_HARDIN).run(click -> {
            click.progress().advanceTo(REPORT_TO_FRANZ);
            click.open("30832-04.html");
        });
        quest.talk(HARDIN).atStep(REPORT_TO_FRANZ).open("30832-04.html");

        quest.talk(WOOD)
                .atStep(LISTEN_TO_ERIS, DEFEAT_THE_INTRUDER, RETURN_TO_THE_TENT, MEET_HARDIN)
                .open("32593-01.html");
        quest.talk(WOOD).atStep(REPORT_TO_FRANZ).open("32593-02.html");
        quest.link(WOOD, "32593-03.html").atStep(REPORT_TO_FRANZ).open();

        quest.talk(FRANZ).atStep(REPORT_TO_FRANZ).open("32597-01.html");
        quest.link(FRANZ, "32597-02.html").atStep(REPORT_TO_FRANZ).open();
        quest.link(FRANZ, "32597-03.html").atStep(REPORT_TO_FRANZ).run(this::reward);
    }

    private void registerMonastery(QuestRegistration quest) {
        quest.start(ERISS_EVIL_THOUGHTS)
                .onlyFor(player -> (player.getLevel() >= MIN_LEVEL) && hasSeenTheTomb(player))
                .offer("32792-01.htm")
                .pages("32792-02.htm")
                .accept("32792-03.htm");
        quest.talkAfterwards(ERISS_EVIL_THOUGHTS).open("32792-04.html");
        quest.talk(ERISS_EVIL_THOUGHTS).atStep(LISTEN_TO_ERIS).run(talk -> {
            talk.progress().advanceTo(DEFEAT_THE_INTRUDER);
            talk.open("32792-05.html");
        });
        quest.talk(ERISS_EVIL_THOUGHTS).atStep(DEFEAT_THE_INTRUDER).run(talk -> {
            if (hasJustDefeatedEtis(talk.progress())) {
                talk.openNothingHere();
            } else {
                talk.open("32792-06.html");
            }
        });

        // The globe begins nothing: it brings who may begin back to Eris.
        quest.start(ODD_GLOBE).onlyFor(this::hasSeenTheTomb).closed("32815-01.html");
        quest.talk(ODD_GLOBE).atStep(LISTEN_TO_ERIS).open("32815-01.html");
        quest.talk(ODD_GLOBE)
                .atStep(DEFEAT_THE_INTRUDER)
                .run(talk -> talk.open(hasJustDefeatedEtis(talk.progress()) ? "32815-02.html" : "32815-01.html"));
        quest.talk(ODD_GLOBE)
                .atStep(RETURN_TO_THE_TENT, MEET_HARDIN, REPORT_TO_FRANZ)
                .open("32815-02.html");

        quest.talk(ELCADIA_IN_THE_MONASTERY).atStep(LISTEN_TO_ERIS).open("32787-02.html");
        quest.talk(ELCADIA_IN_THE_MONASTERY).atStep(DEFEAT_THE_INTRUDER).run(talk -> {
            if (hasJustDefeatedEtis(talk.progress())) {
                talk.progress().advanceTo(RETURN_TO_THE_TENT);
                talk.open("32787-04.html");
            } else {
                talk.open("32787-03.html");
            }
        });
        quest.talk(ELCADIA_IN_THE_MONASTERY)
                .atStep(RETURN_TO_THE_TENT, MEET_HARDIN, REPORT_TO_FRANZ)
                .open("32787-04.html");
    }

    private boolean hasSeenTheTomb(Player player) {
        return quests.of(player, Q10295_SevenSignsSolinasTomb.class).isCompleted();
    }

    private void registerTent(QuestRegistration quest) {
        quest.talk(ELCADIA_IN_THE_TENT)
                .atStep(DEFEAT_THE_INTRUDER, RETURN_TO_THE_TENT)
                .run(this::welcome);
        quest.link(ELCADIA_IN_THE_TENT, "32784-02.html")
                .atStep(DEFEAT_THE_INTRUDER, RETURN_TO_THE_TENT)
                .run(click -> {
                    if (isExpectedInTheTent(click.progress())) {
                        click.open("32784-02.html");
                    }
                });
        quest.link(ELCADIA_IN_THE_TENT, "32784-03.html")
                .atStep(DEFEAT_THE_INTRUDER, RETURN_TO_THE_TENT)
                .run(click -> {
                    if (isExpectedInTheTent(click.progress())) {
                        click.progress().advanceTo(MEET_HARDIN);
                        click.open("32784-03.html");
                    }
                });
        quest.talk(ELCADIA_IN_THE_TENT).atStep(MEET_HARDIN, REPORT_TO_FRANZ).open("32784-04.html");
    }

    private void welcome(QuestTalk talk) {
        if (isExpectedInTheTent(talk.progress())) {
            talk.open("32784-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void reward(QuestClick click) {
        if (PlayerClasses.of(click.player()).isSubclassInPlay()) {
            click.open("32597-03.html");
            return;
        }

        quests.rewardExperience(click.player(), 125_000_000, 12_500_000);
        items.give(click.player(), CERTIFICATE_OF_DAWN, 1);
        click.progress().finish();
        click.open("32597-04.html");
    }
}
