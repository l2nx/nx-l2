/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.quests.Q00142_FallenAngelRequestOfDawn;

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
import app.l2nx.highfive.scripts.quests.Q00141_ShadowFoxPart3.Q00141_ShadowFoxPart3;
import app.l2nx.highfive.scripts.quests.Q00143_FallenAngelRequestOfDusk.Q00143_FallenAngelRequestOfDusk;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Fallen Angel - Request of Dawn (142)
 * @author Nono
 */
@RequiredArgsConstructor
public final class Q00142_FallenAngelRequestOfDawn implements Script {
    // NPCs
    private static final int RAYMOND = 30289;
    private static final int CASIAN = 30612;
    private static final int NATOOLS = 30894;
    private static final int ROCK = 32368;

    // Monsters
    private static final int FALLEN_ANGEL = 27338;
    /** With the chance of a fragment. */
    private static final Map<Integer, Double> ANTS = Map.of(
            20079, 0.338, // Ant
            20080, 0.363, // Ant Captain
            20081, 0.611, // Ant Overseer
            20082, 0.371, // Ant Recruit
            20084, 0.421, // Ant Patrol
            20086, 0.371, // Ant Guard
            20087, 0.9, // Ant Soldier
            20088, 1.0, // Ant Warrior Captain
            20089, 0.431, // Noble Ant
            20090, 0.917); // Noble Ant Leader

    // Items
    private static final int CRYPTOGRAM_OF_THE_ANGEL_SEARCH = 10351;
    private static final int PROPHECY_FRAGMENT = 10352;
    private static final int FALLEN_ANGEL_BLOOD = 10353;
    private static final int FRAGMENTS_NEEDED = 30;

    // Misc
    private static final int MIN_LEVEL = 38;
    private static final int MAX_REWARD_LEVEL = 43;
    private static final Duration STAY_OF_THE_ANGEL = Duration.ofMinutes(2);
    private static final int STEP_FROM_THE_ROCK = 100;

    private static final int REQUEST_OF_THE_DAWN = 1;
    private static final int TEMPLE_INTENTIONS = 2;
    private static final int FIND_THE_FALLEN_ANGEL = 3;
    private static final int PROPHECY_IN_THE_ANT_NEST = 4;
    private static final int ELIMINATE_THE_ANGEL = 5;
    private static final int REPORT_THE_ELIMINATION = 6;

    private static final QuestCounter CRYPTOGRAM_HANDED_IN = QuestCounter.named("cryptogramHandedIn");
    /** 1 once Casian has begun to tell, 2 once he has told of the ants. */
    private static final QuestCounter HEARD_FROM_CASIAN = QuestCounter.named("heardFromCasian");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    private final CalledNpc angel = new CalledNpc();
    private final ScriptState<Target> targets = ScriptState.of(Target.class, Target::new);

    /** Whom the angel came for. */
    private static final class Target {
        private int playerId;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 142).items(CRYPTOGRAM_OF_THE_ANGEL_SEARCH, PROPHECY_FRAGMENT, FALLEN_ANGEL_BLOOD);

        registerNatools(quest);
        registerRaymond(quest);
        registerCasian(quest);
        registerAntsAndAngel(quest);
    }

    /** He offers both requests on one page, and who has taken one of them hears no more of the other. */
    private void registerNatools(QuestRegistration quest) {
        quest.start(NATOOLS)
                .onlyFor(
                        player -> quests.of(player, Q00141_ShadowFoxPart3.class).isCompleted()
                                && quests.of(player, Q00143_FallenAngelRequestOfDusk.class)
                                        .mayBegin())
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30894-00.html")
                .offer("30894-05.htm")
                .pages("30894-05.htm", "30894-06.htm")
                .accept("30894-01.html");
        quest.talk(NATOOLS).atStep(REQUEST_OF_THE_DAWN).open("30894-01.html");
        quest.link(NATOOLS, "30894-02.html").atStep(REQUEST_OF_THE_DAWN).open();
        quest.link(NATOOLS, "30894-03.html").atStep(REQUEST_OF_THE_DAWN).run(click -> {
            items.give(click.player(), CRYPTOGRAM_OF_THE_ANGEL_SEARCH, 1);
            click.progress().advanceTo(TEMPLE_INTENTIONS);
            click.open("30894-03.html");
        });
        quest.talk(NATOOLS)
                .atStep(
                        TEMPLE_INTENTIONS,
                        FIND_THE_FALLEN_ANGEL,
                        PROPHECY_IN_THE_ANT_NEST,
                        ELIMINATE_THE_ANGEL,
                        REPORT_THE_ELIMINATION)
                .open("30894-04.html");
    }

    private void registerRaymond(QuestRegistration quest) {
        quest.talk(RAYMOND).atStep(REQUEST_OF_THE_DAWN).open("30289-01.html");
        quest.talk(RAYMOND).atStep(TEMPLE_INTENTIONS).run(this::handInTheCryptogram);
        quest.link(RAYMOND, "30289-03.html", "30289-04.html")
                .atStep(TEMPLE_INTENTIONS)
                .open();
        quest.link(RAYMOND, "30289-05.html").atStep(TEMPLE_INTENTIONS).run(click -> {
            if (click.progress().get(CRYPTOGRAM_HANDED_IN) == 1) {
                click.progress().advanceTo(FIND_THE_FALLEN_ANGEL);
                click.open("30289-05.html");
            }
        });
        quest.talk(RAYMOND)
                .atStep(FIND_THE_FALLEN_ANGEL, PROPHECY_IN_THE_ANT_NEST, ELIMINATE_THE_ANGEL)
                .open("30289-06.html");
        quest.talk(RAYMOND).atStep(REPORT_THE_ELIMINATION).run(this::reward);
    }

    private void registerCasian(QuestRegistration quest) {
        quest.talk(CASIAN).atStep(REQUEST_OF_THE_DAWN, TEMPLE_INTENTIONS).open("30612-01.html");
        quest.talk(CASIAN).atStep(FIND_THE_FALLEN_ANGEL).run(this::listenToCasian);
        quest.link(CASIAN, "30612-03.html", "30612-04.html", "30612-06.html", "30612-07.html")
                .atStep(FIND_THE_FALLEN_ANGEL)
                .open();
        quest.link(CASIAN, "30612-05.html").atStep(FIND_THE_FALLEN_ANGEL).run(click -> {
            if (click.progress().get(HEARD_FROM_CASIAN) >= 1) {
                click.progress().set(HEARD_FROM_CASIAN, 2);
                click.open("30612-05.html");
            }
        });
        quest.link(CASIAN, "30612-08.html").atStep(FIND_THE_FALLEN_ANGEL).run(click -> {
            if (click.progress().get(HEARD_FROM_CASIAN) == 2) {
                click.progress().advanceTo(PROPHECY_IN_THE_ANT_NEST);
                click.open("30612-08.html");
            }
        });
        quest.talk(CASIAN)
                .atStep(PROPHECY_IN_THE_ANT_NEST, ELIMINATE_THE_ANGEL, REPORT_THE_ELIMINATION)
                .open("30612-09.html");
    }

    private void registerAntsAndAngel(QuestRegistration quest) {
        quest.kill(ANTS.keySet().stream().mapToInt(Integer::intValue).toArray())
                .atStep(PROPHECY_IN_THE_ANT_NEST)
                .byRandomMember()
                .run(this::collectAFragment);

        quest.talk(ROCK)
                .atStep(REQUEST_OF_THE_DAWN, TEMPLE_INTENTIONS, FIND_THE_FALLEN_ANGEL, PROPHECY_IN_THE_ANT_NEST)
                .open("32368-01.html");
        quest.talk(ROCK).atStep(ELIMINATE_THE_ANGEL).open("32368-02.html");
        quest.link(ROCK, "32368-04.html").atStep(ELIMINATE_THE_ANGEL).run(this::callTheAngel);
        quest.talk(ROCK).atStep(REPORT_THE_ELIMINATION).open("32368-05.html");

        // Only who it came for gets the blood, whoever of their party has killed it.
        quest.kill(FALLEN_ANGEL).atStep(ELIMINATE_THE_ANGEL).byEveryMember().run(this::takeTheBlood);
    }

    private void handInTheCryptogram(QuestTalk talk) {
        if (talk.progress().get(CRYPTOGRAM_HANDED_IN) == 1) {
            talk.open("30289-03.html");
            return;
        }

        items.takeAll(talk.player(), CRYPTOGRAM_OF_THE_ANGEL_SEARCH);
        talk.progress().set(CRYPTOGRAM_HANDED_IN, 1);
        talk.open("30289-02.html");
    }

    private void listenToCasian(QuestTalk talk) {
        switch (talk.progress().get(HEARD_FROM_CASIAN)) {
            case 1 -> talk.open("30612-03.html");
            case 2 -> talk.open("30612-06.html");
            default -> {
                talk.progress().set(HEARD_FROM_CASIAN, 1);
                talk.open("30612-02.html");
            }
        }
    }

    private void collectAFragment(QuestKill kill) {
        final Player player = kill.player();
        if (items.collect(
                player,
                kill.npc(),
                PROPHECY_FRAGMENT,
                1,
                FRAGMENTS_NEEDED,
                ANTS.get(kill.npc().getId()))) {
            items.takeAll(player, PROPHECY_FRAGMENT);
            kill.progress().advanceQuietlyTo(ELIMINATE_THE_ANGEL);
        }
    }

    private void callTheAngel(QuestClick click) {
        if (angel.isThere()) {
            click.open("32368-03.html");
            return;
        }

        final Npc rock = click.npc();
        final Location place =
                new Location(rock.getX() + STEP_FROM_THE_ROCK, rock.getY() + STEP_FROM_THE_ROCK, rock.getZ());
        final Npc called = spawns.spawn(FALLEN_ANGEL, place, rock.getInstanceId());
        angel.set(called, click.player());
        targets.of(called).playerId = click.player().getObjectId();
        timers.with(called).after(STAY_OF_THE_ANGEL, () -> {
            // The kill is told a while after the death.
            if (!called.isDead()) {
                spawns.despawn(called);
            }
        });
        click.open("32368-04.html");
    }

    private void takeTheBlood(QuestKill kill) {
        if (targets.of(kill.npc()).playerId == kill.player().getObjectId()) {
            items.give(kill.player(), FALLEN_ANGEL_BLOOD, 1);
            kill.progress().advanceTo(REPORT_THE_ELIMINATION);
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 92_676);
        if (player.getLevel() <= MAX_REWARD_LEVEL) {
            quests.rewardExperience(player, 223_036, 13_091);
        }
        talk.progress().finish();
        talk.open("30289-07.html");
    }
}
