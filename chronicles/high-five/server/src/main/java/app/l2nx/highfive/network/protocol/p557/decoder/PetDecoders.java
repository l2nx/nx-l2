/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.pet.command.GiveToPet;
import app.l2nx.highfive.pet.command.NamePet;
import app.l2nx.highfive.pet.command.SendPetToPickUp;
import app.l2nx.highfive.pet.command.TakeFromPet;
import app.l2nx.highfive.pet.command.UsePetItem;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.wire.CGetItemFromPet;
import app.l2nx.protocol.game.p557.wire.CGiveItemToPet;
import app.l2nx.protocol.game.p557.wire.CPetGetItem;
import app.l2nx.protocol.game.p557.wire.CPetUseItem;
import io.netty.buffer.ByteBuf;

public final class PetDecoders {
    private PetDecoders() {}

    public static Object give(ByteBuf frame, GameConnection connection) {
        final CGiveItemToPet packet = CGiveItemToPet.decode(frame);
        return new GiveToPet(packet.objectId(), packet.count());
    }

    public static Object take(ByteBuf frame, GameConnection connection) {
        final CGetItemFromPet packet = CGetItemFromPet.decode(frame);
        return new TakeFromPet(packet.objectId(), packet.count());
    }

    public static Object use(ByteBuf frame, GameConnection connection) {
        return new UsePetItem(CPetUseItem.decode(frame).objectId());
    }

    public static Object pickUp(ByteBuf frame, GameConnection connection) {
        return new SendPetToPickUp(CPetGetItem.decode(frame).objectId());
    }

    public static Object name(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("CChangePetName", frame, in -> new NamePet(Wire.readString(in)));
    }
}
