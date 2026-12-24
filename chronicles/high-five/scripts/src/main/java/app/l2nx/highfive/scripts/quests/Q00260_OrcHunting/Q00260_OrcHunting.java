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
package app.l2nx.highfive.scripts.quests.Q00260_OrcHunting;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Orc Hunting (260)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00260_OrcHunting implements Script {
    // NPC
    private static final int RAYEN = 30221;

    // Items
    private static final int ORC_AMULET = 1114;
    private static final int ORC_NECKLACE = 1115;
    private static final ItemHolder SPIRITSHOTS_NO_GRADE_FOR_ROOKIES = new ItemHolder(5790, 3000);
    private static final ItemHolder SOULSHOTS_NO_GRADE_FOR_ROOKIES = new ItemHolder(5789, 6000);

    // Monsters
    private static final Map<Integer, Integer> MONSTERS = Map.of(
            20468, ORC_AMULET, // Kaboo Orc
            20469, ORC_AMULET, // Kaboo Orc Archer
            20470, ORC_AMULET, // Kaboo Orc Grunt
            20471, ORC_NECKLACE, // Kaboo Orc Fighter
            20472, ORC_NECKLACE, // Kaboo Orc Fighter Leader
            20473, ORC_NECKLACE); // Kaboo Orc Fighter Lieutenant

    // Misc
    private static final int MIN_LEVEL = 6;
    private static final int NO_LIMIT = 0;
    private static final double CHANCE = 0.5;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 260).items(ORC_AMULET, ORC_NECKLACE);

        quest.start(RAYEN)
                .requires(player -> player.getRace() == Race.ELF, "30221-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30221-02.html")
                .offer("30221-03.htm")
                .accept("30221-04.htm");
        quest.talk(RAYEN).atAnyStep().run(this::payForTheTrophies);
        quest.link(RAYEN, "30221-07.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("30221-07.html");
        });
        quest.link(RAYEN, "30221-08.html").atAnyStep().open();

        MONSTERS.forEach((monster, trophy) -> quest.kill(monster)
                .atAnyStep()
                .byKiller()
                .run(kill -> items.collect(kill.player(), kill.npc(), trophy, 1, NO_LIMIT, CHANCE)));
    }

    private void payForTheTrophies(QuestTalk talk) {
        final Player player = talk.player();
        final long amulets = items.count(player, ORC_AMULET);
        final long necklaces = items.count(player, ORC_NECKLACE);
        if ((amulets + necklaces) == 0) {
            talk.open("30221-05.html");
            return;
        }

        items.takeAll(player, ORC_AMULET, ORC_NECKLACE);
        items.rewardAdena(player, (amulets * 12) + (necklaces * 30) + ((amulets + necklaces) >= 10 ? 1000 : 0));
        if (NewbieGuide.takesTheFirstShots(player)) {
            final ItemHolder shots =
                    player.isMageClass() ? SPIRITSHOTS_NO_GRADE_FOR_ROOKIES : SOULSHOTS_NO_GRADE_FOR_ROOKIES;
            items.give(player, shots.getId(), shots.getCount());
            player.tell(new SoundPlayed(player.isMageClass() ? "tutorial_voice_027" : "tutorial_voice_026"));
        }
        NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open("30221-06.html");
    }
}
