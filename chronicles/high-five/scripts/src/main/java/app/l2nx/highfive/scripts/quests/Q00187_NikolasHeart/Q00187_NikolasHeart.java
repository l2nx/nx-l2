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
package app.l2nx.highfive.scripts.quests.Q00187_NikolasHeart;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00185_NikolasCooperation.Q00185_NikolasCooperation;
import app.l2nx.highfive.scripts.quests.Q00187_NikolasHeart.NikolasReferral.Referral;
import lombok.RequiredArgsConstructor;

/**
 * Nikola's Heart (187)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00187_NikolasHeart implements Script {
    private static final int LORAINES_CERTIFICATE = 10362;

    private static final Referral REFERRAL = Referral.builder()
            .questId(187)
            .helper(30512) // Head Blacksmith Kusto
            .find(10368) // Metallograph
            .adena(93383)
            .nikolasWaitingPage("30621-04.html")
            .build();

    private final NikolasReferral referral;
    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        referral.register(on, REFERRAL, this::mayBegin, click -> items.takeAll(click.player(), LORAINES_CERTIFICATE));
    }

    private boolean mayBegin(Player player) {
        return quests.of(player, Q00185_NikolasCooperation.class).isCompleted()
                && items.has(player, LORAINES_CERTIFICATE);
    }
}
