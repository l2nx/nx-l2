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
package app.l2nx.highfive.scripts.quests.Q00162_CurseOfTheUndergroundFortress;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Curse of the Underground Fortress (162)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00162_CurseOfTheUndergroundFortress implements Script {
    // NPC
    private static final int UNOREN = 30147;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_SKULL = Map.of(
            20033, 0.25, // Shade Horror
            20345, 0.26, // Dark Terror
            20371, 0.23); // Mist Terror
    private static final Map<Integer, Double> CHANCES_OF_A_BONE = Map.of(
            20463, 0.25, // Dungeon Skeleton Archer
            20464, 0.23, // Dungeon Skeleton
            20504, 0.26); // Dread Soldier

    // Items
    private static final int BONE_SHIELD = 625;
    private static final int BONE_FRAGMENT = 1158;
    private static final int ELF_SKULL = 1159;

    // Misc
    private static final int MIN_LEVEL = 12;
    private static final int SKULLS = 3;
    private static final int BONES = 10;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 162).items(BONE_FRAGMENT, ELF_SKULL);

        quest.start(UNOREN)
                .requires(player -> player.getRace() != Race.DARK_ELF, "30147-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30147-01.htm")
                .offer("30147-02.htm")
                .pages("30147-03.htm")
                .accept("30147-04.htm");
        quest.talk(UNOREN).atStep(COLLECT).open("30147-05.html");
        quest.talk(UNOREN).atStep(RETURN).run(this::reward);

        CHANCES_OF_A_SKULL.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, ELF_SKULL, SKULLS, chance)));
        CHANCES_OF_A_BONE.forEach((monster, chance) -> quest.kill(monster)
                .atStep(COLLECT)
                .byKiller()
                .run(kill -> collect(kill, BONE_FRAGMENT, BONES, chance)));
    }

    private void collect(QuestKill kill, int item, int limit, double chance) {
        if (items.collect(kill.player(), kill.npc(), item, 1, limit, chance) && hasAll(kill.player())) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (!hasAll(talk.player())) {
            talk.open("30147-05.html");
            return;
        }

        items.give(talk.player(), BONE_SHIELD, 1);
        quests.rewardExperience(talk.player(), 22652, 1004);
        items.rewardAdena(talk.player(), 24000);
        talk.progress().finish();
        talk.open("30147-06.html");
    }

    private boolean hasAll(Player player) {
        return (items.count(player, ELF_SKULL) >= SKULLS) && (items.count(player, BONE_FRAGMENT) >= BONES);
    }
}
