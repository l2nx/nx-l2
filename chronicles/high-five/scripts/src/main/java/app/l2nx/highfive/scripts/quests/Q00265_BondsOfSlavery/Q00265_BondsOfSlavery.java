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
package app.l2nx.highfive.scripts.quests.Q00265_BondsOfSlavery;

import app.l2nx.highfive.chat.NpcStringId;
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
 * Bonds of Slavery (265)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00265_BondsOfSlavery implements Script {
    // NPC
    private static final int KRISTIN = 30357;

    // Items
    private static final int IMP_SHACKLES = 1368;
    private static final int SOULSHOTS_FOR_BEGINNERS = 5789;
    private static final int SPIRITSHOTS_FOR_BEGINNERS = 5790;

    // Monsters
    private static final Map<Integer, Double> MONSTERS = Map.of(
            20004, 0.5, // Imp
            20005, 0.6); // Imp Elder

    // Misc
    private static final int MIN_LEVEL = 6;
    private static final int NO_LIMIT = 0;

    private static final int BRING_THE_SHACKLES = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 265).items(IMP_SHACKLES);

        quest.start(KRISTIN)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30357-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30357-02.html")
                .offer("30357-03.htm")
                .accept("30357-04.htm");
        quest.talk(KRISTIN).atStep(BRING_THE_SHACKLES).run(this::payForTheShackles);
        quest.link(KRISTIN, "30357-07.html").atStep(BRING_THE_SHACKLES).run(click -> {
            click.progress().finishRepeatable();
            click.open("30357-07.html");
        });
        quest.link(KRISTIN, "30357-08.html").atStep(BRING_THE_SHACKLES).open();

        MONSTERS.forEach((monster, chance) ->
                quest.kill(monster).atStep(BRING_THE_SHACKLES).byKiller().run(kill -> findAShackle(kill, chance)));
    }

    private void findAShackle(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), IMP_SHACKLES, 1, NO_LIMIT, chance);
    }

    private void payForTheShackles(QuestTalk talk) {
        final Player player = talk.player();
        final long shackles = items.count(player, IMP_SHACKLES);
        if (shackles == 0) {
            talk.open("30357-05.html");
            return;
        }

        items.takeAll(player, IMP_SHACKLES);
        items.rewardAdena(player, (shackles * 12) + (shackles >= 10 ? 500 : 0));
        if (NewbieGuide.takesTheFirstShots(player)) {
            final boolean mage = player.isMageClass();
            items.give(player, mage ? SPIRITSHOTS_FOR_BEGINNERS : SOULSHOTS_FOR_BEGINNERS, mage ? 3000 : 6000);
            player.tell(new SoundPlayed(mage ? "tutorial_voice_027" : "tutorial_voice_026"));
        }
        NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open("30357-06.html");
    }
}
