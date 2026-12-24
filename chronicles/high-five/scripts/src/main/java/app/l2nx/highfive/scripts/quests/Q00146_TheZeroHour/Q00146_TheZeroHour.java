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
package app.l2nx.highfive.scripts.quests.Q00146_TheZeroHour;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00109_InSearchOfTheNest.Q00109_InSearchOfTheNest;
import lombok.RequiredArgsConstructor;

/**
 * The Zero Hour (146)
 * @author Gnacik, malyelfik
 */
@RequiredArgsConstructor
public final class Q00146_TheZeroHour implements Script {
    // NPCs
    private static final int KAHMAN = 31554;
    private static final int QUEEN_SHYEED = 25671;

    // Item
    private static final int KAHMANS_SUPPLY_BOX = 14849;
    private static final int FANG = 14859;

    // Misc
    private static final int MIN_LEVEL = 81;
    private static final int CLIENT_TITLE = 640;

    private static final int KILL_THE_QUEEN = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 146, CLIENT_TITLE).items(FANG);

        quest.start(KAHMAN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31554-02.htm")
                .requires(
                        player -> quests.of(player, Q00109_InSearchOfTheNest.class)
                                .isCompleted(),
                        "31554-04.html")
                .offer("31554-01a.htm")
                .accept("31554-03.htm");
        quest.talk(KAHMAN).atStep(KILL_THE_QUEEN).open("31554-06.html");
        quest.talk(KAHMAN).atStep(RETURN).run(this::reward);
        quest.talkAfterwards(KAHMAN).open("31554-01b.htm");

        quest.kill(QUEEN_SHYEED)
                .atStep(KILL_THE_QUEEN)
                .byRandomMember(player -> !items.has(player, FANG))
                .run(kill -> {
                    items.give(kill.player(), FANG, 1);
                    kill.progress().advanceTo(RETURN);
                });
    }

    private void reward(QuestTalk talk) {
        items.give(talk.player(), KAHMANS_SUPPLY_BOX, 1);
        quests.rewardExperience(talk.player(), 154616, 12500);
        talk.progress().finish();
        talk.open("31554-05.html");
    }
}
