/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.CharacterLoaderAccess;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.character.repository.CharacterParts;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.henna.repository.CharacterHenna;
import app.l2nx.highfive.henna.repository.CharacterHennaRepository;
import app.l2nx.highfive.henna.repository.HennaTable;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlayPartyMember;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlaySetting;
import app.l2nx.highfive.repository.offline.model.OfflinePlayEntryType;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;

class CharacterLoaderReadTest extends RepositoryTest {
    private final HennaTable hennas =
            new HennaTable(SpringDataJdbc.over(DATA_SOURCE).repository(CharacterHennaRepository.class));
    private final ManualGameClock clock = new ManualGameClock(NOW, ZoneOffset.UTC);
    private final CharacterLoader loader = new CharacterLoader(
            StoredCharacterRepositories.of(JDBC, JDBC_TEMPLATE, registry, hennas),
            mock(CharacterParts.class),
            registry,
            mock(CharInfoTable.class),
            new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)),
            new DataSourceTransactionManager(DATA_SOURCE),
            clock);

    private static String status(UUID id) {
        return JDBC.sql("SELECT online_status FROM characters WHERE id = ?")
                .param(id)
                .query(String.class)
                .single();
    }

    private static OffsetDateTime lastAccess(UUID id) {
        return JDBC.sql("SELECT last_access_at FROM characters WHERE id = ?")
                .param(id)
                .query(OffsetDateTime.class)
                .single();
    }

    @Nested
    class ReadAndMarkOnline {
        @Test
        void readAndMarkOnline_shouldGiveTheRowsAndCommitTheOnlineMark() {
            final UUID id = insertCharacter();
            clock.advance(Duration.ofSeconds(5));

            assertThat(CharacterLoaderAccess.readAndMarkOnline(loader, id).characterId())
                    .isEqualTo(id);

            assertThat(status(id)).isEqualTo("ONLINE");
            assertThat(lastAccess(id)).isEqualTo(JdbcTimes.utc(NOW.plusSeconds(5)));
        }

        @Test
        void readAndMarkOnline_shouldFail_whenTheCharacterHasNoRow() {
            final UUID missing = UUID.randomUUID();

            assertThatThrownBy(() -> CharacterLoaderAccess.readAndMarkOnline(loader, missing))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(missing.toString());
        }
    }

    @Nested
    class MarkOffline {
        @Test
        void markOffline_shouldCommitTheOfflineMark() {
            final UUID id = insertCharacter();
            CharacterLoaderAccess.readAndMarkOnline(loader, id);

            CharacterLoaderAccess.markOffline(loader, id);

            assertThat(status(id)).isEqualTo("OFFLINE");
        }
    }

    @Nested
    class Read {
        @Test
        void read_shouldGiveTheRowsWithoutTheOnlineMark() {
            final UUID id = insertCharacter();

            assertThat(loader.read(id)).isPresent();
            assertThat(status(id)).isEqualTo("OFFLINE");
        }

        @Test
        void read_shouldBeEmpty_whenTheCharacterHasNoRow() {
            assertThat(loader.read(UUID.randomUUID())).isEmpty();
        }

        @Test
        void read_shouldGiveTheClassRowsOfEveryClass() {
            final UUID id = insertCharacter();
            JDBC.sql("""
                INSERT INTO character_subclasses (character_id, class_index, class_id, exp, sp, class_level)
                VALUES (?, 1, 12, 0, 0, 40)\
                """).param(id).update();
            JDBC.sql("""
                INSERT INTO character_skills (character_id, class_index, skill_id, skill_level)
                VALUES (?, 0, 3, 1), (?, 1, 1177, 5)\
                """).params(id, id).update();
            JDBC.sql("""
                INSERT INTO character_skill_saves (
                    character_id, class_index, skill_id, skill_level, restore_type, ends_at_game_ms,
                    tick_origin_game_ms, frozen_at_game_ms, buff_order)
                VALUES (?, 0, 1040, 3, 'EFFECT', 9000060000, 9000000000, NULL, 1),
                       (?, 1, 1068, 2, 'EFFECT', 8000030000, 8000000000, 8000000000, 1)\
                """).params(id, id).update();
            JDBC.sql("""
                INSERT INTO character_shortcuts (character_id, class_index, page, slot, shortcut_type, target_id)
                VALUES (?, 0, 0, 1, 'ACTION', 2), (?, 1, 0, 2, 'ACTION', 3)\
                """).params(id, id).update();
            JDBC.sql("""
                INSERT INTO character_hennas (character_id, class_index, slot, henna_id)
                VALUES (?, 0, 1, 10), (?, 1, 2, 20)\
                """).params(id, id).update();
            JDBC.sql("""
                INSERT INTO character_summon_skill_saves (
                    character_id, class_index, summon_skill_id, skill_id, skill_level, remaining_ms, buff_index)
                VALUES (?, 1, 1129, 1040, 3, 60000, 1)\
                """).param(id).update();

            final StoredCharacter actual = loader.read(id).orElseThrow();

            assertThat(actual.skills())
                    .containsOnlyKeys(0, 1)
                    .satisfies(skills -> assertThat(skills.get(1))
                            .extracting(skill -> skill.id().skillId())
                            .containsExactly(1177));
            assertThat(actual.skillSaves()).containsOnlyKeys(0, 1);
            assertThat(actual.skillSaves().get(1))
                    .extracting(save -> save.id().skillId())
                    .containsExactly(1068);
            assertThat(actual.shortcuts().get(1))
                    .extracting(CharacterShortcut::targetId)
                    .containsExactly(3);
            assertThat(actual.ofSlices().of(hennas))
                    .extracting(row -> row.id().classIndex(), CharacterHenna::hennaId)
                    .containsExactly(tuple(0, 10), tuple(1, 20));
            assertThat(actual.summonSkillSaves())
                    .extracting(
                            save -> save.id().classIndex(),
                            save -> save.id().summonSkillId(),
                            save -> save.id().skillId())
                    .containsExactly(tuple(1, 1129, 1040));
        }

        @Test
        void read_shouldGiveTheServitorsInstanceTimesRebirthAndOfflineRows() {
            final UUID id = insertCharacter();
            final UUID sword = insertItem(id, 6_579, 1);
            final Instant reenterAt = NOW.plusSeconds(3_600);
            JDBC.sql("""
                INSERT INTO character_summons (character_id, summon_skill_id, current_hp, current_mp, life_remaining_ms)
                VALUES (?, 1129, 300, 100, 60000)\
                """).param(id).update();
            JDBC.sql("""
                INSERT INTO character_instance_times (character_id, instance_template_id, reenter_at)
                VALUES (?, 80, ?)\
                """).params(id, JdbcTimes.utc(reenterAt)).update();
            JDBC.sql("INSERT INTO character_rebirths (character_id, rebirth_count) VALUES (?, 2)")
                    .param(id)
                    .update();
            JDBC.sql("""
                INSERT INTO character_offline_trades (character_id, started_at, store_type, title)
                VALUES (?, ?, 'SELL', 'Swords')\
                """).params(id, JdbcTimes.utc(NOW)).update();
            JDBC.sql("""
                INSERT INTO character_offline_trade_items (character_id, item_id, item_count, price, sort_order)
                VALUES (?, ?, 1, 500, 1)\
                """).params(id, sword).update();
            JDBC.sql("""
                INSERT INTO character_offline_play_settings (character_id, entry_type, target_id)
                VALUES (?, 'AUTO_SKILL', 1177), (?, 'CUSTOM_AUTO_POTION_SYSTEM', NULL)\
                """).params(id, id).update();
            final UUID leader = insertCharacter();
            JDBC.sql("""
                INSERT INTO character_offline_play_party_members (character_id, leader_character_id, distribution_type)
                VALUES (?, ?, 'RANDOM')\
                """).params(id, leader).update();
            registry.handleOf(id);
            final int allocatedBefore = registry.allocatedCount();

            final StoredCharacter actual = loader.read(id).orElseThrow();

            assertThat(actual.summons())
                    .extracting(summon -> summon.id().summonSkillId(), CharacterSummon::lifeRemainingMs)
                    .containsExactly(tuple(1129, 60_000L));
            assertThat(actual.instanceTimes()).containsExactly(Map.entry(80, reenterAt));
            assertThat(actual.rebirthCount()).isEqualTo(2);
            assertThat(actual.offlineTrade().title()).isEqualTo("Swords");
            assertThat(actual.offlineTradeItems())
                    .extracting(item -> item.id().itemId(), OfflineTradeItem::price)
                    .containsExactly(tuple(sword, 500L));
            assertThat(actual.offlinePlaySettings())
                    .containsExactly(
                            new CharacterOfflinePlaySetting(CharacterOfflinePlaySetting.Key.builder()
                                    .characterId(id)
                                    .entryType(OfflinePlayEntryType.AUTO_SKILL)
                                    .targetId(1177)
                                    .build()),
                            new CharacterOfflinePlaySetting(CharacterOfflinePlaySetting.Key.builder()
                                    .characterId(id)
                                    .entryType(OfflinePlayEntryType.CUSTOM_AUTO_POTION_SYSTEM)
                                    .targetId(null)
                                    .build()));
            assertThat(actual.offlinePlayPartyMember())
                    .isEqualTo(CharacterOfflinePlayPartyMember.builder()
                            .characterId(id)
                            .leaderCharacterId(leader)
                            .distributionType(PartyDistributionType.RANDOM)
                            .build());
            assertThat(registry.allocatedCount())
                    .as("item handles come on the loop")
                    .isEqualTo(allocatedBefore);
        }
    }
}
