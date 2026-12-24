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
package app.l2nx.highfive.scripts.quests.Q00633_InTheForgottenVillage;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * In The Forgotten Village (633)
 * @author netvirus
 */
@RequiredArgsConstructor
public final class Q00633_InTheForgottenVillage implements Script {
    // NPC
    private static final int MINA = 31388;

    // Items
    private static final int RIB_BONE_OF_A_BLACK_MAGUS = 7544;
    private static final int ZOMBIES_LIVER = 7545;

    // Misc
    private static final int MIN_LEVEL = 65;
    private static final int REQUIRED_BONE_COUNT = 200;
    private static final int NO_LIMIT = 0;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_BONE = Map.ofEntries(
            Map.entry(21557, 0.394), // Bone Snatcher
            Map.entry(21558, 0.394), // Bone Snatcher
            Map.entry(21559, 0.436), // Bone Maker
            Map.entry(21560, 0.430), // Bone Shaper
            Map.entry(21563, 0.436), // Bone Collector
            Map.entry(21564, 0.414), // Skull Collector
            Map.entry(21565, 0.420), // Bone Animator
            Map.entry(21566, 0.460), // Skull Animator
            Map.entry(21567, 0.549), // Bone Slayer
            Map.entry(21572, 0.465), // Bone Sweeper
            Map.entry(21574, 0.586), // Bone Grinder
            Map.entry(21575, 0.329), // Bone Grinder
            Map.entry(21580, 0.462), // Bone Caster
            Map.entry(21581, 0.505), // Bone Puppeteer
            Map.entry(21583, 0.475), // Bone Scavenger
            Map.entry(21584, 0.475), // Bone Scavenger
            Map.entry(21596, 0.543), // Requiem Lord
            Map.entry(21599, 0.580), // Requiem Priest
            Map.entry(21601, 0.677)); // Requiem Behemoth
    private static final Map<Integer, Double> CHANCES_OF_A_LIVER = Map.ofEntries(
            Map.entry(21553, 0.417), // Trampled Man
            Map.entry(21554, 0.417), // Trampled Man
            Map.entry(21561, 0.538), // Sacrificed Man
            Map.entry(21570, 0.508), // Ghost of Betrayer
            Map.entry(21578, 0.649), // Behemoth Zombie
            Map.entry(21597, 0.510), // Requiem Behemoth
            Map.entry(21598, 0.572), // Requiem Behemoth
            Map.entry(21600, 0.561)); // Requiem Behemoth

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 633).items(RIB_BONE_OF_A_BLACK_MAGUS, ZOMBIES_LIVER);

        quest.start(MINA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31388-02.htm")
                .offer("31388-01.htm")
                .accept("31388-03.htm");
        quest.talk(MINA).atAnyStep().run(this::report);
        quest.link(MINA, "31388-04.html", "31388-05.html", "31388-06.html")
                .atAnyStep()
                .open();
        quest.link(MINA, "31388-07.html").atStep(RETURN).run(this::reward);
        quest.link(MINA, "31388-09.html").atAnyStep().run(this::quit);

        // A member who has all the bones stays in the draw: they still collect livers.
        CHANCES_OF_A_BONE.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collectBone(kill, chance)));
        CHANCES_OF_A_LIVER.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collectLiver(kill, chance)));
    }

    private void collectBone(QuestKill kill, double chance) {
        if (kill.progress().isAtStep(COLLECT)
                && items.collect(
                        kill.player(), kill.npc(), RIB_BONE_OF_A_BLACK_MAGUS, 1, REQUIRED_BONE_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void collectLiver(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), ZOMBIES_LIVER, 1, NO_LIMIT, chance);
    }

    private void report(QuestTalk talk) {
        talk.open(hasTheBones(talk.player()) ? "31388-04.html" : "31388-05.html");
    }

    private void reward(QuestClick click) {
        if (!hasTheBones(click.player())) {
            click.open("31388-08.html");
            return;
        }

        items.rewardAdena(click.player(), 25000);
        quests.rewardExperience(click.player(), 305235, 0);
        items.takeAll(click.player(), RIB_BONE_OF_A_BLACK_MAGUS);
        click.progress().advanceTo(COLLECT);
        click.open("31388-07.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("31388-09.html");
    }

    private boolean hasTheBones(Player player) {
        return items.count(player, RIB_BONE_OF_A_BLACK_MAGUS) >= REQUIRED_BONE_COUNT;
    }
}
