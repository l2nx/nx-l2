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
package app.l2nx.highfive.network.holders;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * This class manages requests (transactions) between two Player.
 * @author kriau
 */
@SingleWriter
public class RequestPartner {
    private static final int REQUEST_TIMEOUT = 15; // in secs

    protected Player player;

    protected Player partner;

    protected boolean requestor;
    protected boolean answerer;

    protected ClientPacket requestPacket;

    private ScheduledFuture<?> timeout;

    public RequestPartner(Player player) {
        this.player = player;
    }

    public Player getPartner() {
        WorldPartition.assertOwner();
        return partner;
    }

    public ClientPacket getRequestPacket() {
        WorldPartition.assertOwner();
        return requestPacket;
    }

    protected void clear() {
        if (timeout != null) {
            timeout.cancel(false);
            timeout = null;
        }

        partner = null;
        requestPacket = null;
        requestor = false;
        answerer = false;
    }

    /**
     * Set the Player member of a transaction (ex : FriendInvite, JoinAlly, JoinParty...).
     * @param partner
     */
    private void setPartner(Player partner) {
        this.partner = partner;
    }

    /**
     * Set the packet that came from requester.
     * @param packet
     */
    private void setRequestPacket(ClientPacket packet) {
        requestPacket = packet;
    }

    /**
     * Checks if request can be made and in success case puts both PC on request state.
     * @param partner
     * @param packet
     * @return
     */
    public boolean setRequest(Player partner, ClientPacket packet) {
        WorldPartition.assertOwner();
        if (partner == null) {
            player.tell(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET);
            return false;
        }

        if (partner.getRequest().isProcessingRequest()) {
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.C1_IS_ON_ANOTHER_TASK_PLEASE_TRY_AGAIN_LATER);
            sm.text(partner.getName());
            player.tell(sm.build());
            return false;
        }

        if (isProcessingRequest()) {
            player.tell(MessageKey.WAITING_FOR_ANOTHER_REPLY);
            return false;
        }

        this.partner = partner;
        requestPacket = packet;
        setOnRequestTimer(true);
        this.partner.getRequest().setPartner(player);
        this.partner.getRequest().setRequestPacket(packet);
        this.partner.getRequest().setOnRequestTimer(false);
        return true;
    }

    private void setOnRequestTimer(boolean isRequestor) {
        requestor = isRequestor;
        answerer = !isRequestor;
        timeout = WorldPartition.loop().schedule(this::clear, REQUEST_TIMEOUT * 1000, TimeUnit.MILLISECONDS);
    }

    /**
     * Clears PC request state. Should be called after answer packet receive.
     */
    public void onRequestResponse() {
        WorldPartition.assertOwner();
        if (partner != null) {
            partner.getRequest().clear();
        }

        clear();
    }

    /**
     * @return {@code true} if a transaction is in progress.
     */
    public boolean isProcessingRequest() {
        WorldPartition.assertOwner();
        return partner != null;
    }
}
