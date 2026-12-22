/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.highfive.entity.clan.Clan;
import lombok.Builder;

/**
 * @param leaderName {@code null} for a clan restored without its leader
 * @param allianceName {@code null} without an alliance
 */
@Builder(toBuilder = true)
public record ClanDetails(
        int handle,
        String name,
        String leaderName,
        int crestId,
        int level,
        int reputation,
        int rank,
        int castleId,
        int fortId,
        int clanHallId,
        int allianceId,
        String allianceName,
        int allianceCrestId,
        boolean atWar) {
    public static ClanDetails of(Clan clan) {
        return builder()
                .handle(clan.getId())
                .name(clan.getName())
                .leaderName(clan.getLeaderName())
                .crestId(clan.getCrestId())
                .level(clan.getLevel())
                .reputation(clan.getReputationScore())
                .rank(clan.getRank())
                .castleId(clan.getCastleId())
                .fortId(clan.getFortId())
                .clanHallId(clan.getHideoutId())
                .allianceId(clan.getAllyId())
                .allianceName(clan.getAllyName())
                .allianceCrestId(clan.getAllyCrestId())
                .atWar(clan.isAtWar())
                .build();
    }
}
