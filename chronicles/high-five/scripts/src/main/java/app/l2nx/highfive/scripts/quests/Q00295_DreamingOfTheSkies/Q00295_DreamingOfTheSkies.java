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
package app.l2nx.highfive.scripts.quests.Q00295_DreamingOfTheSkies;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Dreaming of the Skies (295)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00295_DreamingOfTheSkies implements Script {
    // NPC
    private static final int ARIN = 30536;

    // Monster
    private static final int MAGICAL_WEAVER = 20153;

    // Item
    private static final int FLOATING_STONE = 1492;

    // Reward
    private static final int RING_OF_FIREFLY = 1509;

    // Misc
    private static final int MIN_LEVEL = 11;
    private static final int REQUIRED_STONES = 50;
    private static final int PERCENT_OF_TWO_STONES = 26;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 295).items(FLOATING_STONE);

        quest.start(ARIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30536-01.htm")
                .offer("30536-02.htm")
                .accept("30536-03.htm");
        quest.talk(ARIN).atStep(COLLECT).open("30536-04.html");
        quest.talk(ARIN).atStep(RETURN).run(this::reward);

        quest.kill(MAGICAL_WEAVER).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        final int stones = ClockBridge.random().nextInt(100) < PERCENT_OF_TWO_STONES ? 2 : 1;
        if (items.collect(kill.player(), kill.npc(), FLOATING_STONE, stones, REQUIRED_STONES)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        final boolean hasTheRing = items.has(talk.player(), RING_OF_FIREFLY);
        if (hasTheRing) {
            items.rewardAdena(talk.player(), 2400);
        } else {
            items.give(talk.player(), RING_OF_FIREFLY, 1);
        }

        talk.progress().finishRepeatable();
        talk.open(hasTheRing ? "30536-06.html" : "30536-05.html");
    }
}
