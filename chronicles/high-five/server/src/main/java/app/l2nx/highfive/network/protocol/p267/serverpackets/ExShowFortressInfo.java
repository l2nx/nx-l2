/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.residence.view.FortressesShown;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ExShowFortressInfo extends ServerPacket {
    private final FortressesShown shown;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_SHOW_FORTRESS_INFO.writeId(this, buffer);
        buffer.writeInt(shown.fortresses().size());
        for (FortressesShown.Row fortress : shown.fortresses()) {
            buffer.writeInt(fortress.fortressId());
            buffer.writeString(fortress.owner());
            buffer.writeInt(fortress.underSiege());
            buffer.writeInt((int) fortress.owned().toSeconds());
        }
    }
}
