/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.offline;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.repository.offline.model.OfflinePlayPartyMember;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OfflinePlayRepository {
    private static final String SELECT_CHARACTER_IDS =
            "SELECT DISTINCT character_id FROM character_offline_play_settings";
    private static final String SELECT_LEADER_IDS =
            "SELECT DISTINCT leader_character_id FROM character_offline_play_party_members";
    private static final String SELECT_PARTY_MEMBERS = """
        SELECT character_id, distribution_type
        FROM character_offline_play_party_members
        WHERE leader_character_id = ?\
        """;

    private final JdbcClient jdbcClient;
    private final IdentityRegistry registry;

    public List<Integer> findCharacterIds() {
        return jdbcClient
                .sql(SELECT_CHARACTER_IDS)
                .query((rs, rowNum) -> registry.handleOf(rs.getObject("character_id", UUID.class)))
                .list();
    }

    public List<Integer> findPartyLeaderIds() {
        return jdbcClient
                .sql(SELECT_LEADER_IDS)
                .query((rs, rowNum) -> registry.handleOf(rs.getObject("leader_character_id", UUID.class)))
                .list();
    }

    public List<OfflinePlayPartyMember> findPartyMembers(int leaderId) {
        return registry.findId(leaderId)
                .map(id -> jdbcClient
                        .sql(SELECT_PARTY_MEMBERS)
                        .param(id)
                        .query((rs, rowNum) -> OfflinePlayPartyMember.builder()
                                .leaderId(leaderId)
                                .characterId(registry.handleOf(rs.getObject("character_id", UUID.class)))
                                .distributionType(PartyDistributionType.valueOf(rs.getString("distribution_type")))
                                .build())
                        .list())
                .orElse(List.of());
    }
}
