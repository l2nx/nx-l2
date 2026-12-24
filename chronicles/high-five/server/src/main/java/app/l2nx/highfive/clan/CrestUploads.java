/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.clan;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.sql.CrestTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.Crest;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.PacketLimit;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Crests that members with the right to it set for their clan, and leaders for their alliance. */
@Component
@SingleWriter
@RequiredArgsConstructor
public class CrestUploads {
    private static final int LEAST_CLAN_LEVEL = 3;
    /** For the whole clan: several members may have the right. */
    private static final Duration REST = Duration.ofSeconds(10);

    private final CrestTable crests;
    /** In game milliseconds. */
    private final Map<Rest, Long> restUntil = new HashMap<>();

    /** @param picture empty to take the crest away */
    public void upload(Player player, CrestType type, byte[] picture) {
        WorldPartition.assertOwner();
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.CREST)) {
            player.tell(ServerText.CHANGING_CREST_TOO_FAST);
            return;
        }
        final MessageKey refusal = refusal(player, type);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        final Clan clan = player.getClan();
        if (picture.length == 0) {
            takeAway(player, clan, type);
            return;
        }
        if ((type != CrestType.ALLY) && (clan.getLevel() < LEAST_CLAN_LEVEL)) {
            player.tell(MessageKey.A_CLAN_CREST_CAN_ONLY_BE_REGISTERED_WHEN_THE_CLAN_S_SKILL_LEVEL_IS_3_OR_ABOVE);
            return;
        }
        final long now = WorldPartition.loop().gameNow();
        restUntil.values().removeIf(end -> end <= now);
        final Rest rest = new Rest(clan.getId(), type);
        if (restUntil.containsKey(rest)) {
            player.tell(ServerText.CHANGING_CREST_TOO_FAST);
            return;
        }
        if (!crests.createCrest(clan, picture, type, crest -> set(player, clan, type, crest))) {
            player.tell(unfit(type));
            return;
        }
        restUntil.put(rest, now + REST.toMillis());
    }

    // The right may be gone since the upload.
    private void set(Player player, Clan clan, CrestType type, Crest crest) {
        final MessageKey refusal =
                player.getClan() == clan ? refusal(player, type) : MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT;
        if (refusal != null) {
            crests.removeCrest(crest.getId());
            player.tell(refusal);
            return;
        }
        change(clan, type, crest.getId());
        player.tell(
                type == CrestType.PLEDGE_LARGE
                        ? MessageKey
                                .THE_CLAN_CREST_WAS_SUCCESSFULLY_REGISTERED_REMEMBER_ONLY_A_CLAN_THAT_OWNS_A_CLAN_HALL_OR_CASTLE_CAN_DISPLAY_A_CREST
                        : MessageKey.THE_CREST_WAS_SUCCESSFULLY_REGISTERED);
    }

    private static void takeAway(Player player, Clan clan, CrestType type) {
        if (crestOf(clan, type) == 0) {
            return;
        }
        change(clan, type, 0);
        if (type != CrestType.ALLY) {
            player.tell(MessageKey.THE_CLAN_S_CREST_HAS_BEEN_DELETED);
        }
    }

    /** @return {@code null} when the player may change the crest */
    private static MessageKey refusal(Player player, CrestType type) {
        final Clan clan = player.getClan();
        if (type == CrestType.ALLY) {
            return (clan != null) && (clan.getAllyId() == clan.getId()) && player.isClanLeader()
                    ? null
                    : MessageKey.THIS_FEATURE_IS_ONLY_AVAILABLE_TO_ALLIANCE_LEADERS;
        }
        if (clan == null) {
            return MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION;
        }
        if (clan.getDissolvingExpiryTime() != 0) {
            return MessageKey
                    .AS_YOU_ARE_CURRENTLY_SCHEDULE_FOR_CLAN_DISSOLUTION_YOU_CANNOT_REGISTER_OR_DELETE_A_CLAN_CREST;
        }
        return player.hasAccess(ClanAccess.CHANGE_CREST) ? null : MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT;
    }

    private static MessageKey unfit(CrestType type) {
        return switch (type) {
            case PLEDGE -> MessageKey.THE_SIZE_OF_THE_IMAGE_FILE_IS_INAPPROPRIATE_PLEASE_ADJUST_TO_16X12_PIXELS;
            case ALLY -> MessageKey.PLEASE_ADJUST_THE_IMAGE_SIZE_TO_8X12;
            case PLEDGE_LARGE ->
                MessageKey.THE_SIZE_OF_THE_UPLOADED_CREST_OR_INSIGNIA_DOES_NOT_MEET_THE_STANDARD_REQUIREMENTS;
        };
    }

    private static int crestOf(Clan clan, CrestType type) {
        return switch (type) {
            case PLEDGE -> clan.getCrestId();
            case ALLY -> clan.getAllyCrestId();
            case PLEDGE_LARGE -> clan.getCrestLargeId();
        };
    }

    private static void change(Clan clan, CrestType type, int crestId) {
        switch (type) {
            case PLEDGE -> clan.changeClanCrest(crestId);
            case ALLY -> clan.changeAllyCrest(crestId, false);
            case PLEDGE_LARGE -> clan.changeLargeCrest(crestId);
        }
    }

    private record Rest(int clanHandle, CrestType type) {}
}
