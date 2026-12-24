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
package app.l2nx.highfive.scripts.quests.Q00379_FantasyWine;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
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
 * Fantasy Wine (379)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00379_FantasyWine implements Script {
    // NPC
    private static final int HARLAN = 30074;

    // Items
    private static final int LEAF_OF_EUCALYPTUS = 5893;
    private static final int STONE_OF_CHILL = 5894;
    private static final int OLD_WINE_15_YEAR = 5956;
    private static final int OLD_WINE_30_YEAR = 5957;
    private static final int OLD_WINE_60_YEAR = 5958;

    // Monsters
    private static final int ENKU_ORC_CHAMPION = 20291;
    private static final int ENKU_ORC_SHAMAN = 20292;

    // Misc
    private static final int MIN_LEVEL = 20;
    private static final int LEAVES = 80;
    private static final int STONES = 100;

    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 379).items(LEAF_OF_EUCALYPTUS, STONE_OF_CHILL);

        quest.start(HARLAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30074-06.html")
                .offer("30074-01.htm")
                .pages("30074-02.htm", "30074-03.htm", "30074-05.html")
                .accept("30074-04.htm");
        quest.talk(HARLAN).atAnyStep().run(this::report);
        quest.link(HARLAN, "30074-11.html").atAnyStep().run(this::brew);

        quest.kill(ENKU_ORC_CHAMPION).atAnyStep().byKiller().run(kill -> collect(kill, LEAF_OF_EUCALYPTUS, LEAVES));
        quest.kill(ENKU_ORC_SHAMAN).atAnyStep().byKiller().run(kill -> collect(kill, STONE_OF_CHILL, STONES));
    }

    private void collect(QuestKill kill, int item, int limit) {
        if (items.collect(kill.player(), kill.npc(), item, 1, limit)
                && hasLeaves(kill.player())
                && hasStones(kill.player())) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void report(QuestTalk talk) {
        final boolean leaves = hasLeaves(talk.player());
        final boolean stones = hasStones(talk.player());
        if (leaves) {
            talk.open(stones ? "30074-10.html" : "30074-08.html");
        } else {
            talk.open(stones ? "30074-09.html" : "30074-07.html");
        }
    }

    private void brew(QuestClick click) {
        if (!hasLeaves(click.player()) || !hasStones(click.player())) {
            return;
        }

        final int roll = ClockBridge.random().nextInt(10);
        final int wine;
        final String page;
        if (roll < 3) {
            wine = OLD_WINE_15_YEAR;
            page = "30074-11.html";
        } else if (roll < 9) {
            wine = OLD_WINE_30_YEAR;
            page = "30074-12.html";
        } else {
            wine = OLD_WINE_60_YEAR;
            page = "30074-13.html";
        }

        items.give(click.player(), wine, 1);
        click.progress().finishRepeatable();
        click.open(page);
    }

    private boolean hasLeaves(Player player) {
        return items.count(player, LEAF_OF_EUCALYPTUS) >= LEAVES;
    }

    private boolean hasStones(Player player) {
        return items.count(player, STONE_OF_CHILL) >= STONES;
    }
}
