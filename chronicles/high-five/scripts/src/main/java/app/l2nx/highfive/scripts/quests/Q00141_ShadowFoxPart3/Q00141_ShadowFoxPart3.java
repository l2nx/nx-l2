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
package app.l2nx.highfive.scripts.quests.Q00141_ShadowFoxPart3;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00140_ShadowFoxPart2.Q00140_ShadowFoxPart2;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Shadow Fox - 3 (141)
 * @author Nono
 */
@RequiredArgsConstructor
public final class Q00141_ShadowFoxPart3 implements Script {
    // NPCs
    private static final int NATOOLS = 30894;

    // Monsters, with the chance of a report
    private static final Map<Integer, Double> MOBS = Map.of(
            20135, 0.53, // Alligator
            20791, 1.0, // Crokian Warrior
            20792, 0.92); // Farhite

    // Items
    private static final int PREDECESSORS_REPORT = 10350;
    private static final int REPORTS_NEEDED = 30;

    // Misc
    private static final int MIN_LEVEL = 37;
    private static final int MAX_REWARD_LEVEL = 42;

    private static final int HIGH_GRADE_TEST = 1;
    private static final int WHAT_THE_PREDECESSOR_LEFT = 2;
    private static final int PREDECESSORS_REPORTS = 3;
    private static final int SELECT = 4;

    /** 1 once Natools has the reports, 2 once he has told of the two requests. */
    private static final QuestCounter BRIEFING = QuestCounter.named("briefing");

    private static final int REPORTS_HANDED_IN = 1;
    private static final int TOLD_OF_THE_REQUESTS = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 141).items(PREDECESSORS_REPORT);

        quest.start(NATOOLS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30894-02.htm")
                .requires(
                        player -> quests.of(player, Q00140_ShadowFoxPart2.class).isCompleted(), "30894-00.html")
                .offer("30894-01.htm")
                .accept("30894-03.htm");

        registerTest(quest);
        registerBriefing(quest);
        registerChoice(quest);
    }

    private void registerTest(QuestRegistration quest) {
        quest.talk(NATOOLS).atStep(HIGH_GRADE_TEST).open("30894-04.html");
        quest.link(NATOOLS, "30894-05.html").atStep(HIGH_GRADE_TEST).open();
        quest.link(NATOOLS, "30894-06.html").atStep(HIGH_GRADE_TEST).run(click -> {
            click.progress().advanceTo(WHAT_THE_PREDECESSOR_LEFT);
            click.open("30894-06.html");
        });
        quest.talk(NATOOLS).atStep(WHAT_THE_PREDECESSOR_LEFT).open("30894-07.html");
        quest.kill(MOBS.keySet().stream().mapToInt(Integer::intValue).toArray())
                .atStep(WHAT_THE_PREDECESSOR_LEFT)
                .byRandomMember()
                .run(this::collectAReport);
    }

    private void registerBriefing(QuestRegistration quest) {
        quest.talk(NATOOLS).atStep(PREDECESSORS_REPORTS).run(this::brief);
        quest.link(NATOOLS, "30894-10.html", "30894-11.html", "30894-12.html", "30894-13.html", "30894-14.html")
                .atStep(PREDECESSORS_REPORTS)
                .open();
        quest.link(NATOOLS, "30894-15.html").atStep(PREDECESSORS_REPORTS).run(click -> {
            if (click.progress().get(BRIEFING) >= REPORTS_HANDED_IN) {
                click.progress().set(BRIEFING, TOLD_OF_THE_REQUESTS);
                click.open("30894-15.html");
            }
        });
        quest.link(NATOOLS, "30894-16.html", "30894-17.html")
                .atStep(PREDECESSORS_REPORTS)
                .open();
        quest.link(NATOOLS, "30894-18.html").atStep(PREDECESSORS_REPORTS).run(click -> {
            if (click.progress().get(BRIEFING) == TOLD_OF_THE_REQUESTS) {
                click.progress().advanceTo(SELECT);
                click.open("30894-18.html");
            }
        });
    }

    private void registerChoice(QuestRegistration quest) {
        quest.talk(NATOOLS).atStep(SELECT).open("30894-19.html");
        quest.link(NATOOLS, "30894-19.html", "30894-20.html").atStep(SELECT).open();
        quest.link(NATOOLS, "30894-21.html").atStep(SELECT).run(this::reward);
    }

    private void collectAReport(QuestKill kill) {
        if (items.collect(
                kill.player(),
                kill.npc(),
                PREDECESSORS_REPORT,
                1,
                REPORTS_NEEDED,
                MOBS.get(kill.npc().getId()))) {
            kill.progress().advanceQuietlyTo(PREDECESSORS_REPORTS);
        }
    }

    private void brief(QuestTalk talk) {
        switch (talk.progress().get(BRIEFING)) {
            case REPORTS_HANDED_IN -> talk.open("30894-09.html");
            case TOLD_OF_THE_REQUESTS -> talk.open("30894-16.html");
            default -> {
                items.takeAll(talk.player(), PREDECESSORS_REPORT);
                talk.progress().set(BRIEFING, REPORTS_HANDED_IN);
                talk.open("30894-08.html");
            }
        }
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        items.rewardAdena(player, 88_888);
        if (player.getLevel() <= MAX_REWARD_LEVEL) {
            quests.rewardExperience(player, 278_005, 17_058);
        }
        click.progress().finish();
        click.open("30894-21.html");
    }
}
