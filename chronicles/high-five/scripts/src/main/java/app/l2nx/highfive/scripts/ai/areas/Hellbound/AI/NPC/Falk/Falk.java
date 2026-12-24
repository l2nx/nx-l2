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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Falk;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Falk sells the first certificate of the caravan for badges of Darion.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Falk implements Script {
    private static final int FALK = 32297;
    private static final int DARIONS_BADGE = 9674;
    private static final int PRICE = 19;
    private static final int BASIC_CERTIFICATE = 9850;
    private static final int STANDARD_CERTIFICATE = 9851;
    private static final int PREMIUM_CERTIFICATE = 9852;

    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(FALK)
                .firstTalk(talk -> talk.open(isCertified(talk.player()) ? "32297-01a.htm" : "32297-01.htm"))
                .talk(talk -> talk.open(isCertified(talk.player()) ? "32297-01a.htm" : "32297-02.htm"))
                .pages("32297-02.htm")
                .link("badges", this::sellACertificate);
    }

    private boolean isCertified(Player player) {
        return items.has(player, BASIC_CERTIFICATE)
                || items.has(player, STANDARD_CERTIFICATE)
                || items.has(player, PREMIUM_CERTIFICATE);
    }

    private void sellACertificate(Click click) {
        if (isCertified(click.player())) {
            return;
        }
        final Exchanged outcome =
                items.exchange(click.player(), Items.item(DARIONS_BADGE, PRICE), Items.item(BASIC_CERTIFICATE, 1));
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "32297-02a.htm" : "32297-02b.htm");
        }
    }
}
