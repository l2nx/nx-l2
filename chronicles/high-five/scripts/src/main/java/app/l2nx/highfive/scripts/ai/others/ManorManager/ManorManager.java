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
package app.l2nx.highfive.scripts.ai.others.ManorManager;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.manor.CastleManorManager;
import app.l2nx.highfive.manor.view.CropBuyersShown;
import app.l2nx.highfive.manor.view.CropProcurementShown;
import app.l2nx.highfive.manor.view.CropsToSellShown;
import app.l2nx.highfive.manor.view.ManorBasicsShown;
import app.l2nx.highfive.manor.view.SeedProductionShown;
import app.l2nx.highfive.manor.view.SeedsForSaleShown;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.script.ManorRequest;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.Shops;
import lombok.RequiredArgsConstructor;

/** @author malyelfik */
@RequiredArgsConstructor
public final class ManorManager implements Script {
    private static final int[] MANAGERS = {
        35103, // Gludio
        35145, // Dion
        35187, // Giran
        35229, 35230, 35231, // Oren
        35277, 36456, // Aden
        35319, // Innadril
        35366, // Goddard
        35512, // Rune
        35558, 35644, 35645, // Schuttgart
    };

    private static final int OWN_CASTLE = -1;

    private static final int FIRST_HARVESTER_LIST = 300_000;

    private final CastleManorManager manor;
    private final Shops shops;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MANAGERS)
                .firstTalk(this::welcome)
                .pages("manager-help-01.htm", "manager-help-02.htm", "manager-help-03.htm")
                .manorMenu(this::answer);
    }

    private void welcome(Talk talk) {
        if (!GameSettings.MANOR.get().enabled()) {
            talk.openNothingToSay();
        } else if (isLord(talk.player(), talk.npc())) {
            talk.open("manager-lord.htm");
        } else {
            talk.open("manager.htm");
        }
    }

    private static boolean isLord(Player player, Npc npc) {
        return !player.isGM() && player.isClanLeader() && (player.getClan().getCastleId() == castleOf(npc));
    }

    private static int castleOf(Npc npc) {
        return npc.getTemplate().getParameters().getInt("manor_id");
    }

    private void answer(ManorRequest request) {
        final Player player = request.player();
        if (manor.isUnderMaintenance()) {
            player.tell(MessageKey.THE_MANOR_SYSTEM_IS_CURRENTLY_UNDER_MAINTENANCE);
            return;
        }

        final Npc npc = request.npc();
        final int castle = request.target() == OWN_CASTLE ? castleOf(npc) : request.target();
        final boolean nextPeriod = request.nextPeriod();
        switch (request.number()) {
            case 1 -> sellSeeds(player, npc, castle);
            case 2 -> player.tell(CropsToSellShown.of(player, castle));
            case 3 -> player.tell(SeedProductionShown.of(castle, nextPeriod, false));
            case 4 -> player.tell(CropProcurementShown.of(castle, nextPeriod, false));
            case 5 -> player.tell(ManorBasicsShown.of(false));
            case 6 -> shops.open((Merchant) npc, player, FIRST_HARVESTER_LIST + npc.getId(), ShopTerms.MERCHANT);
            case 9 -> player.tell(CropBuyersShown.of(request.target()));
            default -> {
                // Only a changed client sends another number.
            }
        }
    }

    private static void sellSeeds(Player player, Npc npc, int castle) {
        final int ownCastle = castleOf(npc);
        if (castle == ownCastle) {
            player.tell(SeedsForSaleShown.of(player, castle));
        } else {
            player.tell(MessageShown.builder(MessageKey.HERE_YOU_CAN_BUY_ONLY_SEEDS_OF_S1_MANOR)
                    .residence(ownCastle)
                    .build());
        }
    }
}
