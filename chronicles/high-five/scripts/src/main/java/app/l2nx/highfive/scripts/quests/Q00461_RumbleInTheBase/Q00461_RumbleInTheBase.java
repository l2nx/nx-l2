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
package app.l2nx.highfive.scripts.quests.Q00461_RumbleInTheBase;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00252_ItSmellsDelicious.Q00252_ItSmellsDelicious;
import lombok.RequiredArgsConstructor;

/**
 * Rumble in the Base (461)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00461_RumbleInTheBase implements Script {
    // NPC
    private static final int STAN = 30200;

    // Items
    private static final int SHINY_SALMON = 15503;
    private static final int SHOES_STRING_OF_SEL_MAHUM = 16382;

    // Monsters
    private static final int[] SEL_MAHUM_SOLDIERS = {22780, 22781, 22782, 22783, 22784, 22785};
    private static final int SEL_MAHUM_CHEF = 18908;

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final int SALMON_COUNT = 5;
    private static final int SHOES_STRING_COUNT = 10;
    private static final double SALMON_CHANCE = 0.782;

    private static final int BASIC_COMFORTS = 1;
    private static final int MISSION_COMPLETE = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 461).items(SHINY_SALMON, SHOES_STRING_OF_SEL_MAHUM);

        quest.start(STAN)
                .daily("30200-03.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30200-02.htm")
                .requires(
                        player -> quests.of(player, Q00252_ItSmellsDelicious.class)
                                .isCompleted(),
                        "30200-02.htm")
                .offer("30200-01.htm")
                .pages("30200-04.htm")
                .accept("30200-05.htm");
        quest.talk(STAN).atStep(BASIC_COMFORTS).open("30200-06.html");
        quest.talk(STAN).atStep(MISSION_COMPLETE).run(this::reward);

        // The salmon of the chef is for the killer only.
        quest.kill(SEL_MAHUM_CHEF).atStep(BASIC_COMFORTS).byKiller().run(this::collectSalmon);
        quest.kill(SEL_MAHUM_SOLDIERS)
                .atStep(BASIC_COMFORTS)
                .byRandomMember(player -> items.count(player, SHOES_STRING_OF_SEL_MAHUM) < SHOES_STRING_COUNT)
                .run(this::collectShoesString);
    }

    private void collectSalmon(QuestKill kill) {
        collect(kill, SHINY_SALMON, SALMON_COUNT, SALMON_CHANCE);
    }

    private void collectShoesString(QuestKill kill) {
        final double chance = switch (kill.npc().getId()) {
            case 22781 -> 0.772;
            case 22783 -> 0.563;
            case 22785 -> 0.271;
            default -> 0.581;
        };
        collect(kill, SHOES_STRING_OF_SEL_MAHUM, SHOES_STRING_COUNT, chance);
    }

    private void collect(QuestKill kill, int item, int limit, double chance) {
        if (items.collectUntil(kill.player(), kill.npc(), item, 1, limit, chance, this::hasAll)) {
            kill.progress().advanceQuietlyTo(MISSION_COMPLETE);
        }
    }

    private void reward(QuestTalk talk) {
        quests.rewardExperience(talk.player(), 224784, 342528);
        talk.progress().finish();
        talk.open("30200-07.html");
    }

    private boolean hasAll(Player player) {
        return (items.count(player, SHINY_SALMON) >= SALMON_COUNT)
                && (items.count(player, SHOES_STRING_OF_SEL_MAHUM) >= SHOES_STRING_COUNT);
    }
}
