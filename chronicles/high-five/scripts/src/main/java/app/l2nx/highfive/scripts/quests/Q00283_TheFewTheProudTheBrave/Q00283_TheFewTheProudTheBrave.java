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
package app.l2nx.highfive.scripts.quests.Q00283_TheFewTheProudTheBrave;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import lombok.RequiredArgsConstructor;

/**
 * The Few, The Proud, The Brave (283)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00283_TheFewTheProudTheBrave implements Script {
    // NPC
    private static final int PERWAN = 32133;

    // Item
    private static final int CRIMSON_SPIDER_CLAW = 9747;

    // Monster
    private static final int CRIMSON_SPIDER = 22244;

    // Misc
    private static final int CLAW_PRICE = 45;
    private static final int BONUS = 2187;
    private static final int MIN_LEVEL = 15;
    private static final int NO_LIMIT = 0;
    private static final double CLAW_CHANCE = 0.6;
    private static final int GUIDE_ERRAND = 10_000_000;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 283).items(CRIMSON_SPIDER_CLAW);

        quest.start(PERWAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32133-02.htm")
                .offer("32133-01.htm")
                .accept("32133-03.htm");
        quest.talk(PERWAN)
                .atStep(HUNT)
                .run(talk ->
                        talk.open(items.has(talk.player(), CRIMSON_SPIDER_CLAW) ? "32133-04.html" : "32133-05.html"));
        quest.link(PERWAN, "32133-08.html").atStep(HUNT).run(this::payForTheClaws);
        quest.link(PERWAN, "32133-06.html").atStep(HUNT).open();
        quest.link(PERWAN, "32133-09.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("32133-09.html");
        });

        quest.kill(CRIMSON_SPIDER).atStep(HUNT).byRandomMember().run(this::findAClaw);
    }

    private void findAClaw(QuestKill kill) {
        items.collect(kill.player(), kill.npc(), CRIMSON_SPIDER_CLAW, 1, NO_LIMIT, CLAW_CHANCE);
    }

    private void payForTheClaws(QuestClick click) {
        final Player player = click.player();
        final long claws = items.count(player, CRIMSON_SPIDER_CLAW);
        if (claws == 0) {
            click.open("32133-07.html");
            return;
        }

        items.takeAll(player, CRIMSON_SPIDER_CLAW);
        items.rewardAdena(player, (claws * CLAW_PRICE) + (claws >= 10 ? BONUS : 0));
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        click.open("32133-08.html");
    }
}
