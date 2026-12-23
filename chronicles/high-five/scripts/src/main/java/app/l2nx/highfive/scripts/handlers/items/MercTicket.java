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
package app.l2nx.highfive.scripts.handlers.items;

import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.MercTicketManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;

public class MercTicket implements IItemHandler {
    /**
     * handler for using mercenary tickets. Things to do: 1) Check constraints: 1.a) Tickets may only be used in a castle 1.b) Only specific tickets may be used in each castle (different tickets for each castle) 1.c) only the owner of that castle may use them 1.d) tickets cannot be used during siege
     * 1.e) Check if max number of tickets has been reached 1.f) Check if max number of tickets from this ticket's TYPE has been reached 2) If allowed, call the MercTicketManager to add the item and spawn in the world 3) Remove the item from the person's inventory
     */
    @Override
    public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
        if (!playable.isPlayer()) {
            playable.tell(MessageKey.YOUR_PET_CANNOT_CARRY_THIS_ITEM);
            return false;
        }

        final int itemId = item.getId();
        final Player player = playable.asPlayer();
        final Castle castle = CastleManager.getInstance().getCastle(player);
        int castleId = -1;
        if (castle != null) {
            castleId = castle.getResidenceId();
        }

        // add check that certain tickets can only be placed in certain castles
        if (MercTicketManager.getInstance().getTicketCastleId(itemId) != castleId) {
            player.tell(MessageKey.MERCENARIES_CANNOT_BE_POSITIONED_HERE);
            return false;
        } else if (!player.isCastleLord(castleId)) {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_THE_AUTHORITY_TO_POSITION_MERCENARIES);
            return false;
        } else if ((castle != null) && castle.getSiege().isInProgress()) {
            player.tell(MessageKey.THIS_MERCENARY_CANNOT_BE_POSITIONED_ANYMORE);
            return false;
        }

        // Checking Seven Signs Quest Period
        if (SevenSigns.getInstance().getCurrentPeriod() != SevenSigns.PERIOD_SEAL_VALIDATION) {
            // LOGGER.warning("Someone has tried to spawn a guardian during Quest Event Period of The Seven Signs.");
            player.tell(MessageKey.THIS_MERCENARY_CANNOT_BE_POSITIONED_ANYMORE);
            return false;
        }

        // Checking the Seal of Strife status
        switch (SevenSigns.getInstance().getSealOwner(SevenSigns.SEAL_STRIFE)) {
            case SevenSigns.CABAL_NULL: {
                if (SevenSigns.getInstance().checkIsDawnPostingTicket(itemId)) {
                    // LOGGER.warning("Someone has tried to spawn a Dawn Mercenary though the Seal of Strife is not
                    // controlled by anyone.");
                    player.tell(MessageKey.THIS_MERCENARY_CANNOT_BE_POSITIONED_ANYMORE);
                    return false;
                }
                break;
            }
            case SevenSigns.CABAL_DUSK: {
                if (!SevenSigns.getInstance().checkIsRookiePostingTicket(itemId)) {
                    // LOGGER.warning("Someone has tried to spawn a non-Rookie Mercenary though the Seal of Strife is
                    // controlled by Revolutionaries of Dusk.");
                    player.tell(MessageKey.THIS_MERCENARY_CANNOT_BE_POSITIONED_ANYMORE);
                    return false;
                }
                break;
            }
            case SevenSigns.CABAL_DAWN: {
                break;
            }
        }

        if (MercTicketManager.getInstance().isAtCasleLimit(item.getId())) {
            player.tell(MessageKey.THIS_MERCENARY_CANNOT_BE_POSITIONED_ANYMORE);
            return false;
        } else if (MercTicketManager.getInstance().isAtTypeLimit(item.getId())) {
            player.tell(MessageKey.THIS_MERCENARY_CANNOT_BE_POSITIONED_ANYMORE);
            return false;
        } else if (MercTicketManager.getInstance()
                .isTooCloseToAnotherTicket(player.getX(), player.getY(), player.getZ())) {
            player.tell(
                    MessageKey.POSITIONING_CANNOT_BE_DONE_HERE_BECAUSE_THE_DISTANCE_BETWEEN_MERCENARIES_IS_TOO_SHORT);
            return false;
        }

        // One move: the mercenary commits with the ticket it costs.
        if (!WorldPartition.writeBehind().move(() -> layDown(player, item))) {
            return false;
        }
        final MessageShownBuilder sm =
                MessageShown.builder(MessageKey.PLACE_S1_IN_THE_CURRENT_LOCATION_AND_DIRECTION_DO_YOU_WISH_TO_CONTINUE);
        sm.item(item.getId());
        player.tell(sm.build());
        return true;
    }

    private static boolean layDown(Player player, Item item) {
        if (!ItemTransfers.take(ItemProcessType.NONE, player, item, 1, null)) {
            return false;
        }
        MercTicketManager.getInstance().addTicket(item.getId(), player);
        return true;
    }
}
