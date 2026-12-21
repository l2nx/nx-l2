/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.world;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.repository.world.PunishmentRepository;
import app.l2nx.highfive.repository.world.model.Punishment;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PunishmentRepositoryTest extends RepositoryTest {
    private final PunishmentRepository repository = new PunishmentRepository(JDBC, registry);

    private static Punishment.PunishmentBuilder punishment(PunishmentAffect affect) {
        return Punishment.builder()
                .id(EntityIds.next())
                .affect(affect)
                .type(PunishmentType.CHAT_BAN)
                .expiration(NOW)
                .reason("Spam")
                .punishedBy("GM");
    }

    private Punishment find(UUID id) {
        return repository.findAll().stream()
                .filter(row -> row.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    @Nested
    class Insert {
        @Test
        void insert_shouldStoreCharacterUuid_whenAffectIsCharacter() {
            final UUID character = insertCharacter();
            final Punishment punishment = punishment(PunishmentAffect.CHARACTER)
                    .characterId(registry.handleOf(character))
                    .build();

            repository.insert(punishment);

            assertThat(JDBC.sql("SELECT character_id FROM punishments WHERE id = ?")
                            .param(punishment.id())
                            .query(UUID.class)
                            .single())
                    .isEqualTo(character);
        }

        @Test
        void insert_shouldStoreNullExpirationAndReason_whenPermanentWithBlankReason() {
            final Punishment punishment = punishment(PunishmentAffect.HWID)
                    .hwid("00-11-22-33-44-55")
                    .expiration(null)
                    .reason(" ")
                    .build();

            repository.insert(punishment);

            assertThat(JDBC.sql("SELECT expires_at IS NULL AND reason IS NULL FROM punishments WHERE id = ?")
                            .param(punishment.id())
                            .query(Boolean.class)
                            .single())
                    .isTrue();
        }

        @Test
        void insert_shouldKeepOneRow_whenTheSamePunishmentIsInsertedAgain() {
            final Punishment punishment =
                    punishment(PunishmentAffect.IP).ip("10.0.0.9").build();
            repository.insert(punishment);

            repository.insert(punishment);

            assertThat(JDBC.sql("SELECT count(*) FROM punishments WHERE id = ?")
                            .param(punishment.id())
                            .query(Integer.class)
                            .single())
                    .isOne();
        }
    }

    @Nested
    class FindAll {
        @Test
        void findAll_shouldReturnTypedTargets_whenEachAffectIsStored() {
            final UUID account = EntityIds.next();
            final UUID character = insertCharacter();
            final Punishment accountBan = punishment(PunishmentAffect.ACCOUNT)
                    .accountId(account)
                    .type(PunishmentType.BAN)
                    .build();
            final Punishment characterJail = punishment(PunishmentAffect.CHARACTER)
                    .characterId(registry.handleOf(character))
                    .type(PunishmentType.JAIL)
                    .expiration(null)
                    .build();
            final Punishment ipBan =
                    punishment(PunishmentAffect.IP).ip("10.0.0.7").reason(null).build();
            repository.insert(accountBan);
            repository.insert(characterJail);
            repository.insert(ipBan);

            assertThat(find(accountBan.id())).isEqualTo(accountBan);
            assertThat(find(characterJail.id())).isEqualTo(characterJail);
            assertThat(find(ipBan.id())).isEqualTo(ipBan);
        }
    }

    @Nested
    class UpdateExpiration {
        @Test
        void updateExpiration_shouldSetEndTime_whenPunishmentEndsEarly() {
            final Punishment punishment = punishment(PunishmentAffect.IP)
                    .ip("10.0.0.8")
                    .expiration(null)
                    .build();
            repository.insert(punishment);
            final Instant end = NOW.plusSeconds(30);

            repository.updateExpiration(punishment.id(), end);

            assertThat(find(punishment.id()).expiration()).isEqualTo(end);
        }
    }
}
