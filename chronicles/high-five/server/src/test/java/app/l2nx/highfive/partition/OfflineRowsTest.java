/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OfflineRowsTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final UUID characterId = EntityIds.next();
    private final Player player = mock(Player.class);
    private int handle;

    @BeforeEach
    void setUp() {
        new IdManager(registry);
        handle = registry.handleOf(characterId);
    }

    @Nested
    class WhenSettled {
        @Test
        void whenSettled_shouldDecideAtOnce_whenTheCharacterIsNotBusy() {
            final List<String> ran = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> OfflineRows.whenSettled(handle, () -> ran.add("decided")));

            assertThat(ran).containsExactly("decided");
        }

        @Test
        void whenSettled_shouldDecideAfterWorldEntry_whenTheCharacterIsLoading() {
            final List<String> ran = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().startLoading(characterId);
                OfflineRows.whenSettled(handle, () -> ran.add("decided"));
                WorldPartition.loadedCharacters().loaded(characterId, player);
                WorldPartition.loadedCharacters().loadEnded(characterId);
            });
            assertThat(ran).isEmpty();

            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().entered(characterId, player));

            assertThat(ran).containsExactly("decided");
        }
    }

    @Nested
    class WhenInWorld {
        @Test
        void whenInWorld_shouldRunForAPlayerWhoWasStillLoading_onceTheyEnter() {
            when(player.getObjectId()).thenReturn(handle);
            when(player.isPlayer()).thenReturn(true);
            final List<Player> reached = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().startLoading(characterId);
                OfflineRows.whenInWorld(handle, reached::add);
                WorldPartition.loadedCharacters().loaded(characterId, player);
                WorldPartition.loadedCharacters().loadEnded(characterId);
            });
            final List<Player> beforeTheEntry = List.copyOf(reached);

            WorldLoopExtension.runInPass(() -> {
                World.addObject(player);
                try {
                    WorldPartition.loadedCharacters().entered(characterId, player);
                } finally {
                    World.removeObject(player);
                }
            });

            assertThat(beforeTheEntry).isEmpty();
            assertThat(reached).containsExactly(player);
        }

        @Test
        void whenInWorld_shouldDoNothing_forAnOfflineCharacter() {
            final List<Player> reached = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> OfflineRows.whenInWorld(handle, reached::add));

            assertThat(reached).isEmpty();
        }
    }

    @Nested
    class IsLoaded {
        @Test
        void isLoaded_shouldBeTrue_whileTheCharacterIsLoadingOrBuilt() {
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().startLoading(characterId));
            assertThat(WorldLoopExtension.callInPass(() -> OfflineRows.isLoaded(handle)))
                    .as("loading")
                    .isTrue();

            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                WorldPartition.loadedCharacters().loadEnded(characterId);
                WorldPartition.loadedCharacters().entered(characterId, player);
            });
            assertThat(WorldLoopExtension.callInPass(() -> OfflineRows.isLoaded(handle)))
                    .as("in memory, settled")
                    .isTrue();

            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().release(characterId, player));
            assertThat(WorldLoopExtension.callInPass(() -> OfflineRows.isLoaded(handle)))
                    .as("released")
                    .isFalse();
        }
    }

    @Nested
    class WriteForEverybody {
        private final List<Runnable> statements = new ArrayList<>();

        @Test
        void writeForEverybody_shouldBeginTheNextStatement_onlyAfterTheAnswerOfTheFirst() {
            WorldLoopExtension.runInPass(() -> {
                OfflineRows.writeForEverybody(statements::add);
                OfflineRows.writeForEverybody(statements::add);
            });
            assertThat(statements).hasSize(1);

            WorldLoopExtension.runInPass(statements.getFirst());
            assertThat(statements).hasSize(2);

            WorldLoopExtension.runInPass(statements.getLast());
            assertThat(isUnderWay()).isFalse();
        }

        @Test
        void writeForEverybody_shouldLetEverybodyIn_whenTheStatementCouldNotBegin() {
            WorldLoopExtension.runInPass(() -> assertThatThrownBy(() -> OfflineRows.writeForEverybody(_ -> {
                        throw new IllegalStateException("thrown by the test");
                    }))
                    .isInstanceOf(IllegalStateException.class));

            assertThat(isUnderWay()).isFalse();
        }

        private static boolean isUnderWay() {
            return WorldLoopExtension.callInPass(
                    () -> WorldPartition.inFlightAggregates().isInFlight(OfflineRows.OF_EVERYBODY));
        }
    }
}
