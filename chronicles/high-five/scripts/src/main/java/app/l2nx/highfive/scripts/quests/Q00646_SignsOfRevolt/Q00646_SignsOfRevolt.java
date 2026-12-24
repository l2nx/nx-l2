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
package app.l2nx.highfive.scripts.quests.Q00646_SignsOfRevolt;

import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Signs of Revolt (646)<br>
 * NOTE: This quest is no longer available since Gracia Epilogue
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00646_SignsOfRevolt implements Script {
    private static final int TORRANT = 32016;
    private static final int NEWS_INFORMER = 32648;

    private static final int MIN_LEVEL = 80;

    private final Quests quests;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 646);
        for (int npc : new int[] {TORRANT, NEWS_INFORMER}) {
            quest.start(npc)
                    .requires(player -> player.getLevel() >= MIN_LEVEL, "32016-02.html")
                    .closed("32016-01.html");
        }
    }
}
