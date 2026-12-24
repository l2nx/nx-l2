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
package app.l2nx.highfive.scripts.quests.Q00431_WeddingMarch;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Wedding March (431)<br>
 * Original Jython script by CubicVirtuoso.
 * @author eyjine
 */
@RequiredArgsConstructor
public final class Q00431_WeddingMarch implements Script {
    // NPC
    private static final int KANTABILON = 31042;

    // Monsters
    private static final int LIENRIK = 20786;
    private static final int LIENRIK_LAD = 20787;

    // Items
    private static final int SILVER_CRYSTAL = 7540;
    private static final int WEDDING_ECHO_CRYSTAL = 7062;

    // Misc
    private static final int MIN_LEVEL = 38;
    private static final int CRYSTAL_COUNT = 50;
    private static final double CHANCE = 0.5;
    private static final int ECHO_CRYSTALS = 25;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 431).items(SILVER_CRYSTAL);

        quest.start(KANTABILON)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31042-00.htm")
                .offer("31042-01.htm")
                .accept("31042-02.htm");
        quest.talk(KANTABILON).atStep(COLLECT).open("31042-03.html");
        quest.talk(KANTABILON).atStep(RETURN).open("31042-04.html");
        quest.link(KANTABILON, "31042-06.html").atAnyStep().run(this::reward);

        quest.kill(LIENRIK, LIENRIK_LAD).atStep(COLLECT).byRandomMember().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), SILVER_CRYSTAL, 1, CRYSTAL_COUNT, CHANCE)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), SILVER_CRYSTAL) < CRYSTAL_COUNT) {
            click.open("31042-05.html");
            return;
        }

        items.give(click.player(), WEDDING_ECHO_CRYSTAL, ECHO_CRYSTALS);
        click.progress().finishRepeatable();
        click.open("31042-06.html");
    }
}
