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
package app.l2nx.highfive.scripts.quests.Q00458_PerfectForm;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.view.QuestKillsShown;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Perfect Form (458)
 * @author jurchiks
 */
@RequiredArgsConstructor
public final class Q00458_PerfectForm implements Script {
    // NPCs
    private static final int KELLEYIA = 32768;

    // Monsters: full grown feedable beasts, each by the kind the journal of the client counts it as
    private static final Map<Integer, Integer> KIND_OF = Map.of(
            18878, 18879, // Kookaburra
            18879, 18879,
            18885, 18886, // Cougar
            18886, 18886,
            18892, 18893, // Buffalo
            18893, 18893,
            18899, 18900, // Grendel
            18900, 18900);
    private static final List<Integer> KINDS = List.of(18879, 18886, 18893, 18900);

    // Rewards
    // 60% Icarus weapon recipes (except kamael weapons)
    private static final int[] ICARUS_WEAPON_RECIPES = {10373, 10374, 10375, 10376, 10377, 10378, 10379, 10380, 10381};
    private static final int[] ICARUS_WEAPON_PIECES = {10397, 10398, 10399, 10400, 10401, 10402, 10403, 10404, 10405};
    private static final int GOLDEN_SPICE_CRATE = 15482;
    private static final int CRYSTAL_SPICE_CRATE = 15483;

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final int KILLS_OF_A_KIND = 10;
    private static final double CRITICAL_OVERHIT = 1.2;

    private static final int CHALLENGE_ACCEPTED = 1;
    private static final int CHALLENGE_COMPLETE = 2;

    private static final QuestCounter OVERHITS = QuestCounter.named("overhitsTotal");
    private static final QuestCounter CRITICAL_OVERHITS = QuestCounter.named("overhitsCritical");
    private static final QuestCounter CONSECUTIVE_OVERHITS = QuestCounter.named("overhitsConsecutive");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 458);

        quest.start(KELLEYIA)
                .daily("32768-18.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32768-00.htm")
                .offer("32768-01.htm")
                .pages(
                        "32768-02.html",
                        "32768-03.html",
                        "32768-04.html",
                        "32768-05.html",
                        "32768-06.htm",
                        "32768-07.htm",
                        "32768-08.htm",
                        "32768-09.htm")
                .accept("32768-10.htm");
        quest.talk(KELLEYIA).atStep(CHALLENGE_ACCEPTED).run(this::askToGoOn);
        quest.talk(KELLEYIA).atStep(CHALLENGE_COMPLETE).open("32768-13.html");
        quest.link(KELLEYIA, "results1")
                .atStep(CHALLENGE_COMPLETE)
                .run(click -> judge(click, OVERHITS, 35, 10, "32768-14"));
        quest.link(KELLEYIA, "results2")
                .atStep(CHALLENGE_COMPLETE)
                .run(click -> judge(click, CRITICAL_OVERHITS, 30, 5, "32768-15"));
        quest.link(KELLEYIA, "results3")
                .atStep(CHALLENGE_COMPLETE)
                .run(click -> judge(click, CONSECUTIVE_OVERHITS, 20, 7, "32768-16"));
        quest.link(KELLEYIA, "32768-17.html").atStep(CHALLENGE_COMPLETE).run(this::reward);

        quest.kill(KIND_OF.keySet().stream().mapToInt(Integer::intValue).toArray())
                .atStep(CHALLENGE_ACCEPTED)
                .byKiller()
                .run(this::countTheKill);
    }

    private static QuestCounter killsOf(int kind) {
        return QuestCounter.named(Integer.toString(kind));
    }

    private void askToGoOn(QuestTalk talk) {
        final boolean none = KINDS.stream().allMatch(kind -> talk.progress().get(killsOf(kind)) == 0);
        talk.open(none ? "32768-11.html" : "32768-12.html");
    }

    private void countTheKill(QuestKill kill) {
        final QuestProgress progress = kill.progress();
        final QuestCounter kills = killsOf(KIND_OF.get(kill.npc().getId()));
        if (progress.get(kills) >= KILLS_OF_A_KIND) {
            return;
        }

        progress.set(kills, progress.get(kills) + 1);
        countTheOverhit(kill);
        if (KINDS.stream().allMatch(kind -> progress.get(killsOf(kind)) >= KILLS_OF_A_KIND)) {
            progress.advanceTo(CHALLENGE_COMPLETE);
        } else {
            quests.playFound(kill.player());
        }

        kill.player()
                .tell(QuestKillsShown.builder()
                        .questId(458)
                        .kills(KINDS.stream()
                                .map(kind -> QuestKillsShown.Kills.builder()
                                        .npcId(kind)
                                        .count(progress.get(killsOf(kind)))
                                        .build())
                                .toList())
                        .build());
    }

    private void countTheOverhit(QuestKill kill) {
        final QuestProgress progress = kill.progress();
        if (!(kill.npc() instanceof Attackable beast) || !beast.isOverhit()) {
            progress.set(CONSECUTIVE_OVERHITS, 0);
            return;
        }

        progress.set(OVERHITS, progress.get(OVERHITS) + 1);
        final int maxHp = beast.getMaxHp();
        if ((maxHp + beast.getOverhitDamage()) / maxHp >= CRITICAL_OVERHIT) {
            progress.set(CRITICAL_OVERHITS, progress.get(CRITICAL_OVERHITS) + 1);
        }
        progress.set(CONSECUTIVE_OVERHITS, progress.get(CONSECUTIVE_OVERHITS) + 1);
    }

    /** @param page the page without the letter of the grade and its ending */
    private void judge(QuestClick click, QuestCounter counter, int excellent, int fair, String page) {
        final int count = click.progress().get(counter);
        final String grade;
        if (count >= excellent) {
            grade = "a.html";
        } else if (count >= fair) {
            grade = "b.html";
        } else {
            grade = "c.html";
        }
        click.open(page + grade, Map.of("number", String.valueOf(count)));
    }

    private void reward(QuestClick click) {
        final int consecutive = click.progress().get(CONSECUTIVE_OVERHITS);
        if (consecutive >= 20) {
            items.reward(click.player(), anyOf(ICARUS_WEAPON_RECIPES), 1);
        } else if (consecutive >= 7) {
            items.reward(click.player(), anyOf(ICARUS_WEAPON_PIECES), 5);
        } else {
            items.reward(click.player(), anyOf(ICARUS_WEAPON_PIECES), 2);
            items.give(click.player(), GOLDEN_SPICE_CRATE, 10);
            items.give(click.player(), CRYSTAL_SPICE_CRATE, 10);
        }

        click.progress().finish();
        click.open("32768-17.html");
    }

    private static int anyOf(int[] itemIds) {
        return itemIds[ClockBridge.random().nextInt(itemIds.length)];
    }
}
