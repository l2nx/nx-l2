/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExExistingCursedWeaponLocation(List<Weapon> weapons) implements WirePacket {
    public SExExistingCursedWeaponLocation {
        weapons = List.copyOf(weapons);
    }

    @Builder(toBuilder = true)
    public record Weapon(int itemId, boolean held, int x, int y, int z) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x048);
        out.writeIntLE(weapons.size());
        for (Weapon weapon : weapons) {
            out.writeIntLE(weapon.itemId());
            out.writeIntLE(weapon.held() ? 1 : 0);
            out.writeIntLE(weapon.x());
            out.writeIntLE(weapon.y());
            out.writeIntLE(weapon.z());
        }
    }
}
