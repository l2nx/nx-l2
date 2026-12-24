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
package app.l2nx.highfive.scripts.quests.Q00182_NewRecruits;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * New Recruits (182)
 * @author Gnacik
 * @version 2010-10-15 Based on official server Naia
 */
@RequiredArgsConstructor
public final class Q00182_NewRecruits implements Script {
    // NPCs
    private static final int KEKROPUS = 32138;
    private static final int MENACING_MACHINE = 32258;

    // Rewards
    private static final int EARRINGS = 847;
    private static final int RINGS = 890;

    // Misc
    private static final int MIN_LEVEL = 17;
    private static final int MAX_LEVEL = 21;

    private static final int GO_TO_N = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 182);

        quest.start(KEKROPUS)
                .requires(player -> player.getRace() != Race.KAMAEL, "32138-00.html")
                .requires(this::canHelp, "32138-00b.html")
                .offer("32138-01.htm")
                .pages("32138-02.htm")
                .accept("32138-03.html");
        quest.talk(KEKROPUS).atStep(GO_TO_N).open("32138-04.html");

        quest.talk(MENACING_MACHINE).atStep(GO_TO_N).open("32258-01.html");
        quest.link(MENACING_MACHINE, "32258-02.html", "32258-03.html")
                .atStep(GO_TO_N)
                .open();
        quest.link(MENACING_MACHINE, "32258-04.html")
                .atStep(GO_TO_N)
                .run(click -> reward(click, EARRINGS, "32258-04.html"));
        quest.link(MENACING_MACHINE, "32258-05.html")
                .atStep(GO_TO_N)
                .run(click -> reward(click, RINGS, "32258-05.html"));
    }

    private boolean canHelp(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && (player.getLevel() <= MAX_LEVEL)
                && (player.getPlayerClass().level() == 0);
    }

    private void reward(QuestClick click, int jewel, String page) {
        items.give(click.player(), jewel, 2);
        click.progress().finish();
        click.open(page);
    }
}
