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
package app.l2nx.highfive.scripts.quests.Q00273_InvadersOfTheHolyLand;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Invaders of the Holy Land (273)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00273_InvadersOfTheHolyLand implements Script {
    // NPC
    private static final int VARKEES = 30566;

    // Items
    private static final int BLACK_SOULSTONE = 1475;
    private static final int RED_SOULSTONE = 1476;
    private static final int SOULSHOTS_FOR_BEGINNERS = 5789;

    // Monsters, with the highest roll of 100 that still gives the black stone; above it the red one comes
    private static final Map<Integer, Integer> MONSTERS = Map.of(
            20311, 90, // Rakeclaw Imp
            20312, 87, // Rakeclaw Imp Hunter
            20313, 77); // Rakeclaw Imp Chieftain

    // Misc
    private static final int MIN_LEVEL = 6;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 273).items(BLACK_SOULSTONE, RED_SOULSTONE);

        quest.start(VARKEES)
                .requires(player -> player.getRace() == Race.ORC, "30566-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30566-02.htm")
                .offer("30566-03.htm")
                .accept("30566-04.htm");
        quest.talk(VARKEES).atStep(HUNT).run(this::payForTheStones);
        quest.link(VARKEES, "30566-08.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("30566-08.html");
        });
        quest.link(VARKEES, "30566-09.html").atStep(HUNT).open();

        MONSTERS.forEach(
                (monster, black) -> quest.kill(monster).atStep(HUNT).byKiller().run(kill -> findAStone(kill, black)));
    }

    private void findAStone(QuestKill kill, int black) {
        final int stone = ClockBridge.random().nextInt(100) <= black ? BLACK_SOULSTONE : RED_SOULSTONE;
        items.collect(kill.player(), kill.npc(), stone, 1, NO_LIMIT);
    }

    private void payForTheStones(QuestTalk talk) {
        final Player player = talk.player();
        final long black = items.count(player, BLACK_SOULSTONE);
        final long red = items.count(player, RED_SOULSTONE);
        if ((black + red) == 0) {
            talk.open("30566-05.html");
            return;
        }

        items.takeAll(player, BLACK_SOULSTONE, RED_SOULSTONE);
        final long bonus = red > 0 ? ((red + black) >= 10 ? 1800 : 0) : (black >= 10 ? 1500 : 0);
        items.rewardAdena(player, (red * 10) + (black * 3) + bonus);
        if (NewbieGuide.takesTheFirstShots(player)) {
            items.give(player, SOULSHOTS_FOR_BEGINNERS, 6000);
            player.tell(new SoundPlayed("tutorial_voice_026"));
        }
        NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open(red > 0 ? "30566-07.html" : "30566-06.html");
    }
}
