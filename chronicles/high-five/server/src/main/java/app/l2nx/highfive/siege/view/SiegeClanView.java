/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.view;

import app.l2nx.highfive.entity.clan.Clan;
import lombok.Builder;

/**
 * A clan in the windows of a siege.
 *
 * @param allianceId 0 for none, as the crests
 * @param allianceName {@code null} for none
 */
@Builder(toBuilder = true)
public record SiegeClanView(
        int clanId, String name, String leader, int crestId, int allianceId, String allianceName, int allianceCrestId) {
    public static SiegeClanView of(Clan clan) {
        return builder()
                .clanId(clan.getId())
                .name(clan.getName())
                .leader(clan.getLeaderName())
                .crestId(clan.getCrestId())
                .allianceId(clan.getAllyId())
                .allianceName(clan.getAllyName())
                .allianceCrestId(clan.getAllyCrestId())
                .build();
    }
}
