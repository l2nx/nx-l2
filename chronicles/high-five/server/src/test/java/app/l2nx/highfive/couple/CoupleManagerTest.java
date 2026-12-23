/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.couple.repository.CoupleRepository;
import app.l2nx.highfive.couple.repository.CoupleRow;
import app.l2nx.highfive.couple.repository.CouplesAggregate;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CoupleManagerTest {
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final CoupleRepository repository = mock(CoupleRepository.class);
    private final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final CoupleManager manager =
            new CoupleManager(repository, template, new BackgroundQueries(executor::add, mock(TaskScheduler.class)));

    @BeforeEach
    void loadCouples() {
        new IdManager(registry);
        when(repository.findAll())
                .thenReturn(List.of(CoupleRow.builder()
                        .id(1)
                        .firstCharacterId(EntityIds.next())
                        .secondCharacterId(EntityIds.next())
                        .engagedAt(Instant.EPOCH)
                        .build()));
        // The linked save of a test writes through it and leaves nothing linked for the next one.
        final DataAccessStrategy updates = mock(DataAccessStrategy.class);
        when(template.getDataAccessStrategy()).thenReturn(updates);
        when(updates.update(any(), any())).thenReturn(true);
        when(template.insert(any(CoupleRow.class)))
                .thenAnswer(
                        call -> call.<CoupleRow>getArgument(0).toBuilder().id(2).build());
        WorldLoopExtension.runInPass(manager::load);
    }

    private Player single() {
        final UUID id = EntityIds.next();
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(registry.handleOf(id));
        when(player.getCharacterId()).thenReturn(id);
        return player;
    }

    @Nested
    class GetCouples {
        @Test
        void getCouples_shouldBeReadOnly() {
            final Couple couple = mock(Couple.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> manager.getCouples().add(couple)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class CreateCouple {
        @Test
        void createCouple_shouldShowTheCouple_onlyOnceItsRowIsStored() {
            final Player first = single();
            final Player second = single();

            final int before = WorldLoopExtension.callInPass(() -> {
                manager.createCouple(first, second);
                return manager.getCouples().size();
            });
            WorldLoopExtension.drain(executor);

            final Integer actual = WorldLoopExtension.callInPass(() -> {
                final Couple created = manager.getCouple(2);
                return created == null ? null : created.getPlayer2Id();
            });
            assertThat(before).isEqualTo(1);
            assertThat(actual).isEqualTo(second.getObjectId());
        }

        @Test
        void createCouple_shouldRefuseAPartner_whoseEngagementIsBeingStored() {
            final Player first = single();
            final Player second = single();
            final Player rival = single();

            WorldLoopExtension.runInPass(() -> {
                manager.createCouple(first, second);
                manager.createCouple(rival, second);
            });
            WorldLoopExtension.drain(executor);

            verify(template, times(1)).insert(any(CoupleRow.class));
            assertThat(WorldLoopExtension.callInPass(manager::getCouples)).hasSize(2);
        }
    }

    @Nested
    class Marry {
        @Test
        void marry_shouldCommitWithTheMoveThatTakesThePrice() {
            assertThat(linkedWithAPlayer(() -> manager.marry(manager.getCouple(1))))
                    .isTrue();
        }
    }

    /** Whether the couples are saved together with the player whose move changes them. */
    private static boolean linkedWithAPlayer(Runnable change) {
        return WorldLoopExtension.callInPass(() -> {
            WorldPartition.writeBehind().move(() -> {
                WorldPartition.writeBehind().join(EntityIds.next());
                change.run();
            });
            return WorldPartition.writeBehind().isLinked(AggregateIds.named(CouplesAggregate.TYPE));
        });
    }

    @Nested
    class DeleteCouple {
        @Test
        void deleteCouple_shouldCommitWithTheMoveThatTakesTheShare() {
            assertThat(linkedWithAPlayer(() -> manager.deleteCouple(1))).isTrue();
        }

        @Test
        void deleteCouple_shouldEndTheConsentToMarry_soThatTheNextEngagementStartsAnew() {
            final Player first = single();
            final Player second = single();
            try (MockedStatic<World> world = mockStatic(World.class)) {
                world.when(() -> World.getPlayer(first.getObjectId())).thenReturn(first);
                world.when(() -> World.getPlayer(second.getObjectId())).thenReturn(second);
                WorldLoopExtension.runInPass(() -> manager.createCouple(first, second));
                WorldLoopExtension.drain(executor);

                WorldLoopExtension.runInPass(() -> {
                    assertThat(List.of(Couples.partnerOf(first), Couples.partnerOf(second)))
                            .containsExactly(second.getObjectId(), first.getObjectId());
                    Couples.giveVow(first);

                    manager.deleteCouple(2);

                    assertThat(List.of(
                                    Couples.isInCouple(first), Couples.isInCouple(second), Couples.hasGivenVow(first)))
                            .containsOnly(false);
                });
            }
        }
    }
}
