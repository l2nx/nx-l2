/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.repository.social.model.CharacterRelation;
import app.l2nx.highfive.repository.social.model.RelationType;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FriendshipTest {
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final CharacterRelationRepository relations = mock(CharacterRelationRepository.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final BackgroundQueries queries = new BackgroundQueries(executor::add, mock(TaskScheduler.class));
    private final CharacterRelationsManager manager =
            new CharacterRelationsManager(relations, mock(CharacterRepository.class), queries);
    private final UUID playerId = EntityIds.next();
    private final UUID friendId = EntityIds.next();
    private final Player player = mock(Player.class);
    private final Player friend = mock(Player.class);
    private MockedStatic<World> world;

    @BeforeEach
    void setUp() {
        final IdManager ids = new IdManager(registry);
        new PlayerPersistenceManager(
                mock(CharacterRepository.class),
                mock(CharacterSkillSaveRepository.class),
                mock(CharacterInstanceTimeRepository.class),
                mock(ItemRepository.class),
                mock(WorldMail.class),
                ids,
                registry,
                mock(TransactionTemplate.class),
                queries,
                mock(CharInfoTable.class),
                List.of());
        when(player.getObjectId()).thenReturn(registry.handleOf(playerId));
        when(player.getCharacterId()).thenReturn(playerId);
        when(friend.getObjectId()).thenReturn(registry.handleOf(friendId));
        when(friend.getCharacterId()).thenReturn(friendId);
        world = mockStatic(World.class);
    }

    @AfterEach
    void tearDown() {
        world.close();
    }

    @Nested
    class AddFriendship {
        @Test
        void addFriendship_shouldPutEachCharacterIntoTheMemoryOfTheOther_withoutAWrite() {
            WorldLoopExtension.runInPass(() -> manager.addFriendship(player, friend));

            verify(player).addFriend(friend.getObjectId());
            verify(friend).addFriend(player.getObjectId());
            verifyNoInteractions(relations);
        }
    }

    @Nested
    class RemoveFriendship {
        @Test
        void removeFriendship_shouldTakeTheFriendshipOutOfBothMemories_withoutAWrite_whenBothAreLoaded() {
            world.when(() -> World.getPlayer(friend.getObjectId())).thenReturn(friend);

            WorldLoopExtension.runInPass(() -> manager.removeFriendship(player, friend.getObjectId(), notified -> {}));

            verify(player).removeFriend(friend.getObjectId());
            verify(friend).removeFriend(player.getObjectId());
            verifyNoInteractions(relations);
        }

        @Test
        void removeFriendship_shouldDeleteTheRowOfTheFriendOffTheLoopAsItsWrite_whenTheFriendIsOffline() {
            final InFlightAggregates inFlight = WorldLoopExtension.callInPass(WorldPartition::inFlightAggregates);

            WorldLoopExtension.runInPass(() -> manager.removeFriendship(player, friend.getObjectId(), notified -> {}));

            verify(player).removeFriend(friend.getObjectId());
            verifyNoInteractions(relations);
            assertThat(WorldLoopExtension.callInPass(() -> inFlight.isInFlight(friendId)))
                    .as("friend held for its load")
                    .isTrue();

            executor.forEach(Runnable::run);
            WorldLoopExtension.runInPass(() -> {});

            verify(relations)
                    .deleteById(CharacterRelation.Key.builder()
                            .characterId(friendId)
                            .targetCharacterId(playerId)
                            .relation(RelationType.FRIEND)
                            .build());
            assertThat(WorldLoopExtension.callInPass(() -> inFlight.isInFlight(friendId)))
                    .as("friend held after the delete")
                    .isFalse();
        }
    }
}
