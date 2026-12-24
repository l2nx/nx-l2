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
package app.l2nx.highfive.scripts.quests.Q00382_KailsMagicCoin;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Kail's Magic Coin (382)
 * @author Sdw, jurchiks
 */
@RequiredArgsConstructor
public final class Q00382_KailsMagicCoin implements Script {
    // NPC
    private static final int VERGARA = 30687;

    // Monsters
    private static final int FALLEN_ORC = 21017;
    private static final int FALLEN_ORC_ARCHER = 21019;
    private static final int FALLEN_ORC_SHAMAN = 21020;
    private static final int FALLEN_ORC_CAPTAIN = 21022;

    // Items
    private static final int ROYAL_MEMBERSHIP = 5898;
    private static final int KAILS_SILVER_BASILISK = 5961;
    private static final int KAILS_GOLD_GOLEM = 5962;
    private static final int KAILS_BLOOD_DRAGON = 5963;

    // Drops
    private static final double CAPTAIN_CHANCE = 0.069;
    private static final int KINDS_OF_COINS = 3;
    private static final Map<Integer, Coin> COINS = Map.of(
            FALLEN_ORC, new Coin(KAILS_SILVER_BASILISK, 0.073),
            FALLEN_ORC_ARCHER, new Coin(KAILS_GOLD_GOLEM, 0.075),
            FALLEN_ORC_SHAMAN, new Coin(KAILS_BLOOD_DRAGON, 0.073));

    // Misc
    private static final int MIN_LEVEL = 55;
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;

    @Builder(toBuilder = true)
    private record Coin(int itemId, double chance) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 382);

        quest.start(VERGARA)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL) && items.has(player, ROYAL_MEMBERSHIP),
                        "30687-01.htm")
                .offer("30687-02.htm")
                .accept("30687-03.htm");
        quest.talk(VERGARA).atAnyStep().open("30687-04.htm");
        quest.link(VERGARA, "30687-04.htm", "30687-05.htm", "30687-06.htm")
                .atAnyStep()
                .open();

        COINS.forEach((monster, coin) ->
                quest.kill(monster).atAnyStep().byKiller().run(kill -> collect(kill, coin.itemId(), coin.chance())));
        quest.kill(FALLEN_ORC_CAPTAIN).atAnyStep().byKiller().run(this::collectAnyCoin);
    }

    private void collectAnyCoin(QuestKill kill) {
        // The three kinds of coins have consecutive ids.
        collect(kill, KAILS_SILVER_BASILISK + ClockBridge.random().nextInt(KINDS_OF_COINS), CAPTAIN_CHANCE);
    }

    private void collect(QuestKill kill, int coin, double chance) {
        if (items.has(kill.player(), ROYAL_MEMBERSHIP)) {
            items.collect(kill.player(), kill.npc(), coin, 1, NO_LIMIT, chance);
        }
    }
}
