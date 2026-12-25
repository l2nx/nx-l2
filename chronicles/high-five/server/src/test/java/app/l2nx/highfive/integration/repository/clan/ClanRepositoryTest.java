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
package app.l2nx.highfive.integration.repository.clan;

import static app.l2nx.highfive.integration.repository.clan.ClanFixtures.clanName;
import static app.l2nx.highfive.integration.repository.clan.ClanFixtures.count;
import static app.l2nx.highfive.integration.repository.clan.ClanFixtures.insertAuctionBid;
import static app.l2nx.highfive.integration.repository.clan.ClanFixtures.insertCrest;
import static app.l2nx.highfive.integration.repository.clan.ClanFixtures.joinClan;
import static app.l2nx.highfive.integration.repository.clan.ClanFixtures.setAlliance;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ClanRepositoryTest extends RepositoryTest {
    private static final Instant PENALTY_END = NOW.plus(Duration.ofDays(1));
    private static final Instant CHARACTER_PENALTY_END = NOW.plus(Duration.ofDays(2));
    private static final Instant DISSOLVING_END = NOW.plus(Duration.ofDays(3));
    private static final Instant HALL_SALE_BAN_END = NOW.plus(Duration.ofDays(4));
    private static final Instant DISSOLUTION_BAN_END = NOW.plus(Duration.ofDays(5));

    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final ClanRepository repository = DATA.repository(ClanRepository.class);

    private boolean isNull(UUID clanId, String column) {
        return JDBC.sql("SELECT " + column + " IS NULL FROM clans WHERE id = ?")
                .param(clanId)
                .query(Boolean.class)
                .single();
    }

    private <T> T column(UUID clanId, String column, Class<T> type) {
        return JDBC.sql("SELECT " + column + " FROM clans WHERE id = ?")
                .param(clanId)
                .query(type)
                .single();
    }

    @Nested
    class FindById {
        @Test
        void findById_shouldMapEveryColumn_whenAllAreSet() {
            final UUID clanId = insertClan();
            final UUID allyId = insertClan();
            final UUID newLeaderId = insertCharacter();
            final int crestId = insertCrest(JDBC);
            final int largeCrestId = insertCrest(JDBC);
            final int allyCrestId = insertCrest(JDBC);
            final int clanHallId = insertAuctionBid(JDBC, clanId, NOW);
            JDBC.sql("""
                UPDATE clans
                SET clan_level = 5, reputation_score = -10, blood_alliance_count = 2, blood_oath_count = 3,
                    new_leader_character_id = ?, ally_clan_id = ?, ally_name = 'Ally',
                    crest_id = ?, crest_large_id = ?, ally_crest_id = ?, bid_clan_hall_id = ?,
                    ally_penalty_ends_at = ?, ally_penalty_type = 3,
                    character_penalty_ends_at = ?, dissolving_ends_at = ?, dissolution_ban_ends_at = ?,
                    hall_sale_ban_ends_at = ?
                WHERE id = ?\
                """)
                    .param(newLeaderId)
                    .param(allyId)
                    .param(crestId)
                    .param(largeCrestId)
                    .param(allyCrestId)
                    .param(clanHallId)
                    .param(JdbcTimes.utc(PENALTY_END))
                    .param(JdbcTimes.utc(CHARACTER_PENALTY_END))
                    .param(JdbcTimes.utc(DISSOLVING_END))
                    .param(JdbcTimes.utc(DISSOLUTION_BAN_END))
                    .param(JdbcTimes.utc(HALL_SALE_BAN_END))
                    .param(clanId)
                    .update();

            final ClanRow actual = repository.findById(clanId).orElseThrow();

            assertThat(actual)
                    .isEqualTo(ClanRow.builder()
                            .id(clanId)
                            .name(clanName(JDBC, clanId))
                            .clanLevel(5)
                            .reputationScore(-10)
                            .bloodAllianceCount(2)
                            .bloodOathCount(3)
                            .leaderCharacterId(column(clanId, "leader_character_id", UUID.class))
                            .newLeaderCharacterId(newLeaderId)
                            .allyClanId(allyId)
                            .allyName("Ally")
                            .crestId(crestId)
                            .crestLargeId(largeCrestId)
                            .allyCrestId(allyCrestId)
                            .bidClanHallId(clanHallId)
                            .allyPenaltyEndsAt(PENALTY_END)
                            .allyPenaltyType(3)
                            .characterPenaltyEndsAt(CHARACTER_PENALTY_END)
                            .dissolvingEndsAt(DISSOLVING_END)
                            .dissolutionBanEndsAt(DISSOLUTION_BAN_END)
                            .hallSaleBanEndsAt(HALL_SALE_BAN_END)
                            .build());
        }
    }

    @Nested
    class ClearAllianceLeftovers {
        @Test
        void clearAllianceLeftovers_shouldClearNameAndCrest_whenAllianceLeaderWasDeleted() {
            final UUID leaderClanId = insertClan();
            final UUID memberClanId = insertClan();
            final UUID otherAllianceClanId = insertClan();
            setAlliance(JDBC, memberClanId, leaderClanId, "Gone");
            setAlliance(JDBC, otherAllianceClanId, otherAllianceClanId, "Kept");
            JDBC.sql("UPDATE clans SET ally_crest_id = ? WHERE id = ?")
                    .param(insertCrest(JDBC))
                    .param(memberClanId)
                    .update();
            JDBC.sql("DELETE FROM clans WHERE id = ?").param(leaderClanId).update();

            assertThat(repository.clearAllianceLeftovers()).isPositive();

            assertThat(isNull(memberClanId, "ally_name")).isTrue();
            assertThat(isNull(memberClanId, "ally_crest_id")).isTrue();
            assertThat(column(otherAllianceClanId, "ally_name", String.class)).isEqualTo("Kept");
        }
    }

    @Nested
    class Delete {
        @Test
        void delete_shouldRemoveClanWithItsRowsAndKeepMembers() {
            final UUID clanId = insertClan();
            final UUID enemyClanId = insertClan();
            final UUID memberId = insertCharacter();
            joinClan(JDBC, memberId, clanId);
            JDBC.sql("INSERT INTO clan_notices (clan_id, enabled, notice) VALUES (?, true, 'hi')")
                    .param(clanId)
                    .update();
            JDBC.sql("INSERT INTO clan_rank_privileges (clan_id, power_grade, privilege_mask) VALUES (?, 1, 7)")
                    .param(clanId)
                    .update();
            JDBC.sql("INSERT INTO clan_skills (clan_id, skill_id, skill_level) VALUES (?, 370, 1)")
                    .param(clanId)
                    .update();
            JDBC.sql("INSERT INTO clan_subpledges (clan_id, pledge_type, name) VALUES (?, -1, 'Academy')")
                    .param(clanId)
                    .update();
            JDBC.sql("INSERT INTO clan_wars (clan_id, enemy_clan_id) VALUES (?, ?), (?, ?)")
                    .param(clanId)
                    .param(enemyClanId)
                    .param(enemyClanId)
                    .param(clanId)
                    .update();

            repository.deleteById(clanId);

            assertThat(JDBC.sql("SELECT count(*) FROM clans WHERE id = ?")
                            .param(clanId)
                            .query(Long.class)
                            .single())
                    .isZero();
            for (String table :
                    new String[] {"clan_notices", "clan_rank_privileges", "clan_skills", "clan_subpledges", "clan_wars"
                    }) {
                assertThat(count(JDBC, table, clanId)).as(table).isZero();
            }
            assertThat(JDBC.sql("SELECT count(*) FROM clan_wars WHERE enemy_clan_id = ?")
                            .param(clanId)
                            .query(Long.class)
                            .single())
                    .isZero();
            assertThat(JDBC.sql("SELECT clan_id IS NULL FROM characters WHERE id = ?")
                            .param(memberId)
                            .query(Boolean.class)
                            .single())
                    .isTrue();
        }
    }
}
