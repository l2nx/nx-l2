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
package app.l2nx.highfive.scripts.quests.Q00317_CatchTheWind;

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
 * Catch The Wind (317)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00317_CatchTheWind implements Script {
    // NPC
    private static final int RIZRAELL = 30361;

    // Item
    private static final int WIND_SHARD = 1078;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int NO_LIMIT = 0;
    private static final double DROP_CHANCE = 0.5;
    private static final long PRICE_OF_A_SHARD = 40;
    private static final long SHARDS_FOR_THE_BONUS = 10;
    private static final long BONUS = 2988;

    // Monsters
    private static final int LIREIN = 20036;
    private static final int LIREIN_ELDER = 20044;

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 317).items(WIND_SHARD);

        quest.start(RIZRAELL)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30361-02.htm")
                .offer("30361-03.htm")
                .accept("30361-04.htm");
        quest.talk(RIZRAELL).atStep(COLLECT).run(this::greet);
        quest.link(RIZRAELL, "30361-08.html").atStep(COLLECT).run(this::sellAndLeave);
        quest.link(RIZRAELL, "30361-09.html").atStep(COLLECT).run(this::sellAndStay);

        quest.kill(LIREIN, LIREIN_ELDER).atStep(COLLECT).byRandomMember().run(this::collect);
    }

    private void greet(QuestTalk talk) {
        talk.open(items.has(talk.player(), WIND_SHARD) ? "30361-07.html" : "30361-05.html");
    }

    private void sellAndLeave(QuestClick click) {
        sell(click);
        click.progress().finishRepeatable();
        click.open("30361-08.html");
    }

    private void sellAndStay(QuestClick click) {
        sell(click);
        click.open("30361-09.html");
    }

    private void sell(QuestClick click) {
        final long shards = items.count(click.player(), WIND_SHARD);
        if (shards > 0) {
            final long bonus = shards >= SHARDS_FOR_THE_BONUS ? BONUS : 0;
            items.rewardAdena(click.player(), (shards * PRICE_OF_A_SHARD) + bonus);
            items.takeAll(click.player(), WIND_SHARD);
        }
    }

    private void collect(QuestKill kill) {
        items.collect(kill.player(), kill.npc(), WIND_SHARD, 1, NO_LIMIT, DROP_CHANCE);
    }
}
