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
package app.l2nx.highfive.scripts.quests.Q00061_LawEnforcement;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.subclass.ClassTransfers;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;

/**
 * Law Enforcement (61)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00061_LawEnforcement implements Script {
    // NPCs
    private static final int LIANE = 32222;
    private static final int KEKROPUS = 32138;
    private static final int EINDBURGH = 32469;

    // Misc
    private static final int MIN_LEVEL = 76;

    private static final int VISIT_KEKROPUS = 1;
    private static final int FIND_THE_SUCCESSOR = 2;

    // How far a talk has got within a step; the journal of the client does not tell it.
    private static final QuestCounter ANSWER_TO_KEKROPUS = QuestCounter.named("answerToKekropus");
    private static final int KNOWS_THE_ORIGINS = 1;
    private static final int DOES_NOT_KNOW_THEM = 2;
    private static final QuestCounter ASKED_BY_EINDBURGH = QuestCounter.named("askedByEindburgh");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 61);

        quest.start(LIANE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32222-05.htm")
                .requires(player -> player.getPlayerClass() == PlayerClass.INSPECTOR, "32222-04.htm")
                .offer("32222-01.htm")
                .pages("32222-02.htm")
                .accept("32222-03.htm");
        quest.talk(LIANE).atStep(VISIT_KEKROPUS).run(talk -> openIf(talk, this::isUnanswered, "32222-06.html"));

        quest.talk(KEKROPUS).atStep(VISIT_KEKROPUS).run(this::talkWithKekropus);
        quest.talk(KEKROPUS).atStep(FIND_THE_SUCCESSOR).run(talk -> openIf(talk, this::isNotYetAsked, "32138-10.html"));
        for (String page : new String[] {"32138-01.html", "32138-02.html"}) {
            quest.link(KEKROPUS, page).atStep(VISIT_KEKROPUS).run(click -> openIf(click, this::isUnanswered, page));
        }
        quest.link(KEKROPUS, "32138-03.html")
                .atStep(VISIT_KEKROPUS)
                .run(click -> answer(click, KNOWS_THE_ORIGINS, "32138-03.html"));
        quest.link(KEKROPUS, "32138-09.html")
                .atStep(VISIT_KEKROPUS)
                .run(click -> answer(click, DOES_NOT_KNOW_THEM, "32138-09.html"));
        for (String page : new String[] {"32138-04.html", "32138-05.html", "32138-06.html", "32138-07.html"}) {
            quest.link(KEKROPUS, page).atStep(VISIT_KEKROPUS).run(click -> openIf(click, this::isAnswered, page));
        }
        quest.link(KEKROPUS, "32138-08.html").atStep(VISIT_KEKROPUS).run(this::sendToEindburgh);

        quest.talk(EINDBURGH)
                .atStep(FIND_THE_SUCCESSOR)
                .run(talk -> talk.open(isNotYetAsked(talk.progress()) ? "32469-01.html" : "32469-02.html"));
        quest.link(EINDBURGH, "32469-02.html").atStep(FIND_THE_SUCCESSOR).run(this::hearEindburgh);
        for (String page :
                new String[] {"32469-03.html", "32469-04.html", "32469-05.html", "32469-06.html", "32469-07.html"}) {
            quest.link(EINDBURGH, page)
                    .atStep(FIND_THE_SUCCESSOR)
                    .run(click -> openIf(click, progress -> !isNotYetAsked(progress), page));
        }
        for (String page : new String[] {"32469-08.html", "32469-09.html"}) {
            quest.link(EINDBURGH, page).atStep(FIND_THE_SUCCESSOR).run(click -> becomeJudicator(click, page));
        }
    }

    private boolean isUnanswered(QuestProgress progress) {
        return progress.get(ANSWER_TO_KEKROPUS) == 0;
    }

    private boolean isAnswered(QuestProgress progress) {
        return !isUnanswered(progress);
    }

    private boolean isNotYetAsked(QuestProgress progress) {
        return progress.get(ASKED_BY_EINDBURGH) == 0;
    }

    private static void openIf(QuestTalk talk, Predicate<QuestProgress> condition, String page) {
        if (condition.test(talk.progress())) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private static void openIf(QuestClick click, Predicate<QuestProgress> condition, String page) {
        if (condition.test(click.progress())) {
            click.open(page);
        }
    }

    private void talkWithKekropus(QuestTalk talk) {
        talk.open(
                switch (talk.progress().get(ANSWER_TO_KEKROPUS)) {
                    case KNOWS_THE_ORIGINS -> "32138-03.html";
                    case DOES_NOT_KNOW_THEM -> "32138-09.html";
                    default -> "32138-01.html";
                });
    }

    private void answer(QuestClick click, int answer, String page) {
        if (isUnanswered(click.progress())) {
            click.progress().set(ANSWER_TO_KEKROPUS, answer);
            click.open(page);
        }
    }

    private void sendToEindburgh(QuestClick click) {
        if (isAnswered(click.progress())) {
            click.progress().advanceTo(FIND_THE_SUCCESSOR);
            click.open("32138-08.html");
        }
    }

    private void hearEindburgh(QuestClick click) {
        if (isNotYetAsked(click.progress())) {
            click.progress().set(ASKED_BY_EINDBURGH, 1);
            click.open("32469-02.html");
        }
    }

    private void becomeJudicator(QuestClick click, String page) {
        final Player player = click.player();
        if (isNotYetAsked(click.progress())) {
            return;
        }
        // The class may have been changed on the way.
        if (player.getPlayerClass() != PlayerClass.INSPECTOR) {
            click.openNothingHere();
            return;
        }

        ClassTransfers.transfer(player, PlayerClass.JUDICATOR.getId());
        items.rewardAdena(player, 26000);
        click.progress().finish();
        click.open(page);
    }
}
