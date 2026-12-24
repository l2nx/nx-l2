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
package app.l2nx.highfive.scripts.quests.Q00649_ALooterAndARailroadMan;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * A Looter And A Railroad Man (649)
 * @author netvirus
 */
@RequiredArgsConstructor
public final class Q00649_ALooterAndARailroadMan implements Script {
    // NPC
    private static final int RAILMAN_OBI = 32052;

    // Item
    private static final int THIEF_GUILD_MARK = 8099;

    // Misc
    private static final int MIN_LEVEL = 30;
    private static final int REQUIRED_ITEM_COUNT = 200;
    private static final int ADENA_REWARD = 21698;

    // Monsters
    private static final Map<Integer, Double> CHANCES = Map.of(
            22017, 0.529, // Bandit Sweeper
            22018, 0.452, // Bandit Hound
            22019, 0.606, // Bandit Watchman
            22021, 0.615, // Bandit Undertaker
            22022, 0.721, // Bandit Assassin
            22023, 0.827, // Bandit Warrior
            22024, 0.779, // Bandit Inspector
            22026, 1.0); // Bandit Captain

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 649).items(THIEF_GUILD_MARK);

        quest.start(RAILMAN_OBI)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32052-02.htm")
                .offer("32052-01.htm")
                .accept("32052-03.htm");
        quest.talk(RAILMAN_OBI).atAnyStep().run(this::talkToObi);
        quest.link(RAILMAN_OBI, "32052-06.html").atStep(RETURN).run(this::reward);

        CHANCES.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byKiller().run(kill -> collect(kill, chance)));
    }

    private void talkToObi(QuestTalk talk) {
        final boolean enough = items.count(talk.player(), THIEF_GUILD_MARK) >= REQUIRED_ITEM_COUNT;
        talk.open(enough ? "32052-04.html" : "32052-05.html");
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), THIEF_GUILD_MARK, 1, REQUIRED_ITEM_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestClick click) {
        if (items.has(click.player(), THIEF_GUILD_MARK)) {
            items.rewardAdena(click.player(), ADENA_REWARD);
            click.progress().finishRepeatable();
            click.open("32052-06.html");
        }
    }
}
