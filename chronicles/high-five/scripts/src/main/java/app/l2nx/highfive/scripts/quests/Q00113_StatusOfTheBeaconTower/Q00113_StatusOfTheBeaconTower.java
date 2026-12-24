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
package app.l2nx.highfive.scripts.quests.Q00113_StatusOfTheBeaconTower;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Status of the Beacon Tower (113)<br>
 * Original Jython script by Kerberos.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00113_StatusOfTheBeaconTower implements Script {
    // NPCs
    private static final int MOIRA = 31979;
    private static final int TORRANT = 32016;

    // Items
    private static final int FLAME_BOX = 14860;
    private static final int FIRE_BOX = 8086;

    // Misc
    private static final int MIN_LEVEL = 80;

    private static final int GO_TO_THE_BEACON_TOWER = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 113).items(FIRE_BOX, FLAME_BOX);

        quest.start(MOIRA)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31979-00.htm")
                .offer("31979-01.htm")
                .accept("31979-02.htm", this::handOverTheBox);
        quest.talk(MOIRA).atStep(GO_TO_THE_BEACON_TOWER).open("31979-03.html");

        quest.talk(TORRANT).atStep(GO_TO_THE_BEACON_TOWER).open("32016-01.html");
        quest.link(TORRANT, "32016-02.html").atStep(GO_TO_THE_BEACON_TOWER).run(this::reward);
    }

    private void handOverTheBox(QuestClick click) {
        items.give(click.player(), FLAME_BOX, 1);
        click.open("31979-02.htm");
    }

    private void reward(QuestClick click) {
        // The box of an earlier chronicle, which pays less.
        if (items.has(click.player(), FIRE_BOX)) {
            items.rewardAdena(click.player(), 21578);
            quests.rewardExperience(click.player(), 76665, 5333);
        } else {
            items.rewardAdena(click.player(), 154800);
            quests.rewardExperience(click.player(), 619300, 44200);
        }

        click.progress().finish();
        click.open("32016-02.html");
    }
}
