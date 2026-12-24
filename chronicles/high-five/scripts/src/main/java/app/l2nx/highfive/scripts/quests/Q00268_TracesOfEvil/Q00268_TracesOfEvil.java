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
package app.l2nx.highfive.scripts.quests.Q00268_TracesOfEvil;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Traces of Evil (268)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00268_TracesOfEvil implements Script {
    // NPC
    private static final int KUNAI = 30559;

    // Item
    private static final int CONTAMINATED_KASHA_SPIDER_VENOM = 10869;

    // Monsters
    private static final int[] MONSTERS = {
        20474, // Kasha Spider
        20476, // Kasha Fang Spider
        20478, // Kasha Blade Spider
    };

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int REQUIRED_VENOM = 30;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 268).items(CONTAMINATED_KASHA_SPIDER_VENOM);

        quest.start(KUNAI)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30559-01.htm")
                .offer("30559-02.htm")
                .accept("30559-03.htm");
        quest.talk(KUNAI).atStep(COLLECT).run(this::remind);
        quest.talk(KUNAI).atStep(RETURN).run(this::reward);

        quest.kill(MONSTERS).atStep(COLLECT).byKiller().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), CONTAMINATED_KASHA_SPIDER_VENOM, 1, REQUIRED_VENOM)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void remind(QuestTalk talk) {
        talk.open(items.has(talk.player(), CONTAMINATED_KASHA_SPIDER_VENOM) ? "30559-05.html" : "30559-04.html");
    }

    private void reward(QuestTalk talk) {
        if (items.count(talk.player(), CONTAMINATED_KASHA_SPIDER_VENOM) < REQUIRED_VENOM) {
            talk.openNothingHere();
            return;
        }

        items.rewardAdena(talk.player(), 2474);
        quests.rewardExperience(talk.player(), 8738, 409);
        talk.progress().finishRepeatable();
        talk.open("30559-06.html");
    }
}
