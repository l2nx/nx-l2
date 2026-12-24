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
package app.l2nx.highfive.scripts.quests.Q00690_JudesRequest;

import app.l2nx.highfive.clock.ClockBridge;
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
 * Jude's Request (690)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00690_JudesRequest implements Script {
    // NPCs
    private static final int JUDE = 32356;
    private static final int LESSER_EVIL = 22398;
    private static final int GREATER_EVIL = 22399;

    // Items
    private static final int EVIL_WEAPON = 10327;
    private static final int[] GREAT_REWARDS = {10373, 10374, 10375, 10376, 10377, 10378, 10379, 10380, 10381};
    private static final int[] SMALL_REWARDS = {10397, 10398, 10399, 10400, 10401, 10402, 10403, 10404, 10405};

    // Misc
    private static final int MIN_LEVEL = 78;
    private static final int GREAT_PRICE = 200;
    private static final int SMALL_PRICE = 5;
    private static final double LESSER_CHANCE = 0.174;
    private static final double GREATER_CHANCE = 0.247;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        // The weapons are no quest items of the script: they stay with a player who aborts the quest.
        final QuestRegistration quest = quests.define(on, 690);

        quest.start(JUDE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32356-02.htm")
                .offer("32356-01.htm")
                .accept("32356-03.htm");
        quest.talk(JUDE).atStep(HUNT).run(this::greet);
        quest.link(JUDE, "32356-06.htm").atStep(HUNT).open();
        quest.link(JUDE, "32356-07.htm").atStep(HUNT).run(this::tradeForGreat);
        quest.link(JUDE, "32356-09.htm").atStep(HUNT).run(this::tradeForSmall);
        quest.link(JUDE, "32356-08.htm").atStep(HUNT).run(this::quit);

        quest.kill(LESSER_EVIL).atStep(HUNT).byRandomMember().run(kill -> collect(kill, LESSER_CHANCE));
        quest.kill(GREATER_EVIL).atStep(HUNT).byRandomMember().run(kill -> collect(kill, GREATER_CHANCE));
    }

    private void greet(QuestTalk talk) {
        final long weapons = items.count(talk.player(), EVIL_WEAPON);
        if (weapons >= GREAT_PRICE) {
            talk.open("32356-04.htm");
        } else {
            talk.open(weapons < SMALL_PRICE ? "32356-05a.htm" : "32356-05.htm");
        }
    }

    private void collect(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), EVIL_WEAPON, 1, NO_LIMIT, chance);
    }

    private void tradeForGreat(QuestClick click) {
        click.open(trade(click, GREAT_PRICE, GREAT_REWARDS) ? "32356-07.htm" : "32356-07a.htm");
    }

    private void tradeForSmall(QuestClick click) {
        click.open(trade(click, SMALL_PRICE, SMALL_REWARDS) ? "32356-09.htm" : "32356-09a.htm");
    }

    private boolean trade(QuestClick click, int price, int[] rewards) {
        if (items.count(click.player(), EVIL_WEAPON) < price) {
            return false;
        }

        items.give(click.player(), rewards[ClockBridge.random().nextInt(rewards.length)], 1);
        items.take(click.player(), EVIL_WEAPON, price);
        quests.playMilestone(click.player());
        return true;
    }

    private void quit(QuestClick click) {
        items.takeAll(click.player(), EVIL_WEAPON);
        click.progress().finishRepeatable();
        click.open("32356-08.htm");
    }
}
