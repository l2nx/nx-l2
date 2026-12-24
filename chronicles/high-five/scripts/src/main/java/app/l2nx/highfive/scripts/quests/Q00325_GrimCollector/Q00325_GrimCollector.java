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
package app.l2nx.highfive.scripts.quests.Q00325_GrimCollector;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Grim Collector (325)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00325_GrimCollector implements Script {
    // NPCs
    private static final int GUARD_CURTIZ = 30336;
    private static final int VARSAK = 30342;
    private static final int SAMED = 30434;

    // Items
    private static final int ANATOMY_DIAGRAM = 1349;
    private static final int ZOMBIE_HEAD = 1350;
    private static final int ZOMBIE_HEART = 1351;
    private static final int ZOMBIE_LIVER = 1352;
    private static final int SKULL = 1353;
    private static final int RIB_BONE = 1354;
    private static final int SPINE = 1355;
    private static final int ARM_BONE = 1356;
    private static final int THIGH_BONE = 1357;
    private static final int COMPLETE_SKELETON = 1358;

    // Rewards
    private static final Map<Integer, Integer> PRICES = Map.of(
            ZOMBIE_HEAD, 30,
            ZOMBIE_HEART, 20,
            ZOMBIE_LIVER, 20,
            SKULL, 100,
            RIB_BONE, 40,
            SPINE, 14,
            ARM_BONE, 14,
            THIGH_BONE, 14,
            COMPLETE_SKELETON, 341);
    private static final int BONUS_FOR_SKELETONS = 543;
    private static final int MANY_PIECES = 10;
    private static final int BONUS_FOR_MANY_PIECES = 1629;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int NO_LIMIT = 0;
    private static final double CHANCE_TO_ASSEMBLE = 0.8;
    private static final List<ItemHolder> BONES = Stream.of(SPINE, ARM_BONE, SKULL, RIB_BONE, THIGH_BONE)
            .map(bone -> Items.item(bone, 1))
            .toList();

    // Monsters
    private static final Map<Integer, List<Drop>> DROPS = Map.of(
            20026, // Ruin Zombie
            List.of(new Drop(ZOMBIE_HEAD, 0.30), new Drop(ZOMBIE_HEART, 0.20), new Drop(ZOMBIE_LIVER, 0.25)),
            20029, // Ruin Zombie Leader
            List.of(new Drop(ZOMBIE_HEAD, 0.30), new Drop(ZOMBIE_HEART, 0.22), new Drop(ZOMBIE_LIVER, 0.23)),
            20035, // Skeleton Tracker
            List.of(new Drop(SKULL, 0.05), new Drop(RIB_BONE, 0.10), new Drop(SPINE, 0.14), new Drop(THIGH_BONE, 0.50)),
            20042, // Skeleton Tracker Leader
            List.of(
                    new Drop(SKULL, 0.06),
                    new Drop(RIB_BONE, 0.13),
                    new Drop(ARM_BONE, 0.50),
                    new Drop(THIGH_BONE, 0.17)),
            20045, // Skeleton Scout
            List.of(new Drop(SKULL, 0.09), new Drop(SPINE, 0.50), new Drop(ARM_BONE, 0.18), new Drop(THIGH_BONE, 0.20)),
            20051, // Skeleton Bowman
            List.of(new Drop(SKULL, 0.09), new Drop(RIB_BONE, 0.50), new Drop(SPINE, 0.20), new Drop(ARM_BONE, 0.21)),
            20457, // Zombie Soldier
            List.of(new Drop(ZOMBIE_HEAD, 0.40), new Drop(ZOMBIE_HEART, 0.20), new Drop(ZOMBIE_LIVER, 0.20)),
            20458, // Zombie Warrior
            List.of(new Drop(ZOMBIE_HEAD, 0.40), new Drop(ZOMBIE_HEART, 0.30), new Drop(ZOMBIE_LIVER, 0.30)),
            20514, // Shield Skeleton
            List.of(
                    new Drop(SKULL, 0.06),
                    new Drop(RIB_BONE, 0.15),
                    new Drop(SPINE, 0.09),
                    new Drop(ARM_BONE, 0.01),
                    new Drop(THIGH_BONE, 0.33)),
            20515, // Skeleton Infantryman
            List.of(
                    new Drop(SKULL, 0.05),
                    new Drop(RIB_BONE, 0.15),
                    new Drop(SPINE, 0.11),
                    new Drop(ARM_BONE, 0.02),
                    new Drop(THIGH_BONE, 0.36)));

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    /** @param chance of this piece from one kill, which gives at most one of the list, as a part of 1 */
    @Builder(toBuilder = true)
    private record Drop(int item, double chance) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 325)
                .items(
                        ANATOMY_DIAGRAM,
                        ZOMBIE_HEAD,
                        ZOMBIE_HEART,
                        ZOMBIE_LIVER,
                        SKULL,
                        RIB_BONE,
                        SPINE,
                        ARM_BONE,
                        THIGH_BONE,
                        COMPLETE_SKELETON);

        quest.start(GUARD_CURTIZ)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30336-01.htm")
                .offer("30336-02.htm")
                .accept("30336-03.htm");
        quest.talk(GUARD_CURTIZ)
                .atStep(COLLECT)
                .run(talk -> talk.open(items.has(talk.player(), ANATOMY_DIAGRAM) ? "30336-05.html" : "30336-04.html"));

        quest.talk(VARSAK).atStep(COLLECT).run(this::offerToAssemble);
        quest.link(VARSAK, "assembleSkeleton").atStep(COLLECT).run(this::assemble);

        quest.talk(SAMED).atStep(COLLECT).run(this::askForPieces);
        quest.link(SAMED, "30434-02.htm").atStep(COLLECT).open();
        quest.link(SAMED, "30434-03.html").atStep(COLLECT).run(this::giveTheDiagram);
        quest.link(SAMED, "30434-06.html").atStep(COLLECT).run(this::sellAndQuit);
        quest.link(SAMED, "30434-07.html").atStep(COLLECT).run(this::sellEverything);
        quest.link(SAMED, "30434-09.html").atStep(COLLECT).run(this::sellSkeletons);

        DROPS.forEach((monster, drops) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, drops)));
    }

    private void collect(QuestKill kill, List<Drop> drops) {
        if (!items.has(kill.player(), ANATOMY_DIAGRAM)) {
            return;
        }

        double roll = ClockBridge.random().nextDouble();
        for (Drop drop : drops) {
            if (roll < drop.chance()) {
                items.collect(kill.player(), kill.npc(), drop.item(), 1, NO_LIMIT);
                return;
            }
            roll -= drop.chance();
        }
    }

    private void offerToAssemble(QuestTalk talk) {
        if (items.has(talk.player(), ANATOMY_DIAGRAM)) {
            talk.open("30342-01.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void assemble(QuestClick click) {
        if (!items.take(click.player(), BONES)) {
            click.open("30342-02.html");
        } else if (ClockBridge.random().nextDouble() < CHANCE_TO_ASSEMBLE) {
            items.give(click.player(), COMPLETE_SKELETON, 1);
            click.open("30342-03.html");
        } else {
            click.open("30342-04.html");
        }
    }

    private void askForPieces(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, ANATOMY_DIAGRAM)) {
            talk.open("30434-01.html");
        } else if (items.has(player, COMPLETE_SKELETON)) {
            talk.open("30434-08.html");
        } else {
            talk.open(piecesOf(player) > 0 ? "30434-05.html" : "30434-04.html");
        }
    }

    private void giveTheDiagram(QuestClick click) {
        if (!items.has(click.player(), ANATOMY_DIAGRAM)) {
            items.give(click.player(), ANATOMY_DIAGRAM, 1);
            click.open("30434-03.html");
        }
    }

    private void sellAndQuit(QuestClick click) {
        payForEverything(click.player());
        click.progress().finishRepeatable();
        click.open("30434-06.html");
    }

    private void sellEverything(QuestClick click) {
        payForEverything(click.player());
        items.takeAll(
                click.player(),
                ZOMBIE_HEAD,
                ZOMBIE_HEART,
                ZOMBIE_LIVER,
                SKULL,
                RIB_BONE,
                SPINE,
                ARM_BONE,
                THIGH_BONE,
                COMPLETE_SKELETON);
        click.open("30434-07.html");
    }

    private void sellSkeletons(QuestClick click) {
        final long skeletons = items.count(click.player(), COMPLETE_SKELETON);
        if (skeletons > 0) {
            items.rewardAdena(click.player(), (skeletons * PRICES.get(COMPLETE_SKELETON)) + BONUS_FOR_SKELETONS);
            items.takeAll(click.player(), COMPLETE_SKELETON);
            click.open("30434-09.html");
        }
    }

    private void payForEverything(Player player) {
        final long pieces = piecesOf(player);
        if (pieces == 0) {
            return;
        }

        long adena = PRICES.entrySet().stream()
                .mapToLong(price -> items.count(player, price.getKey()) * price.getValue())
                .sum();
        if (pieces >= MANY_PIECES) {
            adena += BONUS_FOR_MANY_PIECES;
        }
        if (items.has(player, COMPLETE_SKELETON)) {
            adena += BONUS_FOR_SKELETONS;
        }
        items.rewardAdena(player, adena);
    }

    private long piecesOf(Player player) {
        return PRICES.keySet().stream()
                .mapToLong(piece -> items.count(player, piece))
                .sum();
    }
}
