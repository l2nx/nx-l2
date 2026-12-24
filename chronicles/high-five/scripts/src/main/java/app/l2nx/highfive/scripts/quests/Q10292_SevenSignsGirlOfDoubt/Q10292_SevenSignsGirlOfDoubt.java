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
package app.l2nx.highfive.scripts.quests.Q10292_SevenSignsGirlOfDoubt;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00198_SevenSignsEmbryo.Q00198_SevenSignsEmbryo;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, Girl of Doubt (10292)
 * @author Adry_85
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q10292_SevenSignsGirlOfDoubt implements Script {
    // NPCs
    private static final int HARDIN = 30832;
    private static final int WOOD = 32593;
    private static final int FRANZ = 32597;
    private static final int ELCADIA = 32784;

    // Monsters
    private static final int[] GOLEMS = {
        22801, // Cruel Pincer Golem
        22802, // Cruel Pincer Golem
        22803, // Cruel Pincer Golem
        22804, // Horrifying Jackhammer Golem
        22805, // Horrifying Jackhammer Golem
        22806, // Horrifying Jackhammer Golem
    };
    private static final int CREATURE_OF_THE_DUSK_1 = 27422;
    private static final int CREATURE_OF_THE_DUSK_2 = 27424;
    private static final Location PLACE_OF_CREATURE_1 = new Location(89440, -238016, -9632);
    private static final Location PLACE_OF_CREATURE_2 = new Location(89524, -238131, -9632);
    private static final Duration STAY_OF_THE_CREATURES = Duration.ofMinutes(10);
    private static final int CREATURES = 2;

    // Item
    private static final int ELCADIAS_MARK = 17226;
    private static final int MARKS_NEEDED = 10;
    private static final double MARK_CHANCE = 0.7;

    // Misc
    private static final int MIN_LEVEL = 81;

    private static final int MEET_FRANZ = 1;
    private static final int FIND_ELCADIA = 2;
    private static final int FIRST_TEST = 3;
    private static final int REPORT_THE_FIRST_TEST = 4;
    private static final int SECOND_TEST = 5;
    private static final int REPORT_THE_SECOND_TEST = 6;
    private static final int MEET_HARDIN = 7;
    private static final int REPORT_TO_ELCADIA = 8;

    /** 1 once Elcadia has the marks: the step stays the same until she begins the second test. */
    private static final QuestCounter MARKS_HANDED_IN = QuestCounter.named("marksHandedIn");

    private static final QuestCounter CREATURES_KILLED = QuestCounter.named("creaturesKilled");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    /** Each tent has its own Elcadia. */
    private final ScriptState<Trial> trials = ScriptState.of(Trial.class, Trial::new);

    private static final class Trial {
        private final CalledNpc first = new CalledNpc();
        private final CalledNpc second = new CalledNpc();

        boolean isGoingOn() {
            return first.isThere() || second.isThere();
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10292).items(ELCADIAS_MARK);

        quest.start(WOOD)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL)
                                && quests.of(player, Q00198_SevenSignsEmbryo.class)
                                        .isCompleted(),
                        "32593-06.htm")
                .offer("32593-01.htm")
                .pages("32593-02.htm", "32593-04.htm")
                .accept("32593-03.htm");
        quest.talk(WOOD).atAnyStep().open("32593-07.html");
        quest.talkAfterwards(WOOD).open("32593-05.html");

        quest.talk(FRANZ).atStep(MEET_FRANZ).open("32597-01.html");
        quest.link(FRANZ, "32597-02.html", "32597-04.html").atStep(MEET_FRANZ).open();
        quest.link(FRANZ, "32597-03.html").atStep(MEET_FRANZ).run(click -> {
            click.progress().advanceTo(FIND_ELCADIA);
            click.open("32597-03.html");
        });
        quest.talk(FRANZ)
                .atStep(FIND_ELCADIA, FIRST_TEST, REPORT_THE_FIRST_TEST, SECOND_TEST, REPORT_THE_SECOND_TEST)
                .open("32597-05.html");
        quest.talk(FRANZ).atStep(MEET_HARDIN).open("32597-06.html");

        registerFirstTest(quest);
        registerSecondTest(quest);
        registerHardin(quest);
    }

    private void registerFirstTest(QuestRegistration quest) {
        quest.talk(ELCADIA).atStep(FIND_ELCADIA).open("32784-01.html");
        quest.link(ELCADIA, "32784-02.html").atStep(FIND_ELCADIA).open();
        quest.link(ELCADIA, "32784-03.html").atStep(FIND_ELCADIA).run(click -> {
            click.progress().advanceTo(FIRST_TEST);
            click.open("32784-03.html");
        });

        // Also at the next step, for who has lost a mark on the way.
        quest.kill(GOLEMS)
                .atStep(FIRST_TEST, REPORT_THE_FIRST_TEST)
                .byRandomMember(this::needsMarks)
                .run(this::collectAMark);
        quest.talk(ELCADIA).atStep(FIRST_TEST, REPORT_THE_FIRST_TEST).run(this::handInTheMarks);
        quest.link(ELCADIA, "32784-05.html").atStep(REPORT_THE_FIRST_TEST).run(click -> {
            if (hasHandedInTheMarks(click.progress())) {
                click.open("32784-05.html");
            }
        });
        quest.link(ELCADIA, "32784-06.html").atStep(REPORT_THE_FIRST_TEST).run(click -> {
            if (hasHandedInTheMarks(click.progress())) {
                click.progress().advanceTo(SECOND_TEST);
                click.open("32784-06.html");
            }
        });
    }

    private void registerSecondTest(QuestRegistration quest) {
        quest.talk(ELCADIA).atStep(SECOND_TEST).open("32784-09.html");
        quest.link(ELCADIA, "SPAWN").atStep(REPORT_THE_FIRST_TEST, SECOND_TEST).run(this::callTheCreatures);
        quest.kill(CREATURE_OF_THE_DUSK_1, CREATURE_OF_THE_DUSK_2)
                .atStep(SECOND_TEST)
                .byKiller()
                .run(this::countTheCreature);

        quest.talk(ELCADIA).atStep(REPORT_THE_SECOND_TEST).open("32784-10.html");
        quest.link(ELCADIA, "32784-11.html", "32784-12.html")
                .atStep(REPORT_THE_SECOND_TEST)
                .open();
        quest.link(ELCADIA, "32784-13.html").atStep(REPORT_THE_SECOND_TEST).run(click -> {
            click.progress().advanceTo(MEET_HARDIN);
            click.open("32784-13.html");
        });
    }

    private void registerHardin(QuestRegistration quest) {
        quest.talk(ELCADIA).atStep(MEET_HARDIN).open("32784-14.html");
        quest.talk(HARDIN).atStep(MEET_HARDIN).open("30832-01.html");
        quest.link(HARDIN, "30832-02.html").atStep(MEET_HARDIN).run(click -> {
            click.progress().advanceTo(REPORT_TO_ELCADIA);
            click.open("30832-02.html");
        });
        quest.talk(HARDIN).atStep(REPORT_TO_ELCADIA).open("30832-03.html");
        quest.link(HARDIN, "30832-03.html").atStep(REPORT_TO_ELCADIA).open();
        quest.talk(ELCADIA).atStep(REPORT_TO_ELCADIA).run(this::reward);
    }

    private boolean needsMarks(Player player) {
        return !hasHandedInTheMarks(quests.of(player, Q10292_SevenSignsGirlOfDoubt.class))
                && (items.count(player, ELCADIAS_MARK) < MARKS_NEEDED);
    }

    private static boolean hasHandedInTheMarks(QuestProgress progress) {
        return progress.get(MARKS_HANDED_IN) == 1;
    }

    private void collectAMark(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), ELCADIAS_MARK, 1, MARKS_NEEDED, MARK_CHANCE)) {
            kill.progress().advanceQuietlyTo(REPORT_THE_FIRST_TEST);
        }
    }

    private void handInTheMarks(QuestTalk talk) {
        if (hasHandedInTheMarks(talk.progress())) {
            talk.open("32784-08.html");
        } else if (items.take(talk.player(), ELCADIAS_MARK, MARKS_NEEDED)) {
            talk.progress().set(MARKS_HANDED_IN, 1);
            talk.progress().advanceTo(REPORT_THE_FIRST_TEST);
            talk.open("32784-04.html");
        } else {
            talk.open("32784-03.html");
        }
    }

    private void callTheCreatures(QuestClick click) {
        final QuestProgress progress = click.progress();
        if (progress.isAtStep(REPORT_THE_FIRST_TEST)) {
            if (!hasHandedInTheMarks(progress)) {
                return;
            }
            progress.advanceTo(SECOND_TEST);
        }

        final Trial trial = trials.of(click.npc());
        if (trial.isGoingOn()) {
            click.open("32784-07.html");
            return;
        }

        progress.set(CREATURES_KILLED, 0);
        final int tent = click.npc().getInstanceId();
        trial.first.set(callACreature(CREATURE_OF_THE_DUSK_1, PLACE_OF_CREATURE_1, tent), click.player());
        trial.second.set(callACreature(CREATURE_OF_THE_DUSK_2, PLACE_OF_CREATURE_2, tent), click.player());
    }

    private Npc callACreature(int npcId, Location place, int tent) {
        final Npc creature = spawns.spawn(npcId, place, tent);
        timers.with(creature).after(STAY_OF_THE_CREATURES, () -> spawns.despawn(creature));
        return creature;
    }

    private void countTheCreature(QuestKill kill) {
        final int killed = kill.progress().get(CREATURES_KILLED) + 1;
        kill.progress().set(CREATURES_KILLED, killed);
        if (killed == CREATURES) {
            kill.progress().advanceQuietlyTo(REPORT_THE_SECOND_TEST);
        }
    }

    private void reward(QuestTalk talk) {
        if (PlayerClasses.of(talk.player()).isSubclassInPlay()) {
            talk.open("32784-15.html");
            return;
        }

        quests.rewardExperience(talk.player(), 10_000_000, 1_000_000);
        talk.progress().finish();
        talk.open("32784-16.html");
    }
}
