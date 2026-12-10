/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.offline.model;

import app.l2nx.highfive.entity.groups.PartyDistributionType;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("character_offline_play_party_members")
@Builder(toBuilder = true)
public record CharacterOfflinePlayPartyMember(
        @Id UUID characterId, UUID leaderCharacterId, PartyDistributionType distributionType) {}
