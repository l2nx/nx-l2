/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.action.command.ClearTarget;
import app.l2nx.highfive.action.command.ClickObject;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.game.p557.clientpackets.CAction;
import app.l2nx.protocol.game.p557.clientpackets.CTargetUnselected;
import io.netty.buffer.ByteBuf;

public final class ActionDecoders {
    private ActionDecoders() {}

    public static Object action(ByteBuf frame, GameConnection connection) {
        final CAction packet = CAction.decode(frame);
        return new ClickObject(packet.objectId(), packet.shiftPressed());
    }

    public static Object targetUnselected(ByteBuf frame, GameConnection connection) {
        return new ClearTarget(!CTargetUnselected.decode(frame).targetLost());
    }
}
