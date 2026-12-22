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
package app.l2nx.highfive.mechanics.petition;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetitionVotePacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;

/**
 * Petition
 * @author xban1x
 */
@SingleWriter
public class Petition {
    private final long submitTime = ClockBridge.wallMillis();
    private final int id;
    private final PetitionType type;
    private PetitionState state = PetitionState.PENDING;
    private final String content;
    private final List<ChatMessage> logMessages = new ArrayList<>();
    // A player who comes back is a new object.
    private Player petitioner;
    private Player responder;

    public Petition(Player petitioner, String petitionText, int petitionType) {
        id = IdManager.getInstance().getNextId();
        type = PetitionType.values()[petitionType - 1];
        content = petitionText;
        this.petitioner = petitioner;
    }

    public long getSubmitTime() {
        WorldPartition.assertOwner();
        return submitTime;
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public PetitionState getState() {
        WorldPartition.assertOwner();
        return state;
    }

    public void setState(PetitionState state) {
        WorldPartition.assertOwner();
        this.state = state;
    }

    public String getContent() {
        WorldPartition.assertOwner();
        return content;
    }

    public List<ChatMessage> getLogMessages() {
        WorldPartition.assertOwner();
        return List.copyOf(logMessages);
    }

    public Player getPetitioner() {
        WorldPartition.assertOwner();
        return petitioner;
    }

    public void setPetitioner(Player petitioner) {
        WorldPartition.assertOwner();
        this.petitioner = petitioner;
    }

    public Player getResponder() {
        WorldPartition.assertOwner();
        return responder;
    }

    public void archive(ChatMessage message) {
        WorldPartition.assertOwner();
        logMessages.add(message);
    }

    public boolean endPetitionConsultation(PetitionState endState) {
        WorldPartition.assertOwner();
        setState(endState);

        if ((responder != null) && responder.isOnline()) {
            if (endState == PetitionState.RESPONDER_REJECT) {
                petitioner.sendMessage("Your petition was rejected. Please try again later.");
            } else {
                SystemMessage sm = new SystemMessage(SystemMessageId.ENDING_PETITION_CONSULTATION_WITH_C1);
                sm.addString(petitioner.getName());
                responder.sendPacket(sm);

                if (endState == PetitionState.PETITIONER_CANCEL) {
                    sm = new SystemMessage(SystemMessageId.RECEIPT_NO_S1_PETITION_CANCELLED);
                    sm.addInt(id);
                    responder.sendPacket(sm);
                }
            }
        }

        if ((petitioner != null) && petitioner.isOnline()) {
            petitioner.sendPacket(
                    SystemMessageId
                            .THIS_ENDS_THE_GM_PETITION_CONSULTATION_NPLEASE_GIVE_US_FEEDBACK_ON_THE_PETITION_SERVICE);
            petitioner.sendPacket(PetitionVotePacket.STATIC_PACKET);
        }

        return PetitionManager.getInstance().completePetition(id);
    }

    public String getTypeAsString() {
        WorldPartition.assertOwner();
        return type.toString().replace('_', ' ');
    }

    public void tellPetitioner(ViewEvent event) {
        WorldPartition.assertOwner();
        if (petitionerOnline()) {
            petitioner.tell(event);
        }
    }

    public void tellResponder(ViewEvent event) {
        WorldPartition.assertOwner();
        if (responderOnline()) {
            responder.tell(event);
        }
    }

    public void sendPetitionerPacket(ServerPacket responsePacket) {
        WorldPartition.assertOwner();
        if (petitionerOnline()) {
            petitioner.sendPacket(responsePacket);
        }
    }

    public void sendResponderPacket(ServerPacket responsePacket) {
        WorldPartition.assertOwner();
        if (responderOnline()) {
            responder.sendPacket(responsePacket);
        }
    }

    private boolean petitionerOnline() {
        return (petitioner != null) && petitioner.isOnline();
    }

    /** Ends the consultation when the responder is gone. */
    private boolean responderOnline() {
        if ((responder != null) && responder.isOnline()) {
            return true;
        }

        endPetitionConsultation(PetitionState.RESPONDER_MISSING);
        return false;
    }

    public void setResponder(Player respondingAdmin) {
        WorldPartition.assertOwner();
        if (responder != null) {
            return;
        }

        responder = respondingAdmin;
    }
}
