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
package app.l2nx.highfive.scripts.quests.Q00143_FallenAngelRequestOfDusk;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00141_ShadowFoxPart3.Q00141_ShadowFoxPart3;
import app.l2nx.highfive.scripts.quests.Q00142_FallenAngelRequestOfDawn.Q00142_FallenAngelRequestOfDawn;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Fallen Angel - Request of Dusk (143)
 * @author Nono
 */
@RequiredArgsConstructor
public final class Q00143_FallenAngelRequestOfDusk implements Script {
    // NPCs
    private static final int TOBIAS = 30297;
    private static final int CASIAN = 30612;
    private static final int NATOOLS = 30894;
    private static final int ROCK = 32368;
    private static final int ANGEL = 32369;

    // Items
    private static final int SEALED_PROPHECY_PATH_OF_THE_GOD = 10354;
    private static final int PROPHECY_PATH_OF_THE_GOD = 10355;
    private static final int EMPTY_SOUND_CRYSTAL = 10356;
    private static final int ANGEL_MEDICINE = 10357;
    private static final int ANGELS_MESSAGE = 10358;

    // Misc
    private static final int MIN_LEVEL = 38;
    private static final int MAX_REWARD_LEVEL = 43;
    private static final Duration STAY_OF_THE_ANGEL = Duration.ofMinutes(2);
    private static final int STEP_FROM_THE_ROCK = 100;

    private static final int REQUEST_OF_THE_DUSK = 1;
    private static final int REVOLUTIONARY_AMBITION = 2;
    private static final int FIND_ELDER_CASIAN = 3;
    private static final int HEAL_THE_ANGEL = 4;
    private static final int RETURN_TO_TOBIAS = 5;

    private static final QuestCounter SEAL_HANDED_IN = QuestCounter.named("sealHandedIn");
    private static final QuestCounter PROPHECY_HANDED_IN = QuestCounter.named("prophecyHandedIn");
    /** 1 once the angel has the medicine, 2 once she has told the first part. */
    private static final QuestCounter HEARD_FROM_THE_ANGEL = QuestCounter.named("heardFromTheAngel");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    private final CalledNpc angel = new CalledNpc();

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 143)
                .items(
                        SEALED_PROPHECY_PATH_OF_THE_GOD,
                        PROPHECY_PATH_OF_THE_GOD,
                        EMPTY_SOUND_CRYSTAL,
                        ANGEL_MEDICINE,
                        ANGELS_MESSAGE);

        registerNatools(quest);
        registerTobias(quest);
        registerCasian(quest);
        registerRock(quest);
        registerAngel(quest);
    }

    /** He offers both requests on one page, and who has taken one of them hears no more of the other. */
    private void registerNatools(QuestRegistration quest) {
        quest.start(NATOOLS)
                .onlyFor(
                        player -> quests.of(player, Q00141_ShadowFoxPart3.class).isCompleted()
                                && quests.of(player, Q00142_FallenAngelRequestOfDawn.class)
                                        .mayBegin())
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30894-00.html")
                .offer("30894-05.htm")
                .pages("30894-05.htm", "30894-06.htm")
                .accept("30894-01.html");
        quest.talk(NATOOLS).atStep(REQUEST_OF_THE_DUSK).open("30894-01.html");
        quest.link(NATOOLS, "30894-02.html").atStep(REQUEST_OF_THE_DUSK).open();
        quest.link(NATOOLS, "30894-03.html").atStep(REQUEST_OF_THE_DUSK).run(click -> {
            click.progress().advanceTo(REVOLUTIONARY_AMBITION);
            items.give(click.player(), SEALED_PROPHECY_PATH_OF_THE_GOD, 1);
            click.open("30894-03.html");
        });
        quest.talk(NATOOLS)
                .atStep(REVOLUTIONARY_AMBITION, FIND_ELDER_CASIAN, HEAL_THE_ANGEL, RETURN_TO_TOBIAS)
                .open("30894-04.html");
    }

    private void registerTobias(QuestRegistration quest) {
        quest.talk(TOBIAS).atStep(REQUEST_OF_THE_DUSK).open("30297-01.html");
        quest.talk(TOBIAS)
                .atStep(REVOLUTIONARY_AMBITION)
                .run(talk -> talk.open(talk.progress().get(SEAL_HANDED_IN) == 1 ? "30297-04.html" : "30297-02.html"));
        quest.link(TOBIAS, "30297-03.html").atStep(REVOLUTIONARY_AMBITION).run(click -> {
            items.takeAll(click.player(), SEALED_PROPHECY_PATH_OF_THE_GOD);
            click.progress().set(SEAL_HANDED_IN, 1);
            click.open("30297-03.html");
        });
        quest.link(TOBIAS, "30297-04.html").atStep(REVOLUTIONARY_AMBITION).open();
        quest.link(TOBIAS, "30297-05.html").atStep(REVOLUTIONARY_AMBITION).run(click -> {
            if (click.progress().get(SEAL_HANDED_IN) == 1) {
                click.progress().advanceTo(FIND_ELDER_CASIAN);
                items.give(click.player(), PROPHECY_PATH_OF_THE_GOD, 1);
                items.give(click.player(), EMPTY_SOUND_CRYSTAL, 1);
                click.open("30297-05.html");
            }
        });
        quest.talk(TOBIAS).atStep(FIND_ELDER_CASIAN, HEAL_THE_ANGEL).open("30297-06.html");
        quest.talk(TOBIAS).atStep(RETURN_TO_TOBIAS).run(this::reward);
    }

    private void registerCasian(QuestRegistration quest) {
        quest.talk(CASIAN).atStep(REQUEST_OF_THE_DUSK, REVOLUTIONARY_AMBITION).open("30612-01.html");
        quest.talk(CASIAN)
                .atStep(FIND_ELDER_CASIAN)
                .run(talk ->
                        talk.open(talk.progress().get(PROPHECY_HANDED_IN) == 1 ? "30612-04.html" : "30612-02.html"));
        quest.link(CASIAN, "30612-03.html").atStep(FIND_ELDER_CASIAN).run(click -> {
            items.takeAll(click.player(), PROPHECY_PATH_OF_THE_GOD);
            click.progress().set(PROPHECY_HANDED_IN, 1);
            click.open("30612-03.html");
        });
        quest.link(CASIAN, "30612-05.html", "30612-06.html", "30612-07.html", "30612-08.html")
                .atStep(FIND_ELDER_CASIAN)
                .open();
        quest.link(CASIAN, "30612-09.html").atStep(FIND_ELDER_CASIAN).run(click -> {
            if (click.progress().get(PROPHECY_HANDED_IN) == 1) {
                click.progress().advanceTo(HEAL_THE_ANGEL);
                items.give(click.player(), ANGEL_MEDICINE, 1);
                click.open("30612-09.html");
            }
        });
        quest.talk(CASIAN).atStep(HEAL_THE_ANGEL, RETURN_TO_TOBIAS).open("30612-10.html");
    }

    private void registerRock(QuestRegistration quest) {
        quest.talk(ROCK)
                .atStep(REQUEST_OF_THE_DUSK, REVOLUTIONARY_AMBITION, FIND_ELDER_CASIAN)
                .open("32368-01.html");
        quest.talk(ROCK).atStep(HEAL_THE_ANGEL).open("32368-02.html");
        quest.link(ROCK, "32368-04.html").atStep(HEAL_THE_ANGEL).run(this::callTheAngel);
        quest.talk(ROCK).atStep(RETURN_TO_TOBIAS).open("32368-05.html");
    }

    private void registerAngel(QuestRegistration quest) {
        quest.talk(ANGEL)
                .atStep(REQUEST_OF_THE_DUSK, REVOLUTIONARY_AMBITION, FIND_ELDER_CASIAN)
                .open("32369-01.html");
        quest.talk(ANGEL).atStep(HEAL_THE_ANGEL).run(this::talkWithTheAngel);
        ofTheCaller(quest, "32369-03.html", click -> {
            if (click.progress().get(HEARD_FROM_THE_ANGEL) == 0) {
                items.takeAll(click.player(), ANGEL_MEDICINE);
                click.progress().set(HEARD_FROM_THE_ANGEL, 1);
            }
            click.open("32369-03.html");
        });
        ofTheCaller(quest, "32369-04.html", click -> click.open("32369-04.html"));
        ofTheCaller(quest, "32369-05.html", click -> click.open("32369-05.html"));
        ofTheCaller(quest, "32369-06.html", click -> {
            if (click.progress().get(HEARD_FROM_THE_ANGEL) >= 1) {
                click.progress().set(HEARD_FROM_THE_ANGEL, 2);
                click.open("32369-06.html");
            }
        });
        ofTheCaller(quest, "32369-07.html", click -> click.open("32369-07.html"));
        ofTheCaller(quest, "32369-08.html", click -> click.open("32369-08.html"));
        ofTheCaller(quest, "32369-09.html", click -> click.open("32369-09.html"));
        ofTheCaller(quest, "32369-10.html", click -> click.open("32369-10.html"));
        ofTheCaller(quest, "32369-11.html", this::takeTheMessage);
    }

    /** The angel answers only who has called her. */
    private void ofTheCaller(QuestRegistration quest, String event, Consumer<QuestClick> handler) {
        quest.link(ANGEL, event).atStep(HEAL_THE_ANGEL).run(click -> {
            if (angel.isCalledBy(click.player())) {
                handler.accept(click);
            }
        });
    }

    private void callTheAngel(QuestClick click) {
        if (angel.isThere()) {
            click.open("32368-03.html");
            return;
        }

        final Npc rock = click.npc();
        final Location place =
                new Location(rock.getX() + STEP_FROM_THE_ROCK, rock.getY() + STEP_FROM_THE_ROCK, rock.getZ());
        final Npc called = spawns.spawn(ANGEL, place, rock.getInstanceId());
        angel.set(called, click.player());
        timers.with(called).after(STAY_OF_THE_ANGEL, () -> spawns.despawn(called));
        click.open("32368-04.html");
    }

    private void talkWithTheAngel(QuestTalk talk) {
        if (!angel.isCalledBy(talk.player())) {
            talk.open("32369-01.html");
            return;
        }

        talk.open(
                switch (talk.progress().get(HEARD_FROM_THE_ANGEL)) {
                    case 1 -> "32369-04.html";
                    case 2 -> "32369-07.html";
                    default -> "32369-02.html";
                });
    }

    private void takeTheMessage(QuestClick click) {
        if (click.progress().get(HEARD_FROM_THE_ANGEL) != 2) {
            return;
        }

        items.takeAll(click.player(), EMPTY_SOUND_CRYSTAL);
        items.give(click.player(), ANGELS_MESSAGE, 1);
        click.progress().advanceTo(RETURN_TO_TOBIAS);
        click.open("32369-11.html");
        spawns.despawn(click.npc());
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 89_046);
        if (player.getLevel() <= MAX_REWARD_LEVEL) {
            quests.rewardExperience(player, 223_036, 13_901);
        }
        talk.progress().finish();
        talk.open("30297-07.html");
    }
}
