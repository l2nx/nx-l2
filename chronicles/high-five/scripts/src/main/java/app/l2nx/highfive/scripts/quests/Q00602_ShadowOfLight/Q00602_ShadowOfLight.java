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
package app.l2nx.highfive.scripts.quests.Q00602_ShadowOfLight;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Shadow of Light (602)<br>
 * Original Jython script by disKret.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00602_ShadowOfLight implements Script {
    // NPC
    private static final int EYE_OF_ARGOS = 31683;

    // Item
    private static final int EYE_OF_DARKNESS = 7189;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_AN_EYE = Map.of(
            21299, 0.56,
            21304, 0.8);

    // Misc
    private static final int MIN_LEVEL = 68;
    private static final int EYES = 100;
    private static final int PARTS = 3;

    private static final List<Reward> REWARDS = List.of(
            Reward.builder().part(6699).adena(40000).exp(120000).sp(20000).build(),
            Reward.builder().part(6698).adena(60000).exp(110000).sp(15000).build(),
            Reward.builder().part(6700).adena(40000).exp(150000).sp(10000).build(),
            Reward.builder().adena(100000).exp(140000).sp(11250).build());

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    /** @param part of a piece of jewellery, {@code null} for a reward without one */
    @Builder(toBuilder = true)
    private record Reward(Integer part, long adena, long exp, int sp) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 602).items(EYE_OF_DARKNESS);

        quest.start(EYE_OF_ARGOS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31683-00.htm")
                .offer("31683-01.htm")
                .accept("31683-02.htm");
        quest.talk(EYE_OF_ARGOS).atStep(COLLECT).open("31683-03.html");
        quest.talk(EYE_OF_ARGOS).atStep(RETURN).open("31683-04.html");
        quest.link(EYE_OF_ARGOS, "31683-05.html").atAnyStep().run(this::reward);

        CHANCES_OF_AN_EYE.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), EYE_OF_DARKNESS, 1, EYES, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), EYE_OF_DARKNESS) < EYES) {
            click.open("31683-06.html");
            return;
        }

        final Reward reward = REWARDS.get(ClockBridge.random().nextInt(REWARDS.size()));
        if (reward.part() != null) {
            items.give(click.player(), reward.part(), PARTS);
        }
        items.rewardAdena(click.player(), reward.adena());
        quests.rewardExperience(click.player(), reward.exp(), reward.sp());
        click.progress().finishRepeatable();
        click.open("31683-05.html");
    }
}
