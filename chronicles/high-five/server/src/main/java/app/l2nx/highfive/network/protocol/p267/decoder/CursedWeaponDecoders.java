/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.cursedweapon.command.ListCursedWeapons;
import app.l2nx.highfive.cursedweapon.command.LocateCursedWeapons;
import app.l2nx.highfive.network.GameConnection;
import io.netty.buffer.ByteBuf;

public final class CursedWeaponDecoders {
    private CursedWeaponDecoders() {}

    public static Object list(ByteBuf frame, GameConnection connection) {
        return ListCursedWeapons.INSTANCE;
    }

    public static Object locate(ByteBuf frame, GameConnection connection) {
        return LocateCursedWeapons.INSTANCE;
    }
}
