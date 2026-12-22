/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.warehouse;

import app.l2nx.highfive.config.PlayerConfig;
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
                && !PlayerConfig.ALT_MEMBERS_CAN_WITHDRAW_FROM_CLANWH
                && !player.isClanLeader()) {
            return MessageKey
                    .ITEMS_LEFT_AT_THE_CLAN_HALL_WAREHOUSE_CAN_ONLY_BE_RETRIEVED_BY_THE_CLAN_LEADER_DO_YOU_WANT_TO_CONTINUE;
        }
        return refusal;
    }
}
