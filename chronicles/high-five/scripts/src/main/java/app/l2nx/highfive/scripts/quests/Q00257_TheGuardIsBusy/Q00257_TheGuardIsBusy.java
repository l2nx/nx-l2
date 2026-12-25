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
package app.l2nx.highfive.scripts.quests.Q00257_TheGuardIsBusy;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The Guard is Busy (257)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00257_TheGuardIsBusy implements Script {
    // NPC
    private static final int GILBERT = 30039;

    // Items
    private static final int GLUDIO_LORDS_MARK = 1084;
    private static final int ORC_AMULET = 752;
    private static final int ORC_NECKLACE = 1085;
    private static final int WEREWOLF_FANG = 1086;
    private static final int SPIRITSHOTS_FOR_BEGINNERS = 5790;
    private static final int SOULSHOTS_FOR_BEGINNERS = 5789;

    // Monsters
    private static final int ORC_ARCHER = 20006;
    private static final Map<Integer, Drop> MONSTERS = Map.of(
            ORC_ARCHER,
            drop(ORC_AMULET, 1),
            20093,
            drop(ORC_NECKLACE, 0.85), // Orc Fighter
            20096,
            drop(ORC_NECKLACE, 0.95), // Orc Fighter Sub Leader
            20098,
            drop(ORC_NECKLACE, 1), // Orc Fighter Leader
            20130,
            drop(ORC_AMULET, 0.7), // Orc
            20131,
            drop(ORC_AMULET, 0.9), // Orc Grunt
            20132,
            drop(WEREWOLF_FANG, 0.7), // Werewolf
            20342,
            drop(WEREWOLF_FANG, 1), // Werewolf Chieftain
            20343,
            drop(WEREWOLF_FANG, 0.85)); // Werewolf Hunter

    // Misc
    private static final int MIN_LEVEL = 6;
    private static final int NO_LIMIT = 0;
    private static final double TWO_AMULETS_CHANCE = 0.2;

    private final Quests quests;
    private final Items items;

    @Builder(toBuilder = true)
    private record Drop(int item, double chance) {}

    private static Drop drop(int item, double chance) {
        return Drop.builder().item(item).chance(chance).build();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 257).items(ORC_AMULET, GLUDIO_LORDS_MARK, ORC_NECKLACE, WEREWOLF_FANG);

        quest.start(GILBERT)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30039-01.html")
                .offer("30039-02.htm")
                .accept("30039-03.htm", this::begin);
        quest.talk(GILBERT).atAnyStep().run(this::payForTheProofs);
        quest.link(GILBERT, "30039-05.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("30039-05.html");
        });
        quest.link(GILBERT, "30039-06.html").atAnyStep().open();

        MONSTERS.forEach((monster, drop) ->
                quest.kill(monster).atAnyStep().byKiller().run(kill -> findAProof(kill, monster, drop)));
    }

    private void begin(QuestClick click) {
        items.give(click.player(), GLUDIO_LORDS_MARK, 1);
        click.open("30039-03.htm");
    }

    private void findAProof(QuestKill kill, int monster, Drop drop) {
        final int count = (monster == ORC_ARCHER) && (ClockBridge.random().nextDouble() < TWO_AMULETS_CHANCE) ? 2 : 1;
        items.collect(kill.player(), kill.npc(), drop.item(), count, NO_LIMIT, drop.chance());
    }

    private void payForTheProofs(QuestTalk talk) {
        final Player player = talk.player();
        final long amulets = items.count(player, ORC_AMULET);
        final long others = items.count(player, ORC_NECKLACE) + items.count(player, WEREWOLF_FANG);
        if ((amulets + others) == 0) {
            talk.open("30039-04.html");
            return;
        }

        items.takeAll(player, ORC_AMULET, ORC_NECKLACE, WEREWOLF_FANG);
        items.rewardAdena(player, (amulets * 10) + (others * 20) + ((amulets + others) >= 10 ? 1000 : 0));
        if (NewbieGuide.takesTheFirstShots(player)) {
            final boolean mage = player.isMageClass();
            items.give(player, mage ? SPIRITSHOTS_FOR_BEGINNERS : SOULSHOTS_FOR_BEGINNERS, mage ? 3000 : 6000);
            player.tell(new SoundPlayed(mage ? "tutorial_voice_027" : "tutorial_voice_026"));
        }
        NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open("30039-07.html");
    }
}
