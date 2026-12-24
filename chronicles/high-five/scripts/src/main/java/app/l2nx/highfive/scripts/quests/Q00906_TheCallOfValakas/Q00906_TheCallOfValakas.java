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
package app.l2nx.highfive.scripts.quests.Q00906_TheCallOfValakas;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * The Call of Valakas (906)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00906_TheCallOfValakas implements Script {
    // NPC
    private static final int KLEIN = 31540;

    // Monster
    private static final int LAVASAURUS_ALPHA = 29029;

    // Items
    private static final int LAVASAURUS_ALPHA_FRAGMENT = 21993;
    private static final int SCROLL_VALAKAS_CALL = 21895;
    private static final int VACUALITE_FLOATING_STONE = 7267;

    // Misc
    private static final int MIN_LEVEL = 83;

    private static final int KILL_THE_ALPHA = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 906).items(LAVASAURUS_ALPHA_FRAGMENT);

        quest.start(KLEIN)
                .daily("31540-02.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31540-03.html")
                .requires(player -> items.has(player, VACUALITE_FLOATING_STONE), "31540-04.html")
                .offer("31540-01.htm")
                .pages("31540-05.htm")
                .accept("31540-06.html");
        quest.talk(KLEIN).atStep(KILL_THE_ALPHA).open("31540-07.html");
        quest.talk(KLEIN).atStep(RETURN).run(this::reward);

        quest.kill(LAVASAURUS_ALPHA).atStep(KILL_THE_ALPHA).byEveryMember().run(this::giveAFragment);
    }

    private void giveAFragment(QuestKill kill) {
        items.giveQuestItem(kill.player(), LAVASAURUS_ALPHA_FRAGMENT, 1);
        kill.progress().advanceTo(RETURN);
    }

    private void reward(QuestTalk talk) {
        items.giveQuestItem(talk.player(), SCROLL_VALAKAS_CALL, 1);
        talk.progress().finish();
        talk.open("31540-08.html");
    }
}
