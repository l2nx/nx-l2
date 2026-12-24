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
package app.l2nx.highfive.scripts.quests.Q00619_RelicsOfTheOldEmpire;

import app.l2nx.highfive.clock.ClockBridge;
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
 * Relics of the Old Empire (619)
 * @author Adry_85, jurchiks
 */
@RequiredArgsConstructor
public final class Q00619_RelicsOfTheOldEmpire implements Script {
    // NPC
    private static final int GHOST_OF_ADVENTURER = 31538;

    // Items
    private static final int ENTRANCE_PASS_TO_THE_SEPULCHER = 7075;
    private static final int BROKEN_RELIC_PART = 7254;

    // Misc
    private static final int MIN_LEVEL = 74;
    private static final int REQUIRED_RELIC_COUNT = 1000;
    private static final int NO_LIMIT = 0;
    private static final double CHANCE_OF_A_PASS = 1.0 / 30;

    /** The monsters from this number on are those of the valley, which also drop the entrance pass. */
    private static final int FIRST_MONSTER_OF_THE_VALLEY = 21396;

    private static final int COLLECT = 1;

    // Reward
    private static final int[] RECIPES = {
        6881, // Recipe: Forgotten Blade (60%)
        6883, // Recipe: Basalt Battlehammer (60%)
        6885, // Recipe: Imperial Staff (60%)
        6887, // Recipe: Angel Slayer (60%)
        6891, // Recipe: Dragon Hunter Axe (60%)
        6893, // Recipe: Saint Spear (60%)
        6895, // Recipe: Demon Splinter (60%)
        6897, // Recipe: Heavens Divider (60%)
        6899, // Recipe: Arcana Mace (60%)
        7580, // Recipe: Draconic Bow (60%)
    };

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_RELIC = Map.ofEntries(
            Map.entry(21396, 0.51), // carrion_scarab
            Map.entry(21397, 0.50), // carrion_scarab_a
            Map.entry(21398, 0.95), // soldier_scarab
            Map.entry(21399, 0.84), // soldier_scarab_a
            Map.entry(21400, 0.76), // hexa_beetle
            Map.entry(21401, 0.67), // hexa_beetle_a
            Map.entry(21402, 0.69), // katraxith
            Map.entry(21403, 0.80), // katraxith_a
            Map.entry(21404, 0.90), // tera_beetle
            Map.entry(21405, 0.64), // tera_beetle_a
            Map.entry(21406, 0.87), // imperial_knight
            Map.entry(21407, 0.56), // imperial_knight_a
            Map.entry(21408, 0.82), // imperial_guard
            Map.entry(21409, 0.92), // imperial_guard_a
            Map.entry(21410, 0.81), // guardian_scarab
            Map.entry(21411, 0.66), // guardian_scarab_a
            Map.entry(21413, 0.81), // ustralith_a
            Map.entry(21414, 0.79), // imperial_assassin
            Map.entry(21415, 0.80), // imperial_assassin_a
            Map.entry(21416, 0.82), // imperial_warlord
            Map.entry(21418, 0.66), // imperial_highguard
            Map.entry(21419, 0.67), // imperial_highguard_a
            Map.entry(21420, 0.82), // ashuras
            Map.entry(21421, 0.77), // ashuras_a
            Map.entry(21422, 0.88), // imperial_dancer
            Map.entry(21423, 0.94), // imperial_dancer_a
            Map.entry(21427, 0.74), // abraxian_a
            Map.entry(21428, 0.76), // hasturan
            Map.entry(21429, 0.80), // hasturan_a
            Map.entry(21431, 0.94), // ahrimanes_a
            Map.entry(21437, 0.69), // sacrifice_scarab
            Map.entry(21798, 0.33), // guard_skeleton_2d
            Map.entry(21799, 0.61), // guard_skeleton_3d
            Map.entry(21800, 0.31), // guard_undead
            Map.entry(18122, 0.93), // r11_roomboss_teleport
            Map.entry(18125, 0.93), // r12_roomboss_teleport
            Map.entry(18128, 0.93), // r13_roomboss_teleport
            Map.entry(18131, 0.93), // r14_roomboss_teleport
            Map.entry(18134, 0.90), // r1_warrior_longatk1_h
            Map.entry(18137, 0.89), // r1_wizard_h
            Map.entry(18141, 0.76), // r21_scarab_roombosss
            Map.entry(18142, 0.76), // r22_scarab_roombosss
            Map.entry(18143, 0.76), // r23_scarab_roombosss
            Map.entry(18144, 0.76), // r24_scarab_roombosss
            Map.entry(18145, 0.65), // r2_wizard_clanbuff
            Map.entry(18146, 0.66), // r2_warrior_longatk2
            Map.entry(18147, 0.62), // r2_wizard
            Map.entry(18148, 0.72), // r2_warrior
            Map.entry(18149, 0.63), // r2_bomb
            Map.entry(18166, 0.92), // r3_warrior
            Map.entry(18167, 0.92), // r3_warrior_longatk1_h
            Map.entry(18168, 0.93), // r3_warrior_longatk2
            Map.entry(18169, 0.90), // r3_warrior_selfbuff
            Map.entry(18170, 0.90), // r3_wizard_h
            Map.entry(18171, 0.94), // r3_wizard_clanbuff
            Map.entry(18172, 0.89), // r3_wizard_selfbuff
            Map.entry(18173, 0.99), // r41_roomboss_strong
            Map.entry(18175, 0.93), // r41_roomboss_teleport
            Map.entry(18176, 0.99), // r42_roomboss_strong
            Map.entry(18178, 0.93), // r42_roomboss_teleport
            Map.entry(18179, 0.99), // r43_roomboss_strong
            Map.entry(18181, 0.93), // r43_roomboss_teleport
            Map.entry(18182, 0.99), // r44_roomboss_strong
            Map.entry(18184, 0.93), // r44_roomboss_teleport
            Map.entry(18188, 0.90), // r4_warrior_longatk1_h
            Map.entry(18191, 0.89), // r4_wizard_h
            Map.entry(18195, 0.91), // r4_bomb
            Map.entry(18223, 0.90), // r5_warrior_longatk1_h
            Map.entry(18226, 0.89), // r5_wizard_h
            Map.entry(18230, 0.49)); // r5_bomb

    /** These always drop a relic; the percent is the chance of a second one. */
    private static final Map<Integer, Integer> PERCENTS_OF_TWO_RELICS = Map.ofEntries(
            Map.entry(21412, 6), // ustralith
            Map.entry(21417, 27), // imperial_warlord_a
            Map.entry(21424, 19), // ashikenas
            Map.entry(21425, 21), // ashikenas_a
            Map.entry(21426, 8), // abraxian
            Map.entry(21430, 10), // ahrimanes
            Map.entry(21432, 34), // chakram_beetle
            Map.entry(21433, 34), // jamadhr_beetle
            Map.entry(21434, 90), // priest_of_blood
            Map.entry(21435, 60), // sacrifice_guide
            Map.entry(21436, 66), // sacrifice_bearer
            Map.entry(18120, 28), // r11_roomboss_strong
            Map.entry(18121, 21), // r11_roomboss_weak
            Map.entry(18123, 28), // r12_roomboss_strong
            Map.entry(18124, 21), // r12_roomboss_weak
            Map.entry(18126, 28), // r13_roomboss_strong
            Map.entry(18127, 21), // r13_roomboss_weak
            Map.entry(18129, 28), // r14_roomboss_strong
            Map.entry(18130, 21), // r14_roomboss_weak
            Map.entry(18132, 30), // r1_beatle_healer
            Map.entry(18133, 20), // r1_scorpion_warrior
            Map.entry(18135, 20), // r1_warrior_longatk2
            Map.entry(18136, 20), // r1_warrior_selfbuff
            Map.entry(18138, 19), // r1_wizard_clanbuff
            Map.entry(18139, 17), // r1_wizard_debuff
            Map.entry(18140, 19), // r1_wizard_selfbuff
            Map.entry(18174, 22), // r41_roomboss_weak
            Map.entry(18177, 22), // r42_roomboss_weak
            Map.entry(18180, 22), // r43_roomboss_weak
            Map.entry(18183, 22), // r44_roomboss_weak
            Map.entry(18185, 23), // r4_healer_srddmagic
            Map.entry(18186, 24), // r4_hearler_srdebuff
            Map.entry(18187, 20), // r4_warrior
            Map.entry(18189, 20), // r4_warrior_longatk2
            Map.entry(18190, 20), // r4_warrior_selfbuff
            Map.entry(18192, 19), // r4_wizard_clanbuff
            Map.entry(18193, 17), // r4_wizard_debuff
            Map.entry(18194, 19), // r4_wizard_selfbuff
            Map.entry(18220, 24), // r5_healer1
            Map.entry(18221, 27), // r5_healer2
            Map.entry(18222, 21), // r5_warrior
            Map.entry(18224, 22), // r5_warrior_longatk2
            Map.entry(18225, 21), // r5_warrior_sbuff
            Map.entry(18227, 53), // r5_wizard_clanbuff
            Map.entry(18228, 15), // r5_wizard_debuff
            Map.entry(18229, 19)); // r5_wizard_slefbuff

    private static final int[] ARCHONS_OF_HALISHA = {18212, 18213, 18214, 18215, 18216, 18217, 18218, 18219};

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 619).items(BROKEN_RELIC_PART);

        quest.start(GHOST_OF_ADVENTURER)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31538-03.html")
                .offer("31538-01.htm")
                .accept("31538-02.htm");
        quest.talk(GHOST_OF_ADVENTURER).atStep(COLLECT).run(this::greet);
        quest.link(GHOST_OF_ADVENTURER, "31538-05.html").atStep(COLLECT).open();
        quest.link(GHOST_OF_ADVENTURER, "31538-06.html").atStep(COLLECT).run(this::reward);
        quest.link(GHOST_OF_ADVENTURER, "31538-08.html").atStep(COLLECT).run(click -> {
            click.progress().finishRepeatable();
            click.open("31538-08.html");
        });

        CHANCES_OF_A_RELIC.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> drop(kill, 1, chance)));
        PERCENTS_OF_TWO_RELICS.forEach((monster, percent) -> quest.kill(monster)
                .atStep(COLLECT)
                .byRandomMember()
                .run(kill -> drop(kill, ClockBridge.random().nextInt(100) < percent ? 2 : 1, 1)));
        quest.kill(ARCHONS_OF_HALISHA).atStep(COLLECT).byRandomMember().run(this::dropOfAnArchon);
    }

    private void greet(QuestTalk talk) {
        talk.open(hasEnough(talk.player()) ? "31538-04.html" : "31538-07.html");
    }

    private boolean hasEnough(Player player) {
        return items.count(player, BROKEN_RELIC_PART) >= REQUIRED_RELIC_COUNT;
    }

    private void reward(QuestClick click) {
        if (!hasEnough(click.player())) {
            return;
        }

        items.reward(click.player(), RECIPES[ClockBridge.random().nextInt(RECIPES.length)], 1);
        items.take(click.player(), BROKEN_RELIC_PART, REQUIRED_RELIC_COUNT);
        click.open("31538-06.html");
    }

    private void drop(QuestKill kill, int count, double chance) {
        items.collect(kill.player(), kill.npc(), BROKEN_RELIC_PART, count, NO_LIMIT, chance);
        if (kill.npc().getId() >= FIRST_MONSTER_OF_THE_VALLEY) {
            items.collect(
                    kill.player(), kill.npc(), ENTRANCE_PASS_TO_THE_SEPULCHER, 1, 1, NO_LIMIT, CHANCE_OF_A_PASS, false);
        }
    }

    private void dropOfAnArchon(QuestKill kill) {
        final int count = ClockBridge.random().nextInt(100) < 79 ? 4 : 3;
        items.collect(kill.player(), kill.npc(), BROKEN_RELIC_PART, count, NO_LIMIT);
    }
}
