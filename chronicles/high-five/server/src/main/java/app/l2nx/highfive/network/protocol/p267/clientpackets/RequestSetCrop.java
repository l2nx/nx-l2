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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import java.util.ArrayList;
import java.util.List;

/**
 * @author l3x
 */
public class RequestSetCrop extends ClientPacket {
    private static final int BATCH_LENGTH = 21; // length of the one item

    private int manorId;
    private List<CropProcure> items;

    @Override
    protected void readImpl() {
        manorId = readInt();
        final int count = readInt();
        if ((count <= 0) || (count > PlayerConfig.MAX_ITEM_IN_PACKET) || ((count * BATCH_LENGTH) != remaining())) {
            return;
        }

        items = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            final int itemId = readInt();
            final long sales = readLong();
            final long price = readLong();
            final int type = readByte();
            if ((itemId < 1) || (sales < 0) || (price < 0)) {
                items = null;
                return;
            }

            if (sales > 0) {
                items.add(new CropProcure(itemId, sales, type, sales, price));
            }
        }
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (items == null) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final CastleManorManager manor = CastleManorManager.getInstance();
        if (!manor.isModifiablePeriod()) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final Npc chamberlain = Talks.npcOf(player);
        // Check player privileges
        if ((player.getClan() == null)
                || (player.getClan().getCastleId() != manorId)
                || !player.hasAccess(ClanAccess.CASTLE_MANOR)
                || (chamberlain == null)
                || !chamberlain.canInteract(player)) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (!manor.setNextCropProcure(items, manorId)) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
        }
    }
}
