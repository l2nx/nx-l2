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
package app.l2nx.highfive.scripts.quests.Q00271_ProofOfValor;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Proof of Valor (271)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00271_ProofOfValor implements Script {
    // NPC
    private static final int RUKAIN = 30577;

    // Monster
    private static final int KASHA_WOLF = 20475;

    // Item
    private static final int KASHA_WOLF_FANG = 1473;

    // Rewards
    private static final int HEALING_POTION = 1061;
    private static final int NECKLACE_OF_COURAGE = 1506;
    private static final int NECKLACE_OF_VALOR = 1507;

    // Misc
    private static final int MIN_LEVEL = 4;
    private static final int REQUIRED_ITEM_COUNT = 50;
    private static final int PERCENT_OF_TWO_FANGS = 25;
    private static final int PERCENT_OF_VALOR = 14;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 271).items(KASHA_WOLF_FANG);

        quest.start(RUKAIN)
                .requires(player -> player.getRace() == Race.ORC, "30577-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30577-02.htm")
                .offer(player -> hasANecklace(player) ? "30577-07.htm" : "30577-03.htm")
                .accept("30577-04.htm", this::sendToHunt);
        quest.talk(RUKAIN).atStep(COLLECT).open("30577-05.html");
        quest.talk(RUKAIN).atStep(RETURN).run(this::reward);

        quest.kill(KASHA_WOLF).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void sendToHunt(QuestClick click) {
        click.open(hasANecklace(click.player()) ? "30577-08.html" : "30577-04.htm");
    }

    private void collect(QuestKill kill) {
        final int fangs = ClockBridge.random().nextInt(100) < PERCENT_OF_TWO_FANGS ? 2 : 1;
        if (items.collect(kill.player(), kill.npc(), KASHA_WOLF_FANG, fangs, REQUIRED_ITEM_COUNT)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), KASHA_WOLF_FANG) < REQUIRED_ITEM_COUNT) {
            talk.openNothingHere();
            return;
        }

        if (ClockBridge.random().nextInt(100) < PERCENT_OF_VALOR) {
            items.reward(talk.player(), NECKLACE_OF_VALOR, 1);
            items.give(talk.player(), HEALING_POTION, 10);
        } else {
            items.reward(talk.player(), NECKLACE_OF_COURAGE, 1);
        }

        talk.progress().finishRepeatable();
        talk.open("30577-06.html");
    }

    private boolean hasANecklace(Player player) {
        return items.has(player, NECKLACE_OF_VALOR) || items.has(player, NECKLACE_OF_COURAGE);
    }
}
