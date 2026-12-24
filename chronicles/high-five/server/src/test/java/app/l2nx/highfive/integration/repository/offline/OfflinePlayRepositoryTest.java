/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.offline;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.offline.OfflinePlayRepository;
import app.l2nx.highfive.repository.offline.model.OfflinePlayPartyMember;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class OfflinePlayRepositoryTest extends RepositoryTest {
    private final OfflinePlayRepository repository = new OfflinePlayRepository(JDBC, registry);

    @Nested
    class FindCharacterIds {
        @Test
        void findCharacterIds_shouldReturnEachCharacterOnce() {
            final UUID character = insertCharacter();
            insertEntry(character, "PLAYING", null);
            insertEntry(character, "ACTIVE_SOULSHOT", 1835);

            final List<Integer> actual = repository.findCharacterIds();

            final int expected = registry.handleOf(character);
            assertThat(actual).filteredOn(id -> id == expected).containsExactly(expected);
        }
    }

    @Nested
    class FindPartyLeaderIds {
        @Test
        void findPartyLeaderIds_shouldReturnEachLeaderOnce() {
            final UUID leader = insertCharacter();
            insertPartyMember(leader, insertCharacter(), "RANDOM");
            insertPartyMember(leader, insertCharacter(), "RANDOM");

            final List<Integer> actual = repository.findPartyLeaderIds();

            final int expected = registry.handleOf(leader);
            assertThat(actual).filteredOn(id -> id == expected).containsExactly(expected);
        }
    }

    @Nested
    class FindPartyMembers {
        @Test
        void findPartyMembers_shouldReturnMembersOfThatLeader() {
            final UUID leader = insertCharacter();
            final UUID member = insertCharacter();
            insertPartyMember(leader, member, "BY_TURN_INCLUDING_SPOIL");
            insertPartyMember(insertCharacter(), insertCharacter(), "RANDOM");

            final List<OfflinePlayPartyMember> actual = repository.findPartyMembers(registry.handleOf(leader));

            assertThat(actual)
                    .containsExactly(new OfflinePlayPartyMember(
                            registry.handleOf(leader),
                            registry.handleOf(member),
                            PartyDistributionType.BY_TURN_INCLUDING_SPOIL));
        }
    }

    private static void insertEntry(UUID character, String type, Integer targetId) {
        JDBC.sql("INSERT INTO character_offline_play_settings (character_id, entry_type, target_id) VALUES (?, ?, ?)")
                .param(character)
                .param(type)
                .param(targetId)
                .update();
    }

    private static void insertPartyMember(UUID leader, UUID member, String distributionType) {
        JDBC.sql("""
            INSERT INTO character_offline_play_party_members (leader_character_id, character_id, distribution_type)
            VALUES (?, ?, ?)\
            """).param(leader).param(member).param(distributionType).update();
    }
}
