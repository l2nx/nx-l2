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
package app.l2nx.highfive.scripts.quests.Q00140_ShadowFoxPart2;

import app.l2nx.highfive.clock.ClockBridge;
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
import app.l2nx.highfive.scripts.quests.Q00139_ShadowFoxPart1.Q00139_ShadowFoxPart1;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Shadow Fox - 2 (140)
 * @author Nono
 */
@RequiredArgsConstructor
public final class Q00140_ShadowFoxPart2 implements Script {
    // NPCs
    private static final int KLUCK = 30895;
    private static final int XENOVIA = 30912;

    // Items
    private static final int DARK_CRYSTAL = 10347;
    private static final int DARK_OXYDE = 10348;
    private static final int CRYPTOGRAM_OF_THE_GODDESS_SWORD = 10349;
    private static final int CRYSTALS_FOR_AN_EXPERIMENT = 5;
    /** The experiment that succeeds with this many already made gives the cryptogram instead of one more. */
    private static final int OXYDES_BEFORE_THE_LAST = 2;

    private static final int NO_LIMIT = 0;

    // Monsters, with the chance of a crystal
    private static final Map<Integer, Double> MOBS = Map.of(
            20789, 0.45, // Crokian
            20790, 0.58, // Dailaon
            20791, 1.0, // Crokian Warrior
            20792, 0.92); // Farhite

    // Misc
    private static final int MIN_LEVEL = 37;
    private static final int MAX_REWARD_LEVEL = 42;
    private static final int EXPERIMENT_TRIES = 10;
    private static final int EXPERIMENT_SUCCESSES = 8;

    private static final int MID_GRADE_TEST = 1;
    private static final int WHAT_THE_GODDESS_LEFT = 2;
    private static final int EXPERIMENT_ASSISTANCE = 3;
    private static final int TEST_COMPLETE = 4;

    private static final QuestCounter TERMS_HEARD = QuestCounter.named("termsHeard");
    private static final QuestCounter CRYPTOGRAM_HANDED_IN = QuestCounter.named("cryptogramHandedIn");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 140).items(DARK_CRYSTAL, DARK_OXYDE, CRYPTOGRAM_OF_THE_GODDESS_SWORD);

        registerKluck(quest);
        registerXenovia(quest);
        quest.kill(MOBS.keySet().stream().mapToInt(Integer::intValue).toArray())
                .atStep(EXPERIMENT_ASSISTANCE)
                .byRandomMember()
                .run(this::collectACrystal);
    }

    private void registerKluck(QuestRegistration quest) {
        quest.start(KLUCK)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30895-02.htm")
                .requires(
                        player -> quests.of(player, Q00139_ShadowFoxPart1.class).isCompleted(), "30895-00.htm")
                .offer("30895-01.htm")
                .accept("30895-03.htm");

        quest.talk(KLUCK).atStep(MID_GRADE_TEST).open("30895-04.html");
        quest.link(KLUCK, "30895-05.html", "30895-06.html")
                .atStep(MID_GRADE_TEST)
                .open();
        quest.link(KLUCK, "30895-07.html").atStep(MID_GRADE_TEST).run(click -> {
            click.progress().advanceTo(WHAT_THE_GODDESS_LEFT);
            click.open("30895-07.html");
        });
        quest.talk(KLUCK).atStep(WHAT_THE_GODDESS_LEFT, EXPERIMENT_ASSISTANCE).open("30895-08.html");
        quest.talk(KLUCK).atStep(TEST_COMPLETE).run(this::handInTheCryptogram);
        quest.link(KLUCK, "30895-10.html").atStep(TEST_COMPLETE).run(click -> {
            if (click.progress().get(CRYPTOGRAM_HANDED_IN) == 1) {
                click.open("30895-10.html");
            }
        });
        quest.link(KLUCK, "30895-11.html").atStep(TEST_COMPLETE).run(this::reward);
    }

    private void registerXenovia(QuestRegistration quest) {
        quest.talk(XENOVIA).atStep(MID_GRADE_TEST).open("30912-01.html");
        quest.talk(XENOVIA)
                .atStep(WHAT_THE_GODDESS_LEFT)
                .run(talk -> talk.open(talk.progress().get(TERMS_HEARD) == 1 ? "30912-07.html" : "30912-02.html"));
        quest.link(XENOVIA, "30912-03.html", "30912-04.html", "30912-05.html", "30912-08.html")
                .atStep(WHAT_THE_GODDESS_LEFT)
                .open();
        quest.link(XENOVIA, "30912-06.html").atStep(WHAT_THE_GODDESS_LEFT).run(click -> {
            click.progress().set(TERMS_HEARD, 1);
            click.open("30912-06.html");
        });
        quest.link(XENOVIA, "30912-09.html").atStep(WHAT_THE_GODDESS_LEFT).run(click -> {
            if (click.progress().get(TERMS_HEARD) == 1) {
                click.progress().advanceTo(EXPERIMENT_ASSISTANCE);
                click.open("30912-09.html");
            }
        });
        quest.talk(XENOVIA)
                .atStep(EXPERIMENT_ASSISTANCE)
                .run(talk -> talk.open(hasCrystalsForAnExperiment(talk.player()) ? "30912-11.html" : "30912-10.html"));
        quest.link(XENOVIA, "30912-14.html").atStep(EXPERIMENT_ASSISTANCE).run(this::experiment);
        quest.talk(XENOVIA).atStep(TEST_COMPLETE).open("30912-15.html");
    }

    private void collectACrystal(QuestKill kill) {
        items.collect(
                kill.player(),
                kill.npc(),
                DARK_CRYSTAL,
                1,
                NO_LIMIT,
                MOBS.get(kill.npc().getId()));
    }

    private boolean hasCrystalsForAnExperiment(Player player) {
        return items.count(player, DARK_CRYSTAL) >= CRYSTALS_FOR_AN_EXPERIMENT;
    }

    private void experiment(QuestClick click) {
        final Player player = click.player();
        if (!hasCrystalsForAnExperiment(player)) {
            return;
        }

        if (ClockBridge.random().nextInt(EXPERIMENT_TRIES) >= EXPERIMENT_SUCCESSES) {
            items.take(player, DARK_CRYSTAL, CRYSTALS_FOR_AN_EXPERIMENT);
            click.open("30912-14.html");
        } else if (items.count(player, DARK_OXYDE) < OXYDES_BEFORE_THE_LAST) {
            items.give(player, DARK_OXYDE, 1);
            items.take(player, DARK_CRYSTAL, CRYSTALS_FOR_AN_EXPERIMENT);
            click.open("30912-12.html");
        } else {
            items.give(player, CRYPTOGRAM_OF_THE_GODDESS_SWORD, 1);
            items.takeAll(player, DARK_CRYSTAL, DARK_OXYDE);
            click.progress().advanceTo(TEST_COMPLETE);
            click.open("30912-13.html");
        }
    }

    private void handInTheCryptogram(QuestTalk talk) {
        if (talk.progress().get(CRYPTOGRAM_HANDED_IN) == 1) {
            talk.open("30895-10.html");
            return;
        }

        items.takeAll(talk.player(), CRYPTOGRAM_OF_THE_GODDESS_SWORD);
        talk.progress().set(CRYPTOGRAM_HANDED_IN, 1);
        talk.open("30895-09.html");
    }

    private void reward(QuestClick click) {
        if (click.progress().get(CRYPTOGRAM_HANDED_IN) == 0) {
            return;
        }

        final Player player = click.player();
        items.rewardAdena(player, 18_775);
        if (player.getLevel() <= MAX_REWARD_LEVEL) {
            quests.rewardExperience(player, 30_000, 2_000);
        }
        click.progress().finish();
        click.open("30895-11.html");
    }
}
