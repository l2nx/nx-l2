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
package app.l2nx.highfive.scripts.quests.Q00293_TheHiddenVeins;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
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
import lombok.RequiredArgsConstructor;

/**
 * The Hidden Veins (293)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00293_TheHiddenVeins implements Script {
    // NPCs
    private static final int FILAUR = 30535;
    private static final int CHICHIRIN = 30539;

    // Monsters
    private static final int[] MONSTERS = {
        20446, 20447, 20448,
    };

    // Items
    private static final int CHRYSOLITE_ORE = 1488;
    private static final int TORN_MAP_FRAGMENT = 1489;
    private static final int HIDDEN_ORE_MAP = 1490;
    private static final int SOULSHOTS_FOR_BEGINNERS = 5789;

    // Misc
    private static final int MIN_LEVEL = 6;
    private static final int NO_LIMIT = 0;
    private static final int REQUIRED_TORN_MAP_FRAGMENT = 4;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 293).items(CHRYSOLITE_ORE, TORN_MAP_FRAGMENT, HIDDEN_ORE_MAP);

        quest.start(FILAUR)
                .requires(player -> player.getRace() == Race.DWARF, "30535-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30535-02.htm")
                .offer("30535-03.htm")
                .accept("30535-04.htm");
        quest.talk(FILAUR).atStep(HUNT).run(this::payForTheFinds);
        quest.link(FILAUR, "30535-07.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("30535-07.html");
        });
        quest.link(FILAUR, "30535-08.html").atStep(HUNT).open();
        quest.talk(CHICHIRIN).atStep(HUNT).open("30539-01.html");
        quest.link(CHICHIRIN, "30539-03.html").atStep(HUNT).run(this::restoreTheMap);

        quest.kill(MONSTERS).atStep(HUNT).byKiller().run(this::search);
    }

    private void search(QuestKill kill) {
        final int roll = ClockBridge.random().nextInt(100);
        if (roll >= 50) {
            items.collect(kill.player(), kill.npc(), CHRYSOLITE_ORE, 1, NO_LIMIT);
        } else if (roll < 5) {
            items.collect(kill.player(), kill.npc(), TORN_MAP_FRAGMENT, 1, NO_LIMIT);
        }
    }

    private void restoreTheMap(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, TORN_MAP_FRAGMENT, REQUIRED_TORN_MAP_FRAGMENT)) {
            click.open("30539-02.html");
            return;
        }

        items.give(player, HIDDEN_ORE_MAP, 1);
        click.open("30539-03.html");
    }

    private void payForTheFinds(QuestTalk talk) {
        final Player player = talk.player();
        final long ores = items.count(player, CHRYSOLITE_ORE);
        final long maps = items.count(player, HIDDEN_ORE_MAP);
        if ((ores + maps) == 0) {
            talk.open("30535-05.html");
            return;
        }

        items.takeAll(player, CHRYSOLITE_ORE, HIDDEN_ORE_MAP);
        items.rewardAdena(player, (ores * 5) + (maps * 500) + ((ores + maps) >= 10 ? 2000 : 0));
        // A mystic gets no shots here, and has had the first ones all the same.
        if (NewbieGuide.takesTheFirstShots(player) && !player.isMageClass()) {
            items.give(player, SOULSHOTS_FOR_BEGINNERS, 6000);
            player.tell(new SoundPlayed("tutorial_voice_026"));
        }
        NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        if (ores == 0) {
            talk.open("30535-09.html");
        } else {
            talk.open(maps > 0 ? "30535-10.html" : "30535-06.html");
        }
    }
}
