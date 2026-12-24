/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.pet.command.GiveToPet;
import app.l2nx.highfive.pet.command.NamePet;
import app.l2nx.highfive.pet.command.SendPetToPickUp;
import app.l2nx.highfive.pet.command.TakeFromPet;
import app.l2nx.highfive.pet.command.UsePetItem;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public final class PetDecoders {
    private PetDecoders() {}

    public static Object give(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestGiveItemToPet", frame, in -> new GiveToPet(in.readIntLE(), in.readLongLE()));
    }

    public static Object take(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestGetItemFromPet", frame, in -> new TakeFromPet(in.readIntLE(), in.readLongLE()));
    }

    public static Object use(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPetUseItem", frame, in -> new UsePetItem(in.readIntLE()));
    }

    public static Object pickUp(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPetGetItem", frame, in -> new SendPetToPickUp(in.readIntLE()));
    }

    public static Object name(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestChangePetName", frame, in -> new NamePet(Wire.readString(in)));
    }
}
