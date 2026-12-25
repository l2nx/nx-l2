/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.warehouse;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.message.MessageKey;

/**
 * Only the warehouse of a clan needs a right: every member may deposit, fewer may look into it, and by default only the
 * leader may withdraw. {@code null} means allowed.
 */
final class WarehouseRights {
    private WarehouseRights() {}

    static MessageKey refusalToDeposit(Player player, WarehouseKind kind) {
        if (kind != WarehouseKind.CLAN) {
            return null;
        }
        final Clan clan = player.getClan();
        if (clan == null) {
            return MessageKey.YOU_DO_NOT_HAVE_THE_RIGHT_TO_USE_THE_CLAN_WAREHOUSE;
        }
        return clan.getLevel() == 0 ? MessageKey.ONLY_CLANS_OF_CLAN_LEVEL_1_OR_HIGHER_CAN_USE_A_CLAN_WAREHOUSE : null;
    }

    static MessageKey refusalToLook(Player player, WarehouseKind kind) {
        final MessageKey refusal = refusalToDeposit(player, kind);
        if ((refusal == null) && (kind == WarehouseKind.CLAN) && !player.hasAccess(ClanAccess.ACCESS_WAREHOUSE)) {
            return MessageKey.YOU_DO_NOT_HAVE_THE_RIGHT_TO_USE_THE_CLAN_WAREHOUSE;
        }
        return refusal;
    }

    static MessageKey refusalToWithdraw(Player player, WarehouseKind kind) {
        final MessageKey refusal = refusalToLook(player, kind);
        if ((refusal == null)
                && (kind == WarehouseKind.CLAN)
                && !GameSettings.CLAN.get().membersTakeFromWarehouse()
                && !player.isClanLeader()) {
            return MessageKey
                    .ITEMS_LEFT_AT_THE_CLAN_HALL_WAREHOUSE_CAN_ONLY_BE_RETRIEVED_BY_THE_CLAN_LEADER_DO_YOU_WANT_TO_CONTINUE;
        }
        return refusal;
    }
}
