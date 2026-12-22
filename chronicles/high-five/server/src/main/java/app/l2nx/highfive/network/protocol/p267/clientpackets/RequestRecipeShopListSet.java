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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeShopMsg;
import app.l2nx.highfive.recipe.RecipeBooks;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.Workshops;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.ArrayList;
import java.util.List;

public class RequestRecipeShopListSet extends ClientPacket {
    private static final int BATCH_LENGTH = 12;

    private List<WorkshopOffer> offers;

    @Override
    protected void readImpl() {
        final int count = readInt();
        if ((count <= 0) || (count > PlayerConfig.MAX_ITEM_IN_PACKET) || ((count * BATCH_LENGTH) != remaining())) {
            return;
        }

        offers = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            final int id = readInt();
            final long cost = readLong();
            if ((cost < 0) || (RecipeData.getInstance().getRecipeList(id) == null)) {
                offers = null;
                return;
            }

            offers.add(new WorkshopOffer(id, cost));
        }
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (offers == null) {
            PrivateStores.close(player);
            player.broadcastUserInfo();
            return;
        }

        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.tell(ServerText.OPENING_STORE_TOO_FAST);
            return;
        }

        if (AttackStanceTaskManager.getInstance().hasAttackStanceTask(player) || Duels.isInDuel(player)) {
            player.tell(
                    MessageKey.WHILE_YOU_ARE_ENGAGED_IN_COMBAT_YOU_CANNOT_OPERATE_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (player.isInsideZone(ZoneId.NO_STORE)) {
            player.tell(MessageKey.YOU_CANNOT_OPEN_A_PRIVATE_WORKSHOP_HERE);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (!PrivateStores.mayOpenHere(player)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        for (WorkshopOffer offer : offers) {
            if (!RecipeBooks.holds(player, offer.recipeId())) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! " + player + " of account " + player.getAccountName()
                                + " tried to set recipe which he does not have.",
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }

            if (offer.price() > PlayerConfig.MAX_ADENA) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! " + player + " of account " + player.getAccountName()
                                + " tried to set price more than " + PlayerConfig.MAX_ADENA
                                + " adena in Private Manufacture.",
                        GeneralConfig.DEFAULT_PUNISH);
                return;
            }
        }

        // No punishment: a recipe stays in the book when the player loses levels or replaces the class that learned it.
        if (!offers.stream()
                .allMatch(offer ->
                        RecipeBooks.hasSkillFor(player, RecipeData.getInstance().getRecipeList(offer.recipeId())))) {
            player.tell(ServerText.WORKSHOP_ONLY_WHAT_YOU_CAN_CRAFT);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        Workshops.setOffers(player, offers);
        PrivateStores.open(player, PrivateStoreType.MANUFACTURE);
        player.sitDown();
        player.broadcastUserInfo();
        player.broadcastPacket(new RecipeShopMsg(player));
    }
}
