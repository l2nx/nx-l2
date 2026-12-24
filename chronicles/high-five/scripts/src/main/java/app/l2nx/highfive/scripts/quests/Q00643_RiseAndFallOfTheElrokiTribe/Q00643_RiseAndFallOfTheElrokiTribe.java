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
package app.l2nx.highfive.scripts.quests.Q00643_RiseAndFallOfTheElrokiTribe;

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
import lombok.RequiredArgsConstructor;

/**
 * Rise and Fall of the Elroki Tribe (643)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00643_RiseAndFallOfTheElrokiTribe implements Script {
    // NPCs
    private static final int SINGSING = 32106;
    private static final int KARAKAWEI = 32117;

    // Item
    private static final int BONES_OF_A_PLAINS_DINOSAUR = 8776;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int BONE_PRICE = 1374;
    private static final int BONES_OF_A_RITUAL = 300;
    private static final int NO_LIMIT = 0;
    private static final double CHANCE_MOBS2 = 0.36;
    private static final double CHANCE_DEINO = 0.558;
    private static final int TWO_BONES_PERMILLE = 116;
    private static final QuestCounter MET_KARAKAWEI = QuestCounter.named("metKarakawei");

    // Rewards
    private static final int[] PIECES = {
        8712, // Sirra's Blade Edge
        8713, // Sword of Ipos Blade
        8714, // Barakiel's Axe Piece
        8715, // Behemoth's Tuning Fork Piece
        8716, // Naga Storm Piece
        8717, // Tiphon's Spear Edge
        8718, // Shyeed's Bow Shaft
        8719, // Sobekk's Hurricane Edge
        8720, // Themis' Tongue Piece
        8721, // Cabrio's Hand Head
        8722, // Daimon Crystal Fragment
    };

    // Monsters
    private static final int[] MOBS1 = {
        22200, // Ornithomimus
        22201, // Ornithomimus
        22202, // Ornithomimus
        22204, // Deinonychus
        22205, // Deinonychus
        22208, // Pachycephalosaurus
        22209, // Pachycephalosaurus
        22210, // Pachycephalosaurus
        22211, // Wild Strider
        22212, // Wild Strider
        22213, // Wild Strider
        22219, // Ornithomimus
        22220, // Deinonychus
        22221, // Pachycephalosaurus
        22222, // Wild Strider
        22224, // Ornithomimus
        22225, // Deinonychus
        22226, // Pachycephalosaurus
        22227, // Wild Strider
    };

    private static final int[] MOBS2 = {
        22742, // Ornithomimus
        22743, // Deinonychus
        22744, // Ornithomimus
        22745, // Deinonychus
    };

    private static final int DEINONYCHUS = 22203;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 643).items(BONES_OF_A_PLAINS_DINOSAUR);

        // The level is in the choice of the page: the yes of a player below it has a page of its own.
        quest.start(SINGSING)
                .offer(player -> player.getLevel() >= MIN_LEVEL ? "32106-01.htm" : "32106-06.html")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "32106-07.html")
                .pages("32106-02.htm", "32106-04.htm")
                .accept("quest_accept", click -> click.open("32106-03.html"));

        quest.talk(SINGSING)
                .atAnyStep()
                .run(talk -> talk.open(hasBones(talk.player()) ? "32106-08.html" : "32106-14.html"));
        quest.talk(KARAKAWEI).atAnyStep().run(this::greet);

        quest.link(SINGSING, "32106-05.html", "32106-10.html", "32106-13.html")
                .atAnyStep()
                .open();
        quest.link(SINGSING, "32106-09.html").atAnyStep().run(click -> {
            sellBones(click.player());
            click.open("32106-09.html");
        });
        quest.link(SINGSING, "exit").atAnyStep().run(this::quit);
        quest.link(KARAKAWEI, "32117-02.html", "32117-06.html", "32117-07.html")
                .atAnyStep()
                .open();
        quest.link(KARAKAWEI, "exchange").atAnyStep().run(this::exchange);

        quest.kill(MOBS1).atStep(HUNT).byRandomMember().run(this::collectFromPlains);
        quest.kill(MOBS2).atStep(HUNT).byRandomMember().run(kill -> collect(kill, CHANCE_MOBS2));
        quest.kill(DEINONYCHUS).atStep(HUNT).byRandomMember().run(kill -> collect(kill, CHANCE_DEINO));
    }

    private void collectFromPlains(QuestKill kill) {
        final int bones = ClockBridge.random().nextInt(1000) < TWO_BONES_PERMILLE ? 2 : 1;
        items.collect(kill.player(), kill.npc(), BONES_OF_A_PLAINS_DINOSAUR, bones, NO_LIMIT);
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), BONES_OF_A_PLAINS_DINOSAUR, 1, NO_LIMIT, chance);
    }

    private void greet(QuestTalk talk) {
        if (talk.progress().get(MET_KARAKAWEI) == 0) {
            talk.progress().set(MET_KARAKAWEI, 1);
            talk.open("32117-01.html");
        } else {
            talk.open("32117-03.html");
        }
    }

    private boolean hasBones(Player player) {
        return items.has(player, BONES_OF_A_PLAINS_DINOSAUR);
    }

    private void payForBones(Player player) {
        items.rewardAdena(player, BONE_PRICE * items.count(player, BONES_OF_A_PLAINS_DINOSAUR));
    }

    private void sellBones(Player player) {
        payForBones(player);
        items.takeAll(player, BONES_OF_A_PLAINS_DINOSAUR);
    }

    private void quit(QuestClick click) {
        String page = "32106-11.html";
        if (hasBones(click.player())) {
            payForBones(click.player());
            page = "32106-12.html";
        }
        click.progress().finishRepeatable();
        click.open(page);
    }

    private void exchange(QuestClick click) {
        if (items.count(click.player(), BONES_OF_A_PLAINS_DINOSAUR) < BONES_OF_A_RITUAL) {
            click.open("32117-04.html");
            return;
        }

        items.reward(click.player(), PIECES[ClockBridge.random().nextInt(PIECES.length)], 5);
        items.take(click.player(), BONES_OF_A_PLAINS_DINOSAUR, BONES_OF_A_RITUAL);
        quests.playMilestone(click.player());
        click.open("32117-05.html");
    }
}
