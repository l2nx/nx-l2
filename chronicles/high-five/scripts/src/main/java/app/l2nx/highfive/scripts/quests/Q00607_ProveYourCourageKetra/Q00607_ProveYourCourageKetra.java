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
package app.l2nx.highfive.scripts.quests.Q00607_ProveYourCourageKetra;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Prove Your Courage! (Ketra) (607)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00607_ProveYourCourageKetra implements Script {
    // NPC
    private static final int KADUN = 31370;

    // Monster
    private static final int SHADITH = 25309;

    // Items
    private static final int SHADITH_HEAD = 7235;
    private static final int VALOR_TOTEM = 7219;
    private static final int KETRA_ALLIANCE_THREE = 7213;

    // Misc
    private static final int MIN_LEVEL = 75;

    private static final int KILL_SHADITH = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 607).items(SHADITH_HEAD);

        quest.start(KADUN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31370-03.htm")
                .requires(player -> items.has(player, KETRA_ALLIANCE_THREE), "31370-02.htm")
                .offer("31370-01.htm")
                .accept("31370-04.htm");
        quest.talk(KADUN).atStep(KILL_SHADITH).open("31370-06.html");
        quest.talk(KADUN).atStep(RETURN).open("31370-05.html");
        quest.link(KADUN, "31370-07.html").atStep(RETURN).run(this::reward);

        quest.kill(SHADITH).atStep(KILL_SHADITH).byEveryMember().run(this::giveTheHead);
    }

    private void giveTheHead(QuestKill kill) {
        items.give(kill.player(), SHADITH_HEAD, 1);
        kill.progress().advanceTo(RETURN);
    }

    private void reward(QuestClick click) {
        if (items.has(click.player(), SHADITH_HEAD)) {
            items.give(click.player(), VALOR_TOTEM, 1);
            quests.rewardExperience(click.player(), 10000, 0);
            click.progress().finishRepeatable();
            click.open("31370-07.html");
        }
    }
}
