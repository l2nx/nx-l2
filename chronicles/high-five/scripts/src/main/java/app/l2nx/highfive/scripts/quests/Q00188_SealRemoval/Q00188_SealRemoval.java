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
package app.l2nx.highfive.scripts.quests.Q00188_SealRemoval;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.Q00184_ArtOfPersuasion;
import app.l2nx.highfive.scripts.quests.Q00185_NikolasCooperation.Q00185_NikolasCooperation;
import app.l2nx.highfive.scripts.quests.Q00186_ContractExecution.Q00186_ContractExecution;
import app.l2nx.highfive.scripts.quests.Q00187_NikolasHeart.NikolasReferral;
import app.l2nx.highfive.scripts.quests.Q00187_NikolasHeart.NikolasReferral.Referral;
import app.l2nx.highfive.scripts.quests.Q00187_NikolasHeart.Q00187_NikolasHeart;
import lombok.RequiredArgsConstructor;

/**
 * Seal Removal (188)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00188_SealRemoval implements Script {
    private static final int LORAINES_CERTIFICATE = 10362;

    private static final Referral REFERRAL = Referral.builder()
            .questId(188)
            .helper(30970) // Locksmith Dorothy
            .find(10369) // Broken Metal Pieces
            .adena(98583)
            .nikolasWaitingPage("30621-05.html")
            .build();

    private final NikolasReferral referral;
    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = referral.register(on, REFERRAL, this::mayBegin, _ -> {});
        quest.link(NikolasReferral.MAESTRO_NIKOLA, "30621-04.html")
                .atStep(NikolasReferral.VISIT_THE_HELPER)
                .open();
    }

    /** Who holds Lorain's certificate has other work from her. */
    private boolean mayBegin(Player player) {
        if (items.has(player, LORAINES_CERTIFICATE)) {
            return false;
        }

        return quests.of(player, Q00184_ArtOfPersuasion.class).isCompleted()
                || (quests.of(player, Q00185_NikolasCooperation.class).isCompleted()
                        && isNotBegun(quests.of(player, Q00186_ContractExecution.class))
                        && isNotBegun(quests.of(player, Q00187_NikolasHeart.class)));
    }

    private static boolean isNotBegun(QuestProgress progress) {
        return !progress.isStarted() && !progress.isCompleted();
    }
}
