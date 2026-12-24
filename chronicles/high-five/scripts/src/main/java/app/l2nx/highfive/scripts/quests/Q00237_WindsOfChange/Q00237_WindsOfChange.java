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
package app.l2nx.highfive.scripts.quests.Q00237_WindsOfChange;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00238_SuccessFailureOfBusiness.Q00238_SuccessFailureOfBusiness;
import app.l2nx.highfive.scripts.quests.Q00239_WontYouJoinUs.Q00239_WontYouJoinUs;
import lombok.RequiredArgsConstructor;

/**
 * Winds of Change (237)<br>
 * Original Jython script by Bloodshed.
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00237_WindsOfChange implements Script {
    // NPCs
    private static final int FLAUEN = 30899;
    private static final int IASON = 30969;
    private static final int ROMAN = 30897;
    private static final int MORELYN = 30925;
    private static final int HELVETICA = 32641;
    private static final int ATHENIA = 32643;

    // Items
    private static final int FLAUENS_LETTER = 14862;
    private static final int DOSKOZER_LETTER = 14863;
    private static final int ATHENIA_LETTER = 14864;
    private static final int VICINITY_OF_FOS = 14865;
    private static final int SUPPORT_CERTIFICATE = 14866;

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final int MEET_IASON = 1;
    private static final int MEET_ROMAN = 2;
    private static final int MEET_MORELYN = 3;
    private static final int CHOOSE_A_SIDE = 4;
    private static final int SUPPORT_HELVETICA = 5;
    private static final int SUPPORT_ATHENIA = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 237).items(FLAUENS_LETTER, DOSKOZER_LETTER, ATHENIA_LETTER);

        registerFlauen(quest);
        registerIason(quest);

        quest.talk(ROMAN).atStep(MEET_ROMAN).open("30897-01.html");
        quest.link(ROMAN, "30897-02.html").atStep(MEET_ROMAN).open();
        quest.link(ROMAN, "30897-03.html").atStep(MEET_ROMAN).run(click -> {
            click.progress().advanceTo(MEET_MORELYN);
            click.open("30897-03.html");
        });
        quest.talk(ROMAN).atStep(MEET_MORELYN, CHOOSE_A_SIDE).open("30897-04.html");

        quest.talk(MORELYN).atStep(MEET_MORELYN).open("30925-01.html");
        quest.link(MORELYN, "30925-02.html").atStep(MEET_MORELYN).open();
        quest.link(MORELYN, "30925-03.html").atStep(MEET_MORELYN).run(click -> {
            click.progress().advanceTo(CHOOSE_A_SIDE);
            click.open("30925-03.html");
        });
        quest.talk(MORELYN).atStep(CHOOSE_A_SIDE).open("30925-04.html");

        quest.talk(HELVETICA).atStep(SUPPORT_HELVETICA).open("32641-01.html");
        quest.link(HELVETICA, "32641-02.html").atStep(SUPPORT_HELVETICA).run(click -> {
            reward(click, VICINITY_OF_FOS);
            click.open("32641-02.html");
        });
        quest.talk(HELVETICA).atStep(SUPPORT_ATHENIA).open("32641-04.html");
        quest.talkAfterwards(HELVETICA)
                .run(talk -> talk.open(
                        hasSupported(talk.player(), VICINITY_OF_FOS, Q00238_SuccessFailureOfBusiness.class)
                                ? "32641-03.html"
                                : "32641-05.html"));

        quest.talk(ATHENIA).atStep(SUPPORT_ATHENIA).open("32643-01.html");
        quest.link(ATHENIA, "32643-02.html").atStep(SUPPORT_ATHENIA).run(click -> {
            reward(click, SUPPORT_CERTIFICATE);
            click.open("32643-02.html");
        });
        quest.talk(ATHENIA).atStep(SUPPORT_HELVETICA).open("32643-04.html");
        quest.talkAfterwards(ATHENIA)
                .run(talk -> talk.open(
                        hasSupported(talk.player(), SUPPORT_CERTIFICATE, Q00239_WontYouJoinUs.class)
                                ? "32643-03.html"
                                : "32643-05.html"));
    }

    private void registerFlauen(QuestRegistration quest) {
        quest.start(FLAUEN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30899-00.html")
                .offer("30899-01.htm")
                .pages("30899-02.htm", "30899-03.htm", "30899-04.htm", "30899-05.htm")
                .accept("30899-06.html", click -> {
                    items.give(click.player(), FLAUENS_LETTER, 1);
                    click.open("30899-06.html");
                });
        quest.talk(FLAUEN).atStep(MEET_IASON, CHOOSE_A_SIDE).open("30899-07.html");
        quest.talk(FLAUEN).atStep(MEET_ROMAN).open("30899-10.html");
        quest.talk(FLAUEN).atStep(MEET_MORELYN).open("30899-11.html");
        quest.talk(FLAUEN).atStep(SUPPORT_HELVETICA, SUPPORT_ATHENIA).open("30899-08.html");
        quest.talkAfterwards(FLAUEN).open("30899-09.html");
    }

    private void registerIason(QuestRegistration quest) {
        quest.talk(IASON).atStep(MEET_IASON).open("30969-01.html");
        quest.link(IASON, "30969-02.html").atStep(MEET_IASON).run(click -> {
            items.takeAll(click.player(), FLAUENS_LETTER);
            click.open("30969-02.html");
        });
        quest.link(IASON, "30969-03.html", "30969-03a.html", "30969-03b.html", "30969-04.html")
                .atStep(MEET_IASON)
                .open();
        quest.link(IASON, "30969-05.html").atStep(MEET_IASON).run(click -> {
            click.progress().advanceTo(MEET_ROMAN);
            click.open("30969-05.html");
        });
        quest.talk(IASON).atStep(MEET_ROMAN, MEET_MORELYN).open("30969-06.html");

        quest.talk(IASON).atStep(CHOOSE_A_SIDE).open("30969-07.html");
        quest.link(IASON, "30969-08.html", "30969-08a.html", "30969-08b.html", "30969-08c.html")
                .atStep(CHOOSE_A_SIDE)
                .open();
        quest.link(IASON, "30969-09.html").atStep(CHOOSE_A_SIDE).run(click -> {
            items.give(click.player(), DOSKOZER_LETTER, 1);
            click.progress().advanceTo(SUPPORT_HELVETICA);
            click.open("30969-09.html");
        });
        quest.link(IASON, "30969-10.html").atStep(CHOOSE_A_SIDE).run(click -> {
            items.give(click.player(), ATHENIA_LETTER, 1);
            click.progress().advanceTo(SUPPORT_ATHENIA);
            click.open("30969-10.html");
        });
        quest.talk(IASON).atStep(SUPPORT_HELVETICA, SUPPORT_ATHENIA).open("30969-11.html");
    }

    /** @param certificate opens the next quest, the one of the side the player has chosen */
    private void reward(QuestClick click, int certificate) {
        items.rewardAdena(click.player(), 213_876);
        items.give(click.player(), certificate, 1);
        quests.rewardExperience(click.player(), 892_773, 60_012);
        click.progress().finish();
    }

    /** The next quest takes the certificate away. */
    private boolean hasSupported(Player player, int certificate, Class<?> nextQuest) {
        return items.has(player, certificate) || quests.of(player, nextQuest).isCompleted();
    }
}
