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
package app.l2nx.highfive.scripts.quests.Q00259_RequestFromTheFarmOwner;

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
 * Request from the Farm Owner (259)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00259_RequestFromTheFarmOwner implements Script {
    // Npcs
    private static final int EDMOND = 30497;
    private static final int MARIUS = 30405;

    // Monsters
    private static final int GIANT_SPIDER = 20103;
    private static final int TALON_SPIDER = 20106;
    private static final int BLADE_SPIDER = 20108;

    // Items
    private static final int SPIDER_SKIN = 1495;
    private static final int GREATER_HEALING_POTION = 1061;
    private static final int WOODEN_ARROW = 17;
    private static final int SOULSHOT = 1835;
    private static final int SPIRITSHOT = 2509;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int SKIN_COUNT = 10;
    private static final int SKIN_REWARD = 25;
    private static final int SKIN_BONUS = 250;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 259).items(SPIDER_SKIN);

        quest.start(EDMOND)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30497-01.html")
                .offer("30497-02.htm")
                .accept("30497-03.html");
        quest.talk(EDMOND).atStep(HUNT).run(this::pay);
        quest.link(EDMOND, "30497-06.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("30497-06.html");
        });
        quest.link(EDMOND, "30497-07.html").atStep(HUNT).open();

        quest.talk(MARIUS)
                .atStep(HUNT)
                .run(talk -> talk.open(hasEnough(talk.player()) ? "30405-02.html" : "30405-01.html"));
        quest.link(MARIUS, "30405-03.html", "30405-05b.html", "30405-05d.html")
                .atStep(HUNT)
                .open();
        quest.link(MARIUS, "30405-04.html")
                .atStep(HUNT)
                .run(click -> trade(click, GREATER_HEALING_POTION, 2, "30405-04.html"));
        quest.link(MARIUS, "30405-05.html").atStep(HUNT).run(click -> trade(click, WOODEN_ARROW, 50, "30405-05.html"));
        quest.link(MARIUS, "30405-05a.html").atStep(HUNT).run(click -> trade(click, SOULSHOT, 60, "30405-05a.html"));
        quest.link(MARIUS, "30405-05c.html").atStep(HUNT).run(click -> trade(click, SPIRITSHOT, 30, "30405-05c.html"));
        quest.link(MARIUS, "30405-06.html")
                .atStep(HUNT)
                .run(click -> click.open(hasEnough(click.player()) ? "30405-06.html" : "30405-07.html"));

        quest.kill(GIANT_SPIDER, TALON_SPIDER, BLADE_SPIDER)
                .atStep(HUNT)
                .byKiller()
                .run(this::skin);
    }

    private void skin(QuestKill kill) {
        items.collect(kill.player(), kill.npc(), SPIDER_SKIN, 1, NO_LIMIT);
    }

    private void pay(QuestTalk talk) {
        final long skins = items.count(talk.player(), SPIDER_SKIN);
        if (skins == 0) {
            talk.open("30497-04.html");
            return;
        }

        items.rewardAdena(talk.player(), (skins * SKIN_REWARD) + ((skins >= SKIN_COUNT) ? SKIN_BONUS : 0));
        items.takeAll(talk.player(), SPIDER_SKIN);
        talk.open("30497-05.html");
    }

    private void trade(QuestClick click, int item, int count, String page) {
        if (hasEnough(click.player())) {
            items.give(click.player(), item, count);
            items.take(click.player(), SPIDER_SKIN, SKIN_COUNT);
            click.open(page);
        }
    }

    private boolean hasEnough(Player player) {
        return items.count(player, SPIDER_SKIN) >= SKIN_COUNT;
    }
}
