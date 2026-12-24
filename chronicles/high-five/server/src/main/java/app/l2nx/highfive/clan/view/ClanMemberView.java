/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.highfive.entity.clan.ClanMember;
import lombok.Builder;

/** @param sponsored whether this member of the academy has a sponsor */
@Builder(toBuilder = true)
public record ClanMemberView(
        int handle,
        String name,
        int level,
        int classId,
        boolean female,
        int raceOrdinal,
        int subunit,
        boolean sponsored,
        boolean online) {
    public static ClanMemberView of(ClanMember member) {
        return builder()
                .handle(member.getObjectId())
                .name(member.getName())
                .level(member.getLevel())
                .classId(member.getClassId())
                .female(member.getSex())
                .raceOrdinal(member.getRaceOrdinal())
                .subunit(member.getPledgeType())
                .sponsored(member.getSponsor() != 0)
                .online(member.isKnownOnline())
                .build();
    }
}
