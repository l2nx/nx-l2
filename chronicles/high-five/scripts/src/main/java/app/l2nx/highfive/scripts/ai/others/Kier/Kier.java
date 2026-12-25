/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.others.Kier;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.quests.Q00115_TheOtherSideOfTruth.Q00115_TheOtherSideOfTruth;
import app.l2nx.highfive.scripts.quests.Q10283_RequestOfIceMerchant.Q10283_RequestOfIceMerchant;

/**
 * Kier greets a player by how far they are in the story of the other side of truth and of the ice merchant.
 *
 * @author Adry_85
 */
public final class Kier implements Script {
    private static final int KIER = 32022;

    // Steps of Q10283
    private static final int SEARCH_FOR_THE_SWORD = 2;
    private static final int SUDDEN_ENCOUNTER = 3;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(KIER).firstTalk(this::welcome);
    }

    private void welcome(Talk talk) {
        talk.open(pageFor(talk.player()));
    }

    private static String pageFor(Player player) {
        final QuestState merchant = player.getQuestState(Q10283_RequestOfIceMerchant.class.getSimpleName());
        if ((merchant != null) && (merchant.isCond(SEARCH_FOR_THE_SWORD) || merchant.isCond(SUDDEN_ENCOUNTER))) {
            return "32022-03.html";
        }
        if ((merchant != null) && merchant.isCompleted()) {
            return "32022-04.html";
        }
        final QuestState truth = player.getQuestState(Q00115_TheOtherSideOfTruth.class.getSimpleName());
        return (truth == null) || truth.isCompleted() ? "32022-02.html" : "32022-01.html";
    }
}
