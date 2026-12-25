/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.CharacterValues;
import app.l2nx.highfive.script.repository.CharacterScriptValueRepository;
import app.l2nx.highfive.script.repository.CharacterScriptValueTable;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CharacterScriptValueTableTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final CharacterValue AGAIN_AT = CharacterValue.named("Fair", "againAt");
    private static final CharacterValue VISITS = CharacterValue.named("Fair", "visits");
    private static final CharacterValue VISITS_OF_ANOTHER = CharacterValue.named("Circus", "visits");

    private final CharacterScriptValueTable table =
            new CharacterScriptValueTable(DATA.repository(CharacterScriptValueRepository.class));
    private final PlayerLifecycle values = new CharacterValues(table);
    private final UUID characterId = insertCharacter();

    private Player load() {
        final Player player = mock(Player.class);
        when(player.getCharacterId()).thenReturn(characterId);
        values.loaded(player, SavedRows.read(List.of(table), characterId));
        return player;
    }

    @Test
    void values_shouldComeBackAsTheyWereSaved_eachUnderItsScript() {
        WorldLoopExtension.runInPass(() -> {
            final Player player = load();
            AGAIN_AT.set(player, 1_798_099_200_000L);
            VISITS.set(player, 3);
            VISITS_OF_ANOTHER.set(player, -1);
            DATA.template().insertAll(table.rows(player));

            final Player loaded = load();

            assertThat(List.of(AGAIN_AT.of(loaded), VISITS.of(loaded), VISITS_OF_ANOTHER.of(loaded)))
                    .containsExactly(1_798_099_200_000L, 3L, -1L);
            assertThat(table.rows(loaded)).containsExactlyInAnyOrderElementsOf(table.read(characterId));
        });
    }

    @Test
    void latestOfAccount_shouldBeTheHighestOfItsCharacters_andOfNobodyElse() {
        final CharacterScriptValueRepository repository = DATA.repository(CharacterScriptValueRepository.class);
        final UUID accountId = JDBC.sql("SELECT account_id FROM characters WHERE id = ?")
                .param(characterId)
                .query(UUID.class)
                .single();
        assertThat(repository.findLatestOfAccount(accountId, "Fair", "againAt")).isZero();
        final UUID second = insertCharacter();
        final UUID stranger = insertCharacter();
        JDBC.sql("UPDATE characters SET account_id = ? WHERE id = ?")
                .params(accountId, second)
                .update();
        store(characterId, "Fair", "againAt", 5);
        store(second, "Fair", "againAt", 7);
        store(second, "Fair", "visits", 90);
        store(second, "Circus", "againAt", 91);
        store(stranger, "Fair", "againAt", 92);

        assertThat(repository.findLatestOfAccount(accountId, "Fair", "againAt")).isEqualTo(7);
    }

    private static void store(UUID characterId, String script, String name, long value) {
        JDBC.sql("INSERT INTO character_script_values (character_id, script, name, value) VALUES (?, ?, ?, ?)")
                .params(characterId, script, name, value)
                .update();
    }

    @Test
    void value_shouldHaveNoRow_whenItIsZero() {
        WorldLoopExtension.runInPass(() -> {
            final Player player = load();
            assertThat(VISITS.of(player)).as("never set").isZero();
            VISITS.set(player, 1);
            VISITS.set(player, 0);

            assertThat(VISITS.of(player)).isZero();
            assertThat(table.rows(player)).isEmpty();
        });
    }

    /** A save asks for the rows only when the state is another object. */
    @Test
    void state_shouldBeTheSame_whenAValueIsSetToWhatItIs() {
        WorldLoopExtension.runInPass(() -> {
            final Player player = load();
            VISITS.set(player, 2);
            final Object before = table.state(player);

            VISITS.set(player, 2);
            assertThat(table.state(player)).isSameAs(before);

            VISITS.set(player, 3);
            assertThat(table.state(player)).isNotSameAs(before);
        });
    }
}
