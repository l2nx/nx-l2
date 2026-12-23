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
import app.l2nx.highfive.character.ReportedBots;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AirShipManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeShopManageList;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.PrivateStores;

/**
 * @version $Revision: 1.11.2.7.2.9 $ $Date: 2005/04/06 16:13:48 $
 */
public class RequestActionUse extends ClientPacket {
    // The rest of them the client does not show to a transformed player.
    private static final int EXIT_AIRSHIP = 70;

    private int actionId;

    @Override
    protected void readImpl() {
        actionId = readInt();
        // Ctrl and shift are for a summon.
        readInt();
        readByte();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        // Don't do anything if player is dead or confused.
        if (player.isAlikeDead() || player.isOutOfControl()) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (ReportedBots.mayNot(player, actionId)) {
            player.tell(MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        // Don't allow to do some action if player is transformed.
        if (player.isTransformed()) {
            if (actionId != EXIT_AIRSHIP) {
                player.tell(ActionCancelled.INSTANCE);
                warn(
                        "{} used action which he does not have! Id = {} transform: {}",
                        player,
                        actionId,
                        player.getTransformation().getId());
                return;
            }
        }

        switch (actionId) {
            case 37: // Dwarven Manufacture
            {
                if (player.isAlikeDead() || BuffSales.isOpen(player)) {
                    player.tell(ActionCancelled.INSTANCE);
                    return;
                }

                if (player.isMounted()) {
                    player.tell(ActionCancelled.INSTANCE);
                    return;
                }

                if (PrivateStores.isOpen(player)) {
                    PrivateStores.close(player);
                    player.broadcastUserInfo();
                }

                if (player.isSitting()) {
                    player.standUp();
                }

                player.sendPacket(new RecipeShopManageList(player, true));
                break;
            }
            case 51: // General Manufacture
            {
                // Player shouldn't be able to set stores if he/she is alike dead (dead or fake death).
                if (player.isAlikeDead()) {
                    player.tell(ActionCancelled.INSTANCE);
                    return;
                }

                if (PrivateStores.isOpen(player)) {
                    PrivateStores.close(player);
                    player.broadcastUserInfo();
                }

                if (player.isSitting()) {
                    player.standUp();
                }

                player.sendPacket(new RecipeShopManageList(player, false));
                break;
            }
            case 67: // Steer
            {
                if (player.isInAirShip() && player.getAirShip().setCaptain(player)) {
                    player.broadcastUserInfo();
                }
                break;
            }
            case 68: // Cancel Control
            {
                if (player.isInAirShip()
                        && player.getAirShip().isCaptain(player)
                        && player.getAirShip().setCaptain(null)) {
                    player.broadcastUserInfo();
                }
                break;
            }
            case 69: // Destination Map
            {
                AirShipManager.getInstance().sendAirShipTeleportList(player);
                break;
            }
            case 70: // Exit Airship
            {
                if (player.isInAirShip()) {
                    if (player.getAirShip().isCaptain(player)) {
                        if (player.getAirShip().setCaptain(null)) {
                            player.broadcastUserInfo();
                        }
                    } else if (player.getAirShip().isInDock()) {
                        player.getAirShip().oustPlayer(player);
                    }
                }
                break;
            }
        }
    }
}
