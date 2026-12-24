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
package app.l2nx.highfive.scripts.quests.Q00291_RevengeOfTheRedbonnet;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Revenge of the Redbonnet (291).
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00291_RevengeOfTheRedbonnet implements Script {
    // NPC
    private static final int MARYSE_REDBONNET = 30553;

    // Item
    private static final int BLACK_WOLF_PELT = 1482;

    // Monster
    private static final int BLACK_WOLF = 20317;

    // Rewards
    private static final int SCROLL_OF_ESCAPE = 736;
    private static final int GRANDMAS_PEARL = 1502;
    private static final int GRANDMAS_MIRROR = 1503;
    private static final int GRANDMAS_NECKLACE = 1504;
    private static final int GRANDMAS_HAIRPIN = 1505;

    // Misc
    private static final int MIN_LEVEL = 4;
    private static final int REQUIRED_PELTS = 40;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 291).items(BLACK_WOLF_PELT);

        quest.start(MARYSE_REDBONNET)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30553-01.htm")
                .offer("30553-02.htm")
                .accept("30553-03.htm");
        quest.talk(MARYSE_REDBONNET).atStep(COLLECT).open("30553-04.html");
        quest.talk(MARYSE_REDBONNET).atStep(RETURN).run(this::reward);

        quest.kill(BLACK_WOLF).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), BLACK_WOLF_PELT, 1, REQUIRED_PELTS)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        if (!items.take(talk.player(), BLACK_WOLF_PELT, REQUIRED_PELTS)) {
            talk.open("30553-04.html");
            return;
        }

        giveAnArticleOfGrandma(talk.player());
        talk.progress().finishRepeatable();
        talk.open("30553-05.html");
    }

    private void giveAnArticleOfGrandma(Player player) {
        final int drawn = ClockBridge.random().nextInt(100);
        if (drawn < 3) {
            items.give(player, GRANDMAS_PEARL, 1);
        } else if (drawn < 21) {
            items.give(player, GRANDMAS_MIRROR, 1);
        } else if (drawn < 46) {
            items.give(player, GRANDMAS_NECKLACE, 1);
        } else {
            items.give(player, GRANDMAS_HAIRPIN, 1);
            items.give(player, SCROLL_OF_ESCAPE, 1);
        }
    }
}
