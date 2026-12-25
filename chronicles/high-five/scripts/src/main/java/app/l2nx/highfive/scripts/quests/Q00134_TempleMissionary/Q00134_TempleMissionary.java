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
package app.l2nx.highfive.scripts.quests.Q00134_TempleMissionary;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Temple Missionary (134)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00134_TempleMissionary implements Script {
    // NPCs
    private static final int GLYVKA = 30067;
    private static final int ROUKE = 31418;

    // Items
    private static final int GIANTS_EXPERIMENTAL_TOOL_FRAGMENT = 10335;
    private static final int GIANTS_EXPERIMENTAL_TOOL = 10336;
    private static final int GIANTS_TECHNOLOGY_REPORT = 10337;
    private static final int ROUKES_REPORT = 10338;
    private static final int BADGE_TEMPLE_MISSIONARY = 10339;
    private static final int FRAGMENTS_OF_A_TOOL = 10;
    private static final int REPORTS_NEEDED = 3;

    // Monsters
    private static final int CRUMA_MARSHLANDS_TRAITOR = 27339;
    private static final Duration TRAITOR_STAYS = Duration.ofMinutes(1);
    /** Percent of the tools that call nobody. */
    private static final int TOOL_FAILS = 1;

    /** The chance of a fragment. */
    private static final Map<Integer, Double> MONSTERS = Map.of(
            20157, 0.78, // Marsh Stakato
            20229, 0.75, // Stinger Wasp
            20230, 0.86, // Marsh Stakato Worker
            20231, 0.83, // Toad Lord
            20232, 0.81, // Marsh Stakato Soldier
            20233, 0.95, // Marsh Spider
            20234, 0.96); // Marsh Stakato Drone

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final int MAX_REWARD_LEVEL = 40;
    private static final int NO_LIMIT = 0;

    private static final int THE_GODDESS_OF_ORDER = 1;
    private static final int THE_DEFIANT_ONE = 2;
    private static final int PURGE = 3;
    private static final int MISSION_COMPLETE = 4;
    private static final int REPORT_TO_GLYVKA = 5;

    private static final QuestCounter RESEARCH_HANDED_IN = QuestCounter.named("researchHandedIn");
    private static final QuestCounter ROUKES_REPORT_HANDED_IN = QuestCounter.named("roukesReportHandedIn");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    /** Kept on each traitor: who has lured it. */
    private final ScriptState<CalledNpc> lured = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 134)
                .items(
                        GIANTS_EXPERIMENTAL_TOOL_FRAGMENT,
                        GIANTS_EXPERIMENTAL_TOOL,
                        GIANTS_TECHNOLOGY_REPORT,
                        ROUKES_REPORT);

        registerGlyvka(quest);
        registerRouke(quest);

        // Also at the next step, for who has lost a report on the way.
        MONSTERS.forEach((monster, chance) -> quest.kill(monster)
                .atStep(PURGE, MISSION_COMPLETE)
                .byRandomMember(this::needsReports)
                .run(kill -> hunt(kill, chance)));
        quest.kill(CRUMA_MARSHLANDS_TRAITOR)
                .atStep(PURGE, MISSION_COMPLETE)
                .byEveryMember()
                .run(this::defeatATraitor);
    }

    private void registerGlyvka(QuestRegistration quest) {
        quest.start(GLYVKA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30067-02.htm")
                .offer("30067-01.htm")
                .accept("30067-03.htm");
        quest.talk(GLYVKA).atStep(THE_GODDESS_OF_ORDER).open("30067-04.html");
        quest.link(GLYVKA, "30067-05.html").atStep(THE_GODDESS_OF_ORDER).open();
        quest.link(GLYVKA, "30067-06.html").atStep(THE_GODDESS_OF_ORDER).run(click -> {
            click.progress().advanceTo(THE_DEFIANT_ONE);
            click.open("30067-06.html");
        });
        quest.talk(GLYVKA).atStep(THE_DEFIANT_ONE, PURGE, MISSION_COMPLETE).open("30067-07.html");

        quest.talk(GLYVKA).atStep(REPORT_TO_GLYVKA).run(this::handInRoukesReport);
        quest.link(GLYVKA, "30067-09.html").atStep(REPORT_TO_GLYVKA).open();
        quest.link(GLYVKA, "30067-10.html").atStep(REPORT_TO_GLYVKA).run(this::reward);
    }

    private void registerRouke(QuestRegistration quest) {
        quest.talk(ROUKE).atStep(THE_GODDESS_OF_ORDER).open("31418-01.html");
        quest.talk(ROUKE).atStep(THE_DEFIANT_ONE).open("31418-02.html");
        quest.link(ROUKE, "31418-03.html").atStep(THE_DEFIANT_ONE).run(click -> {
            click.progress().advanceTo(PURGE);
            click.open("31418-03.html");
        });
        quest.talk(ROUKE).atStep(PURGE).run(this::assembleTools);

        quest.talk(ROUKE).atStep(MISSION_COMPLETE).run(this::handInTheResearch);
        quest.link(ROUKE, "31418-07.html").atStep(MISSION_COMPLETE).open();
        quest.link(ROUKE, "31418-08.html").atStep(MISSION_COMPLETE).run(this::takeRoukesReport);
        quest.talk(ROUKE).atStep(REPORT_TO_GLYVKA).open("31418-09.html");
        quest.giveAgain(
                items, ROUKE, ROUKES_REPORT, progress -> progress.get(ROUKES_REPORT_HANDED_IN) == 0, REPORT_TO_GLYVKA);
    }

    private boolean needsReports(Player player) {
        return (quests.of(player, getClass()).get(RESEARCH_HANDED_IN) == 0)
                && (items.count(player, GIANTS_TECHNOLOGY_REPORT) < REPORTS_NEEDED);
    }

    private void hunt(QuestKill kill, double chanceOfAFragment) {
        final Player player = kill.player();
        if (!items.take(player, GIANTS_EXPERIMENTAL_TOOL, 1)) {
            items.collect(player, kill.npc(), GIANTS_EXPERIMENTAL_TOOL_FRAGMENT, 1, NO_LIMIT, chanceOfAFragment);
        } else if (ClockBridge.random().nextInt(100) >= TOOL_FAILS) {
            lureATraitor(player, kill.npc());
        }
    }

    private void lureATraitor(Player player, Npc near) {
        final Npc traitor = spawns.spawn(
                CRUMA_MARSHLANDS_TRAITOR,
                new Location(near.getX() + 20, near.getY() + 20, near.getZ(), near.getHeading()));
        lured.of(traitor).set(traitor, player);
        timers.with(traitor).after(TRAITOR_STAYS, () -> {
            // The kill is told a while after the death.
            if (!traitor.isDead()) {
                spawns.despawn(traitor);
            }
        });
    }

    private void defeatATraitor(QuestKill kill) {
        final Player player = kill.player();
        if (lured.of(kill.npc()).isCalledBy(player)
                && needsReports(player)
                && items.collect(player, kill.npc(), GIANTS_TECHNOLOGY_REPORT, 1, REPORTS_NEEDED)) {
            kill.progress().advanceQuietlyTo(MISSION_COMPLETE);
        }
    }

    private void assembleTools(QuestTalk talk) {
        final Player player = talk.player();
        final long tools = items.count(player, GIANTS_EXPERIMENTAL_TOOL_FRAGMENT) / FRAGMENTS_OF_A_TOOL;
        if (tools == 0) {
            talk.open("31418-04.html");
            return;
        }

        items.take(player, GIANTS_EXPERIMENTAL_TOOL_FRAGMENT, tools * FRAGMENTS_OF_A_TOOL);
        items.give(player, GIANTS_EXPERIMENTAL_TOOL, tools);
        talk.open("31418-05.html");
    }

    private void handInTheResearch(QuestTalk talk) {
        if (talk.progress().get(RESEARCH_HANDED_IN) == 1) {
            talk.open("31418-07.html");
        } else if (items.count(talk.player(), GIANTS_TECHNOLOGY_REPORT) >= REPORTS_NEEDED) {
            items.takeAll(
                    talk.player(),
                    GIANTS_EXPERIMENTAL_TOOL_FRAGMENT,
                    GIANTS_EXPERIMENTAL_TOOL,
                    GIANTS_TECHNOLOGY_REPORT);
            talk.progress().set(RESEARCH_HANDED_IN, 1);
            talk.open("31418-06.html");
        } else {
            assembleTools(talk);
        }
    }

    private void takeRoukesReport(QuestClick click) {
        if (click.progress().get(RESEARCH_HANDED_IN) == 0) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(REPORT_TO_GLYVKA);
        items.give(click.player(), ROUKES_REPORT, 1);
        click.open("31418-08.html");
    }

    private void handInRoukesReport(QuestTalk talk) {
        if (talk.progress().get(ROUKES_REPORT_HANDED_IN) == 1) {
            talk.open("30067-09.html");
        } else if (items.take(talk.player(), ROUKES_REPORT, 1)) {
            talk.progress().set(ROUKES_REPORT_HANDED_IN, 1);
            talk.open("30067-08.html");
        } else {
            talk.open("30067-07.html");
        }
    }

    private void reward(QuestClick click) {
        if (click.progress().get(ROUKES_REPORT_HANDED_IN) == 0) {
            click.openNothingHere();
            return;
        }

        final Player player = click.player();
        items.give(player, BADGE_TEMPLE_MISSIONARY, 1);
        items.rewardAdena(player, 15_100);
        if (player.getLevel() <= MAX_REWARD_LEVEL) {
            quests.rewardExperience(player, 30_000, 2_000);
        }
        click.progress().finish();
        click.open("30067-10.html");
    }
}
