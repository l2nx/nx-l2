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
package app.l2nx.highfive.scripts.quests.Q00368_TrespassingIntoTheHolyGround;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Trespassing into the Holy Ground (368)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00368_TrespassingIntoTheHolyGround implements Script {
    // NPC
    private static final int RESTINA = 30926;

    // Item
    private static final int BLADE_STAKATO_FANG = 5881;

    // Misc
    private static final int MIN_LEVEL = 36;
    private static final int NO_LIMIT = 0;

    // Monsters
    private static final List<Stakato> STAKATOS = List.of(
            Stakato.builder().npcId(20794).lotsOfTheKiller(3).chance(0.60).build(), // Blade Stakato
            Stakato.builder().npcId(20795).lotsOfTheKiller(1).chance(0.57).build(), // Blade Stakato Worker
            Stakato.builder().npcId(20796).lotsOfTheKiller(3).chance(0.61).build(), // Blade Stakato Soldier
            Stakato.builder().npcId(20797).lotsOfTheKiller(1).chance(0.93).build()); // Blade Stakato Drone

    private final Quests quests;
    private final Items items;

    @Builder(toBuilder = true)
    private record Stakato(int npcId, int lotsOfTheKiller, double chance) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 368).items(BLADE_STAKATO_FANG);

        quest.start(RESTINA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30926-03.html")
                .offer("30926-01.htm")
                .accept("30926-02.htm");
        quest.talk(RESTINA).atAnyStep().run(this::reward);
        quest.link(RESTINA, "30926-05.html").atAnyStep().run(this::quit);
        quest.link(RESTINA, "30926-06.html").atAnyStep().open();

        for (Stakato stakato : STAKATOS) {
            quest.kill(stakato.npcId())
                    .atAnyStep()
                    .byRandomMemberWithKillerLots(stakato.lotsOfTheKiller())
                    .run(kill -> collect(kill, stakato.chance()));
        }
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), BLADE_STAKATO_FANG, 1, NO_LIMIT, chance);
    }

    private void reward(QuestTalk talk) {
        final long count = items.count(talk.player(), BLADE_STAKATO_FANG);
        if (count == 0) {
            talk.open("30926-07.html");
            return;
        }

        items.rewardAdena(talk.player(), (count * 250) + (count >= 10 ? 9450 : 2000));
        items.takeAll(talk.player(), BLADE_STAKATO_FANG);
        talk.open("30926-04.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("30926-05.html");
    }
}
