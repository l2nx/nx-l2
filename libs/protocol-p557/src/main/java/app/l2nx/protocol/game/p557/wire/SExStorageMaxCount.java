/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * How much the player may hold. The layout is that of the reference server, no frame of it was recorded.
 *
 * @param bagFromSkills part of the bag that comes from skills
 */
@Builder(toBuilder = true)
public record SExStorageMaxCount(
        int bag,
        int warehouse,
        int clanWarehouse,
        int sellStore,
        int buyStore,
        int dwarvenRecipes,
        int commonRecipes,
        int bagFromSkills,
        int questItems)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x2F);
        out.writeIntLE(bag);
        out.writeIntLE(warehouse);
        out.writeIntLE(clanWarehouse);
        out.writeIntLE(sellStore);
        out.writeIntLE(buyStore);
        out.writeIntLE(dwarvenRecipes);
        out.writeIntLE(commonRecipes);
        out.writeIntLE(bagFromSkills);
        out.writeIntLE(questItems);
        // The reference server sends these three as they are.
        out.writeIntLE(40);
        out.writeIntLE(40);
        out.writeIntLE(100);
    }
}
