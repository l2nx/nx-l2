/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.multisell.ListContainer;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.shop.model.MultisellWindow;
import app.l2nx.highfive.shop.view.MultisellShown;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** The windows of the exchange by a list, and who may deal at them. */
@Slf4j
@Component
public class Multisells {
    private static final int ANY_NPC = -1;

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static Multisells instance;

    Multisells() {
        instance = this;
    }

    /** For callers that are no beans. */
    public static Multisells getInstance() {
        return instance;
    }

    /** The whole list, at an NPC. */
    public void open(Npc npc, Player player, int listId) {
        open(npc, player, listId, false, ShopTerms.MERCHANT);
    }

    /** @param npc {@code null} for a page of the board or of a game master */
    public void open(Npc npc, Player player, int listId, boolean onlyOwnItems) {
        final ShopTerms withoutNpc = player.isGM() ? ShopTerms.GAME_MASTER : ShopTerms.BOARD;
        open(npc, player, listId, onlyOwnItems, npc == null ? withoutNpc : ShopTerms.MERCHANT);
    }

    /** @return {@code false} only when the terms do not admit the player: the page of the NPC says why */
    public boolean open(Npc npc, Player player, int listId, boolean onlyOwnItems, ShopTerms terms) {
        MultisellWindow.KEY.detach(player);
        if (!terms.admit(player, npc)) {
            return false;
        }
        final ListContainer list = MultisellData.getInstance().getList(listId);
        if (list == null) {
            log.warn("There is no multisell {}, asked for by {} at {}", listId, player, npc);
            return true;
        }
        if (!list.isNpcAllowed(ANY_NPC) && ((npc == null) || !list.isNpcAllowed(npc.getId())) && !player.isGM()) {
            log.warn("{} asked for the multisell {} at {}, which does not offer it", player, listId, npc);
            return true;
        }

        if (npc != null) {
            NpcServices.open(player, NpcService.MULTISELL, npc);
        }
        final double taxRate = taxRate(npc, list);
        final List<MultisellOffer> offers =
                onlyOwnItems ? MultisellOffers.forItemsOf(player, list, taxRate) : MultisellOffers.all(list, taxRate);
        MultisellWindow.KEY.attach(
                player,
                MultisellWindow.builder()
                        .terms(terms)
                        .list(list)
                        .onlyOwnItems(onlyOwnItems)
                        .taxRate(taxRate)
                        .offers(offers)
                        .build());
        player.tell(new MultisellShown(listId, offers));
        return true;
    }

    /**
     * Asked anew at each deal. A player who may not deal is told why. One whose window is out of date gets it as it is now.
     *
     * @return {@code null} when there is no deal
     */
    public MultisellWindow windowForDeal(Player player, int listId) {
        final MultisellWindow window = MultisellWindow.KEY.get(player);
        if ((window == null) || (window.list().getListId() != listId)) {
            RefusalLog.write(player, ShopRefusal.LIST_NOT_SHOWN, "multisell " + listId);
            Shops.refuse(player, ServerText.TALK_TO_THE_NPC_AGAIN);
            return null;
        }
        final Npc npc = npcOf(player, window);
        if (NpcVisits.hasLeft(player, npc, window.terms()) || !window.terms().admit(player, npc)) {
            MultisellWindow.KEY.detach(player);
            Shops.refuse(player, ServerText.TALK_TO_THE_NPC_AGAIN);
            return null;
        }
        if (!admitsNow(player, window.terms()) || player.isAlikeDead()) {
            player.tell(ActionCancelled.INSTANCE);
            return null;
        }
        if ((MultisellData.getInstance().getList(listId) != window.list())
                || (taxRate(npc, window.list()) != window.taxRate())) {
            showAnew(player, window);
            return null;
        }
        return window;
    }

    /** What stands against a deal only for a while: a cast, a seat, an exchange; it is told. */
    private static boolean admitsNow(Player player, ShopTerms terms) {
        return terms.hasNpc()
                ? NpcServices.admits(player, NpcService.MULTISELL)
                : NpcVisits.admitWithoutNpc(player, terms);
    }

    /** For a window that no longer shows what the list offers. */
    public void showAnew(Player player, MultisellWindow window) {
        player.tell(ServerText.STORE_HAS_CHANGED);
        open(npcOf(player, window), player, window.list().getListId(), window.onlyOwnItems(), window.terms());
        player.tell(ActionCancelled.INSTANCE);
    }

    /** @return {@code null} for a window without an NPC, and when the NPC left the world */
    public static Npc npcOf(Player player, MultisellWindow window) {
        return window.terms().hasNpc() ? NpcServices.npcOf(player, NpcService.MULTISELL) : null;
    }

    /** Only in a town whose castle has an owner. */
    private static double taxRate(Npc npc, ListContainer list) {
        return (npc != null)
                        && list.getApplyTaxes()
                        && npc.isInTown()
                        && (npc.getCastle().getOwnerId() > 0)
                ? npc.getCastle().getTaxRate()
                : 0;
    }
}
