/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Henna;
import app.l2nx.highfive.henna.Hennas;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class RequestHennaRemove extends ClientPacket {
    private int symbolId;

    @Override
    protected void readImpl() {
        symbolId = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (!NpcServices.admits(player, NpcService.HENNA_ERASE)) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final Optional<Henna> drawn = Hennas.getInstance().drawnOn(player).stream()
                .filter(henna -> henna.getDyeId() == symbolId)
                .findFirst();
        if (drawn.isEmpty()) {
            log.warn(
                    "{}: {} requested Henna Draw remove without any henna.",
                    getClass().getSimpleName(),
                    player);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (player.getAdena() < drawn.get().getCancelFee()) {
            player.sendPacket(SystemMessageId.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        Hennas.getInstance().erase(player, drawn.get());
    }
}
