/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.data.MerchantPriceConfigTable;
import app.l2nx.highfive.data.MerchantPriceConfigTable.MerchantPriceConfig;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.BuyList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBuySellList;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldPartition;
import lombok.extern.slf4j.Slf4j;

/**
 * @version $Revision: 1.10.4.9 $ $Date: 2005/04/11 10:06:08 $
 */
@Slf4j
@SingleWriter
public class Merchant extends Folk {
    private MerchantPriceConfig mpc;

    public Merchant(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.Merchant);
    }

    public MerchantPriceConfig getMpc() {
        WorldPartition.assertOwner();
        return mpc;
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        super.onSpawn();
        mpc = MerchantPriceConfigTable.getInstance().getMerchantPriceConfig(this);
    }

    @Override
    public String getHtmlPath(int npcId, int value) {
        WorldPartition.assertOwner();
        String pom = "";
        if (value == 0) {
            pom = Integer.toString(npcId);
        } else {
            pom = npcId + "-" + value;
        }

        return "data/html/merchant/" + pom + ".htm";
    }

    /**
     * The page that opens a list asks for the right to it: a castle, a clan hall and its functions. A deal therefore needs
     * the list to be open.
     *
     * @return {@code null} when no merchant shows the player this list now
     */
    public static Merchant showing(Player player, int listId) {
        WorldPartition.assertOwner();
        final ShownList shown = ShownList.KEY.get(player);
        return NpcServices.admits(player, NpcService.SHOP, _ -> shown.id() == listId)
                ? (Merchant) NpcServices.npcOf(player, NpcService.SHOP)
                : null;
    }

    public void showBuyWindow(Player player, int value) {
        WorldPartition.assertOwner();
        showBuyWindow(player, value, true);
    }

    public void showBuyWindow(Player player, int value, boolean applyTax) {
        WorldPartition.assertOwner();
        final BuyListHolder buyList = BuyListData.getInstance().getBuyList(value);
        if (buyList == null) {
            log.warn("BuyList not found! BuyListId:{}", value);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (!buyList.isNpcAllowed(getId())) {
            log.warn("Npc not allowed in BuyList! BuyListId:{} NpcId:{}", value, getId());
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final double taxRate = (applyTax) ? mpc.getTotalTaxRate() : 0;
        player.setInventoryBlockingStatus(true);

        NpcServices.open(player, NpcService.SHOP, this);
        ShownList.KEY.attach(player, new ShownList(value, applyTax));
        player.sendPacket(new BuyList(buyList, player.getAdena(), taxRate));
        player.sendPacket(new ExBuySellList(player, false));
        player.tell(ActionCancelled.INSTANCE);
    }

    /** Whether tax is added to the prices of the list the player was shown last; mercenary managers include it. */
    public static boolean showsTaxed(Player player) {
        WorldPartition.assertOwner();
        return ShownList.KEY.get(player).taxed();
    }

    /** The buy list a merchant has shown the player last. */
    private record ShownList(int id, boolean taxed) {
        private static final ComponentKey<ShownList> KEY = ComponentKey.of(ShownList.class);
    }
}
