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
package app.l2nx.highfive.scripts.quests.Q00136_MoreThanMeetsTheEye;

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
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * More Than Meets the Eye (136)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00136_MoreThanMeetsTheEye implements Script {
    // NPCs
    private static final int HARDIN = 30832;
    private static final int ERRICKIN = 30701;
    private static final int CLAYTON = 30464;

    // Monsters
    private static final int GLASS_JAGUAR = 20250;
    private static final int MIRROR = 20639;

    /** The chance of one ectoplasm more, out of 1000. */
    private static final Map<Integer, Integer> GHOSTS = Map.of(20636, 0, 20637, 40, 20638, 90, MIRROR, 290);

    // Items
    private static final int ECTOPLASM = 9787;
    private static final int STABILIZED_ECTOPLASM = 9786;
    private static final int HARDINS_INSTRUCTIONS = 9788;
    private static final int GLASS_JAGUAR_CRYSTAL = 9789;
    private static final int BLANK_SEALBOOK = 9790;
    private static final int TRANSFORMATION_SEALBOOK = 9648;
    private static final int ECTOPLASMS_NEEDED = 35;
    private static final int CRYSTALS_NEEDED = 5;

    // Misc
    private static final int MIN_LEVEL = 50;

    private static final int HARDINS_RESEARCH = 1;
    private static final int ASK_ERRICKIN = 2;
    private static final int COLLECT_ECTOPLASM = 3;
    private static final int ECTOPLASM_COLLECTED = 4;
    private static final int STABILIZED_ECTOPLASM_ACQUIRED = 5;
    private static final int ORDER_THE_SEALBOOK = 6;
    private static final int COLLECT_CRYSTALS = 7;
    private static final int CRYSTALS_COLLECTED = 8;
    private static final int SEALBOOK_ACQUIRED = 9;

    // Where a player who has closed the window goes on
    private static final QuestCounter ERRICKIN_IS_WORKING = QuestCounter.named("errickinIsWorking");
    private static final QuestCounter ECTOPLASM_HANDED_IN = QuestCounter.named("ectoplasmHandedIn");
    private static final QuestCounter HEARD_OF_THE_SOUL = QuestCounter.named("heardOfTheSoul");
    private static final QuestCounter SEALBOOK_HANDED_IN = QuestCounter.named("sealbookHandedIn");
    private static final QuestCounter CONCOCTION_DRUNK = QuestCounter.named("concoctionDrunk");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 136)
                .items(ECTOPLASM, STABILIZED_ECTOPLASM, HARDINS_INSTRUCTIONS, GLASS_JAGUAR_CRYSTAL, BLANK_SEALBOOK);

        registerTheResearch(quest);
        registerErrickin(quest);
        registerClayton(quest);
        registerTheExperiment(quest);

        // Also at the steps after the hunts, for who has lost a piece on the way.
        GHOSTS.forEach((ghost, chance) -> quest.kill(ghost)
                .atStep(COLLECT_ECTOPLASM, ECTOPLASM_COLLECTED)
                .byKiller()
                .run(kill -> collectEctoplasm(kill, ghost, chance)));
        quest.kill(GLASS_JAGUAR)
                .atStep(COLLECT_CRYSTALS, CRYSTALS_COLLECTED)
                .byKiller()
                .run(this::collectACrystal);
    }

    private void registerTheResearch(QuestRegistration quest) {
        quest.start(HARDIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30832-02.htm")
                .offer("30832-01.htm")
                .accept("30832-03.htm");
        quest.talk(HARDIN).atStep(HARDINS_RESEARCH).open("30832-04.html");
        quest.link(HARDIN, "30832-05.html", "30832-06.html")
                .atStep(HARDINS_RESEARCH)
                .open();
        quest.link(HARDIN, "30832-07.html").atStep(HARDINS_RESEARCH).run(click -> {
            click.progress().advanceTo(ASK_ERRICKIN);
            click.open("30832-07.html");
        });
        quest.talk(HARDIN)
                .atStep(ASK_ERRICKIN, COLLECT_ECTOPLASM, ECTOPLASM_COLLECTED)
                .open("30832-08.html");

        quest.talk(HARDIN).atStep(STABILIZED_ECTOPLASM_ACQUIRED).run(this::handInTheEctoplasm);
        quest.link(HARDIN, "30832-11.html")
                .atStep(STABILIZED_ECTOPLASM_ACQUIRED)
                .run(this::hearOfTheSoul);
        quest.link(HARDIN, "30832-12.html", "30832-13.html")
                .atStep(STABILIZED_ECTOPLASM_ACQUIRED)
                .open();
        quest.link(HARDIN, "30832-14.html")
                .atStep(STABILIZED_ECTOPLASM_ACQUIRED)
                .run(this::takeTheInstructions);
        quest.talk(HARDIN)
                .atStep(ORDER_THE_SEALBOOK, COLLECT_CRYSTALS, CRYSTALS_COLLECTED)
                .open("30832-15.html");
        quest.giveAgain(items, HARDIN, HARDINS_INSTRUCTIONS, ORDER_THE_SEALBOOK);
    }

    private void registerErrickin(QuestRegistration quest) {
        quest.talk(ERRICKIN).atStep(HARDINS_RESEARCH).open("30701-01.html");
        quest.talk(ERRICKIN).atStep(ASK_ERRICKIN).open("30701-02.html");
        quest.link(ERRICKIN, "30701-03.html").atStep(ASK_ERRICKIN).run(click -> {
            click.progress().advanceTo(COLLECT_ECTOPLASM);
            click.open("30701-03.html");
        });
        quest.talk(ERRICKIN).atStep(COLLECT_ECTOPLASM).open("30701-04.html");
        quest.talk(ERRICKIN).atStep(ECTOPLASM_COLLECTED).run(this::letErrickinWork);
        quest.talk(ERRICKIN)
                .atStep(
                        STABILIZED_ECTOPLASM_ACQUIRED,
                        ORDER_THE_SEALBOOK,
                        COLLECT_CRYSTALS,
                        CRYSTALS_COLLECTED,
                        SEALBOOK_ACQUIRED)
                .open("30701-07.html");
        quest.giveAgain(
                items,
                ERRICKIN,
                STABILIZED_ECTOPLASM,
                progress -> progress.get(ECTOPLASM_HANDED_IN) == 0,
                STABILIZED_ECTOPLASM_ACQUIRED);
    }

    private void registerClayton(QuestRegistration quest) {
        quest.talk(CLAYTON)
                .atStep(
                        HARDINS_RESEARCH,
                        ASK_ERRICKIN,
                        COLLECT_ECTOPLASM,
                        ECTOPLASM_COLLECTED,
                        STABILIZED_ECTOPLASM_ACQUIRED)
                .open("30464-01.html");
        quest.talk(CLAYTON).atStep(ORDER_THE_SEALBOOK).open("30464-02.html");
        quest.link(CLAYTON, "30464-03.html").atStep(ORDER_THE_SEALBOOK).run(this::orderTheSealbook);
        quest.talk(CLAYTON).atStep(COLLECT_CRYSTALS).open("30464-04.html");
        quest.talk(CLAYTON).atStep(CRYSTALS_COLLECTED).run(this::handInTheCrystals);
        quest.talk(CLAYTON).atStep(SEALBOOK_ACQUIRED).open("30464-06.html");
        quest.giveAgain(
                items, CLAYTON, BLANK_SEALBOOK, progress -> progress.get(SEALBOOK_HANDED_IN) == 0, SEALBOOK_ACQUIRED);
    }

    private void registerTheExperiment(QuestRegistration quest) {
        quest.talk(HARDIN).atStep(SEALBOOK_ACQUIRED).run(this::handInTheSealbook);
        quest.link(HARDIN, "30832-17.html").atStep(SEALBOOK_ACQUIRED).run(click -> {
            if (click.progress().get(SEALBOOK_HANDED_IN) == 1) {
                click.progress().set(CONCOCTION_DRUNK, 1);
                click.open("30832-17.html");
            } else {
                click.openNothingHere();
            }
        });
        quest.link(HARDIN, "30832-18.html").atStep(SEALBOOK_ACQUIRED).open();
        quest.link(HARDIN, "30832-19.html").atStep(SEALBOOK_ACQUIRED).run(this::reward);
    }

    private void collectEctoplasm(QuestKill kill, int ghost, int chanceOfOneMore) {
        if (kill.progress().get(ERRICKIN_IS_WORKING) == 1) {
            return;
        }

        final Player player = kill.player();
        final long held = items.count(player, ECTOPLASM);
        final int sure = (ghost == MIRROR) && ((held + 2) < ECTOPLASMS_NEEDED) ? 2 : 1;
        final boolean oneMore =
                (ClockBridge.random().nextInt(1000) < chanceOfOneMore) && ((held + sure) < ECTOPLASMS_NEEDED);
        if (items.collect(player, kill.npc(), ECTOPLASM, oneMore ? sure + 1 : sure, ECTOPLASMS_NEEDED)) {
            kill.progress().advanceQuietlyTo(ECTOPLASM_COLLECTED);
        }
    }

    private void collectACrystal(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), GLASS_JAGUAR_CRYSTAL, 1, CRYSTALS_NEEDED)) {
            kill.progress().advanceQuietlyTo(CRYSTALS_COLLECTED);
        }
    }

    private void letErrickinWork(QuestTalk talk) {
        final Player player = talk.player();
        if (talk.progress().get(ERRICKIN_IS_WORKING) == 1) {
            items.give(player, STABILIZED_ECTOPLASM, 1);
            talk.progress().advanceTo(STABILIZED_ECTOPLASM_ACQUIRED);
            talk.open("30701-06.html");
        } else if (items.count(player, ECTOPLASM) >= ECTOPLASMS_NEEDED) {
            items.takeAll(player, ECTOPLASM);
            talk.progress().set(ERRICKIN_IS_WORKING, 1);
            talk.open("30701-05.html");
        } else {
            talk.open("30701-04.html");
        }
    }

    private void handInTheEctoplasm(QuestTalk talk) {
        if (talk.progress().get(HEARD_OF_THE_SOUL) == 1) {
            talk.open("30832-12.html");
        } else if (talk.progress().get(ECTOPLASM_HANDED_IN) == 1) {
            talk.open("30832-10.html");
        } else if (items.take(talk.player(), STABILIZED_ECTOPLASM, 1)) {
            talk.progress().set(ECTOPLASM_HANDED_IN, 1);
            talk.open("30832-09.html");
        } else {
            talk.open("30832-08.html");
        }
    }

    private void hearOfTheSoul(QuestClick click) {
        if (click.progress().get(ECTOPLASM_HANDED_IN) == 0) {
            click.openNothingHere();
            return;
        }

        click.progress().set(HEARD_OF_THE_SOUL, 1);
        click.open("30832-11.html");
    }

    private void takeTheInstructions(QuestClick click) {
        if (click.progress().get(ECTOPLASM_HANDED_IN) == 0) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), HARDINS_INSTRUCTIONS, 1);
        click.progress().advanceTo(ORDER_THE_SEALBOOK);
        click.open("30832-14.html");
    }

    private void orderTheSealbook(QuestClick click) {
        if (!items.take(click.player(), HARDINS_INSTRUCTIONS, 1)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(COLLECT_CRYSTALS);
        click.open("30464-03.html");
    }

    private void handInTheCrystals(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, GLASS_JAGUAR_CRYSTAL) < CRYSTALS_NEEDED) {
            talk.open("30464-04.html");
            return;
        }

        items.takeAll(player, GLASS_JAGUAR_CRYSTAL);
        items.give(player, BLANK_SEALBOOK, 1);
        talk.progress().advanceTo(SEALBOOK_ACQUIRED);
        talk.open("30464-05.html");
    }

    private void handInTheSealbook(QuestTalk talk) {
        if (talk.progress().get(CONCOCTION_DRUNK) == 1) {
            talk.open("30832-18.html");
        } else if (talk.progress().get(SEALBOOK_HANDED_IN) == 1) {
            talk.progress().set(CONCOCTION_DRUNK, 1);
            talk.open("30832-17.html");
        } else if (items.take(talk.player(), BLANK_SEALBOOK, 1)) {
            talk.progress().set(SEALBOOK_HANDED_IN, 1);
            talk.open("30832-16.html");
        } else {
            talk.open("30832-15.html");
        }
    }

    private void reward(QuestClick click) {
        if (click.progress().get(SEALBOOK_HANDED_IN) == 0) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), TRANSFORMATION_SEALBOOK, 1);
        items.rewardAdena(click.player(), 67_550);
        click.progress().finish();
        click.open("30832-19.html");
    }
}
