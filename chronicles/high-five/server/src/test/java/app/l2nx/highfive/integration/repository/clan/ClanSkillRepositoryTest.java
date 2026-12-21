/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.clan;

import static app.l2nx.highfive.repository.clan.ClanSkillRepository.CLAN_WIDE;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.clan.ClanSkillRepository;
import app.l2nx.highfive.repository.clan.model.ClanSkill;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ClanSkillRepositoryTest extends RepositoryTest {
    private static final int SKILL_ID = 370;

    private final ClanSkillRepository repository = new ClanSkillRepository(JDBC);

    private static ClanSkill skill(UUID clanId, int level, int pledgeType) {
        return ClanSkill.builder()
                .id(new ClanSkill.Key(clanId, SKILL_ID, pledgeType))
                .skillLevel(level)
                .build();
    }

    @Nested
    class FindAllByClanId {
        @Test
        void findAllByClanId_shouldMapNullPledgeTypeToClanWide() {
            final UUID clanId = insertClan();
            JDBC.sql("""
                INSERT INTO clan_skills (clan_id, skill_id, skill_level, pledge_type)
                VALUES (?, ?, 1, NULL), (?, ?, 2, 0), (?, ?, 3, 100)\
                """)
                    .params(clanId, SKILL_ID, clanId, SKILL_ID, clanId, SKILL_ID)
                    .update();

            assertThat(repository.findAllByClanId(clanId))
                    .containsExactlyInAnyOrder(skill(clanId, 1, CLAN_WIDE), skill(clanId, 2, 0), skill(clanId, 3, 100));
        }
    }

    @Nested
    class Write {
        @Test
        void update_shouldChangeTheLevelOfThatPledgeOnly_whenTheSkillIsStoredForSeveralPledges() {
            final UUID clanId = insertClan();
            repository.insert(List.of(skill(clanId, 1, CLAN_WIDE), skill(clanId, 1, 0), skill(clanId, 1, 100)));

            repository.update(List.of(skill(clanId, 2, CLAN_WIDE), skill(clanId, 3, 100)));

            assertThat(repository.findAllByClanId(clanId))
                    .containsExactlyInAnyOrder(skill(clanId, 2, CLAN_WIDE), skill(clanId, 1, 0), skill(clanId, 3, 100));
        }

        @Test
        void delete_shouldRemoveTheClanWideRow_whenItsPledgeTypeIsStoredAsNull() {
            final UUID clanId = insertClan();
            repository.insert(List.of(skill(clanId, 1, CLAN_WIDE), skill(clanId, 1, 0)));

            repository.delete(List.of(skill(clanId, 1, CLAN_WIDE)));

            assertThat(repository.findAllByClanId(clanId)).containsExactly(skill(clanId, 1, 0));
        }
    }
}
