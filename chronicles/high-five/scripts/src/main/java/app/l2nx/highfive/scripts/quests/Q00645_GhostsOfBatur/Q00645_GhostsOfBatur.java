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
package app.l2nx.highfive.scripts.quests.Q00645_GhostsOfBatur;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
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
 * Ghosts of Batur (645)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00645_GhostsOfBatur implements Script {
    // NPCs
    private static final int KARUDA = 32017;
    /** Settles the quests of hunting grounds that have changed, for who still has one. */
    private static final int NEWS_INFORMER = 32648;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_AN_ITEM = Map.of(
            22703, 0.516, // Contaminated Morek Warrior
            22704, 0.664, // Contaminated Batur Warrior
            22705, 0.686); // Contaminated Batur Commander

    // Items
    private static final int CURSED_GRAVE_GOODS = 8089; // Old item
    private static final int CURSED_BURIAL_ITEMS = 14861; // New item

    // Misc
    private static final int MIN_LEVEL = 80;
    private static final int BURIAL_ITEMS = 500;
    private static final int OLD_GOODS_STILL_PAID = 180;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 645).items(CURSED_GRAVE_GOODS);

        quest.start(KARUDA)
                .requires(Q00645_GhostsOfBatur::isStrongEnough, "32017-02.html")
                .offer("32017-01.htm")
                .accept("32017-03.htm");
        for (int npc : new int[] {KARUDA, NEWS_INFORMER}) {
            quest.talk(npc).atAnyStep().run(this::showProgress);
            quest.link(npc, "32017-06.html").atAnyStep().run(click -> {
                if (isStrongEnough(click.player())) {
                    click.open("32017-06.html");
                }
            });
            quest.link(npc, "32017-08.html").atAnyStep().run(this::continueHunting);
            quest.link(npc, "32017-09.html").atAnyStep().run(this::quit);
        }

        CHANCES_OF_AN_ITEM.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void continueHunting(QuestClick click) {
        if (!isStrongEnough(click.player())) {
            return;
        }

        // The items are paid out by an exchange of the NPC, which knows nothing of the quest.
        if (click.progress().isAtStep(RETURN) && (items.count(click.player(), CURSED_BURIAL_ITEMS) < BURIAL_ITEMS)) {
            click.progress().advanceQuietlyTo(COLLECT);
        }
        click.open("32017-08.html");
    }

    private void showProgress(QuestTalk talk) {
        final long oldGoods = items.count(talk.player(), CURSED_GRAVE_GOODS);
        if ((oldGoods > 0) && (oldGoods < OLD_GOODS_STILL_PAID)) {
            items.give(talk.player(), Inventory.ADENA_ID, 56000 + (oldGoods * 64));
            quests.rewardExperience(talk.player(), 138000, 7997);
            talk.progress().finishRepeatable();
            talk.open("32017-07.html");
            return;
        }

        talk.open(items.has(talk.player(), CURSED_BURIAL_ITEMS) ? "32017-04.html" : "32017-05.html");
    }

    private void quit(QuestClick click) {
        if (isStrongEnough(click.player())) {
            click.progress().finishRepeatable();
            click.open("32017-09.html");
        }
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), CURSED_BURIAL_ITEMS, 1, BURIAL_ITEMS, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private static boolean isStrongEnough(Player player) {
        return player.getLevel() >= MIN_LEVEL;
    }
}
