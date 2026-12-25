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
package app.l2nx.highfive.scripts.quests.Q00281_HeadForTheHills;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Head for the Hills! (281)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00281_HeadForTheHills implements Script {
    // NPC
    private static final int MERCELA = 32173;

    // Items
    private static final int CLAWS = 9796;
    private static final int SCROLL_OF_ESCAPE = 736;
    private static final int SOULSHOTS_FOR_BEGINNERS = 5789;
    private static final int SPIRITSHOTS_FOR_BEGINNERS = 5790;
    private static final int[] PIECES_OF_GEAR = {
        115, // Earring of Wisdom
        876, // Ring of Anguish
        907, // Necklace of Anguish
        22, // Leather Shirt
        428, // Feriotic Tunic
        1100, // Cotton Tunic
        29, // Leather Pants
        463, // Feriotic Stockings
        1103, // Cotton Stockings
    };

    // Monsters
    private static final Map<Integer, Double> MONSTERS = Map.of(
            22234, 0.391, // Green Goblin
            22235, 0.451, // Mountain Werewolf
            22236, 0.651, // Muertos Archer
            22237, 0.721, // Mountain Fungus
            22238, 0.921, // Mountain Werewolf Chief
            22239, 0.991); // Muertos Guard

    // Misc
    private static final int MIN_LEVEL = 6;
    private static final int NO_LIMIT = 0;
    private static final int CLAWS_FOR_AN_ITEM = 50;
    // The highest roll of 1000 that still gives a piece of gear
    private static final int GEAR_ROLL = 360;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 281).items(CLAWS);

        quest.start(MERCELA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32173-02.htm")
                .offer("32173-01.htm")
                .accept("32173-03.htm");
        quest.talk(MERCELA)
                .atStep(HUNT)
                .run(talk -> talk.open(items.has(talk.player(), CLAWS) ? "32173-05.html" : "32173-04.html"));
        quest.link(MERCELA, "32173-06.html").atStep(HUNT).run(this::sellTheClaws);
        quest.link(MERCELA, "32173-11.html").atStep(HUNT).run(this::swapForAnItem);
        quest.link(MERCELA, "32173-08.html").atStep(HUNT).open();
        quest.link(MERCELA, "32173-09.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("32173-09.html");
        });

        MONSTERS.forEach(
                (monster, chance) -> quest.kill(monster).atStep(HUNT).byKiller().run(kill -> findAClaw(kill, chance)));
    }

    private void findAClaw(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), CLAWS, 1, NO_LIMIT, chance);
    }

    private void sellTheClaws(QuestClick click) {
        final Player player = click.player();
        final long claws = items.count(player, CLAWS);
        if (claws == 0) {
            click.open("32173-07.html");
            return;
        }

        items.takeAll(player, CLAWS);
        items.rewardAdena(player, (claws * 23) + (claws >= 10 ? 400 : 0));
        finishTheErrand(player);
        click.open("32173-06.html");
    }

    private void swapForAnItem(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, CLAWS, CLAWS_FOR_AN_ITEM)) {
            click.open("32173-10.html");
            return;
        }

        final int item = ClockBridge.random().nextInt(1000) <= GEAR_ROLL
                ? PIECES_OF_GEAR[ClockBridge.random().nextInt(PIECES_OF_GEAR.length)]
                : SCROLL_OF_ESCAPE;
        items.give(player, item, 1);
        finishTheErrand(player);
        click.open("32173-11.html");
    }

    private void finishTheErrand(Player player) {
        if (NewbieGuide.takesTheFirstShots(player)) {
            final boolean mage = player.isMageClass();
            items.give(player, mage ? SPIRITSHOTS_FOR_BEGINNERS : SOULSHOTS_FOR_BEGINNERS, mage ? 3000 : 6000);
            player.tell(new SoundPlayed(mage ? "tutorial_voice_027" : "tutorial_voice_026"));
        }
        NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
    }
}
