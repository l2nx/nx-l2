/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.query.OwnerQueries;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AccountStates;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.account.AccountHardwareRepository;
import app.l2nx.highfive.repository.account.AccountPrimePointsRepository;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import app.l2nx.highfive.script.repository.CharacterScriptValueRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AccountValuesTest {
    private static final CharacterValue AGAIN_AT = CharacterValue.named("AccountValuesTest", "againAt");
    private static final long OF_THE_OTHER = 500;

    private final OwnerQueries queries = mock(OwnerQueries.class);
    private final AccountValues values = new AccountValues(mock(CharacterScriptValueRepository.class), queries);
    private final UUID account = EntityIds.next();

    @BeforeEach
    void serveAccounts() {
        new AccountStates(
                mock(JdbcAggregateOperations.class),
                mock(AccountPrimePointsRepository.class),
                mock(AccountHardwareRepository.class));
    }

    private static Player loaded(UUID account, long againAt) {
        final Player character = mock(Player.class);
        when(character.getAccountId()).thenReturn(account);
        WorldLoopExtension.runInPass(() -> {
            WorldPartition.loadedGameAccounts().attach(character, account, StoredAccount.NONE);
            AGAIN_AT.set(character, againAt);
        });
        return character;
    }

    @Nested
    class FindStored {
        private static final int ASKING = 7;

        private final List<Long> results = new ArrayList<>();
        /** Tells what is stored, as the database does on a later pass. */
        private Consumer<Long> answer;

        private MockedStatic<World> world;
        private Player asking;

        @BeforeEach
        void setUp() {
            doAnswer(call -> {
                        answer = call.getArgument(3);
                        return null;
                    })
                    .when(queries)
                    .run(any(), any(), any(), any(), any());
            asking = loaded(account, 0);
            when(asking.getObjectId()).thenReturn(ASKING);
            world = mockStatic(World.class);
            world.when(() -> World.getPlayer(ASKING)).thenReturn(asking);
        }

        @AfterEach
        void tearDown() {
            world.close();
        }

        @ParameterizedTest
        @CsvSource({"100, 500", "900, 900"})
        void result_shouldTakeInACharacterThatWasLoadedAtTheQuestionAndHasLeftSince(long stored, long expected) {
            final Player other = loaded(account, 0);

            WorldLoopExtension.runInPass(() -> values.findStored(asking, AGAIN_AT, results::add));
            WorldLoopExtension.runInPass(() -> {
                AGAIN_AT.set(other, OF_THE_OTHER);
                WorldPartition.loadedGameAccounts().detach(other, account);
            });
            WorldLoopExtension.runInPass(() -> answer.accept(stored));

            assertThat(results).containsExactly(expected);
        }

        @Test
        void result_shouldNotBeTold_whenThePlayerHasLeftMeanwhile() {
            WorldLoopExtension.runInPass(() -> values.findStored(asking, AGAIN_AT, results::add));
            world.when(() -> World.getPlayer(ASKING)).thenReturn(null);

            WorldLoopExtension.runInPass(() -> answer.accept(100L));

            assertThat(results).isEmpty();
        }
    }

    @Nested
    class Latest {
        /** The other character is loaded and not in the world: it has left, and its last save is still to come. */
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "another character of the account has a later one, true, 100, 500",
            "the stored one is the latest, true, 900, 900",
            "only a stranger has a later one, false, 100, 100"
        })
        void latest_shouldBeTheLatestOfTheStoredAndOfTheLoadedCharactersOfTheAccount(
                String why, boolean ofTheAccount, long stored, long expected) {
            final Player asking = loaded(account, 0);
            loaded(ofTheAccount ? account : EntityIds.next(), OF_THE_OTHER);

            final long actual = WorldLoopExtension.callInPass(() -> values.latest(asking, AGAIN_AT, stored));

            assertThat(actual).isEqualTo(expected);
        }
    }
}
