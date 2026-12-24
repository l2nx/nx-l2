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
package app.l2nx.highfive.scripts.quests.Q00903_TheCallOfAntharas;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * The Call of Antharas (903)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00903_TheCallOfAntharas implements Script {
    // NPC
    private static final int THEODRIC = 30755;

    // Monsters
    private static final int BEHEMOTH_DRAGON = 29069;
    private static final int TARASK_DRAGON = 29190;

    // Items
    private static final int TARASK_DRAGONS_LEATHER_FRAGMENT = 21991;
    private static final int BEHEMOTH_DRAGON_LEATHER = 21992;
    private static final int SCROLL_ANTHARAS_CALL = 21897;
    private static final int PORTAL_STONE = 3865;

    // Misc
    private static final int MIN_LEVEL = 83;

    private static final int ANTHARAS_MINIONS = 1;
    private static final int NO_MORE_MINIONS = 2;

    private static final QuestCounter BEHEMOTH_IS_DEAD = QuestCounter.named("behemothIsDead");
    private static final QuestCounter TARASK_IS_DEAD = QuestCounter.named("taraskIsDead");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 903).items(TARASK_DRAGONS_LEATHER_FRAGMENT, BEHEMOTH_DRAGON_LEATHER);

        quest.start(THEODRIC)
                .daily("30755-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30755-03.html")
                .requires(player -> items.has(player, PORTAL_STONE), "30755-04.html")
                .offer("30755-01.htm")
                .pages("30755-05.htm")
                .accept("30755-06.html");
        quest.talk(THEODRIC).atStep(ANTHARAS_MINIONS).open("30755-07.html");
        quest.talk(THEODRIC).atStep(NO_MORE_MINIONS).run(this::reward);

        quest.kill(BEHEMOTH_DRAGON)
                .atStep(ANTHARAS_MINIONS)
                .byEveryMember()
                .run(kill -> takeLeather(kill, BEHEMOTH_DRAGON_LEATHER, BEHEMOTH_IS_DEAD));
        quest.kill(TARASK_DRAGON)
                .atStep(ANTHARAS_MINIONS)
                .byEveryMember()
                .run(kill -> takeLeather(kill, TARASK_DRAGONS_LEATHER_FRAGMENT, TARASK_IS_DEAD));
    }

    private void takeLeather(QuestKill kill, int leather, QuestCounter dragonIsDead) {
        if (kill.progress().get(dragonIsDead) > 0) {
            return;
        }

        kill.progress().set(dragonIsDead, 1);
        items.giveQuestItem(kill.player(), leather, 1);
        if ((kill.progress().get(BEHEMOTH_IS_DEAD) > 0) && (kill.progress().get(TARASK_IS_DEAD) > 0)) {
            kill.progress().advanceTo(NO_MORE_MINIONS);
        }
    }

    private void reward(QuestTalk talk) {
        items.giveQuestItem(talk.player(), SCROLL_ANTHARAS_CALL, 1);
        talk.progress().finish();
        talk.open("30755-08.html");
    }
}
