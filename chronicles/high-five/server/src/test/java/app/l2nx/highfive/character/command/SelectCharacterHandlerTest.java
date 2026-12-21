/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.data.xml.SecondaryAuthData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import app.l2nx.highfive.util.FloodProtectors;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SelectCharacterHandlerTest {
    private static final int SLOT = 0;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final CharacterLoader loader = mock(CharacterLoader.class);
    private final SelectCharacterHandler handler = new SelectCharacterHandler(registry, loader);
    private final GameClient client = mock(GameClient.class);
    private final Session session = mock(Session.class);
    private final UUID characterId = EntityIds.next();
    private final SecondaryAuthData secondaryAuth = mock(SecondaryAuthData.class);
    private MockedStatic<SecondaryAuthData> secondaryAuths;

    @BeforeEach
    void setUp() {
        final FloodProtectors flood = mock(FloodProtectors.class);
        when(flood.canSelectCharacter()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(flood);
        when(client.session()).thenReturn(session);
        final CharacterSummary summary = mock(CharacterSummary.class);
        when(summary.objectId()).thenReturn(registry.handleOf(characterId));
        when(client.getCharSelection(SLOT)).thenReturn(summary);
        when(client.getConnectionState()).thenReturn(SessionState.CLOSING);
        secondaryAuths = mockStatic(SecondaryAuthData.class);
        secondaryAuths.when(SecondaryAuthData::getInstance).thenReturn(secondaryAuth);
    }

    @AfterEach
    void tearDown() {
        secondaryAuths.close();
    }

    private static final class FailingOnceWriter implements PartWriter<Integer> {
        private final List<Integer> written = new ArrayList<>();
        private boolean failed;

        @Override
        public List<Integer> insert(List<Integer> rows) {
            return update(rows);
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            if (!failed) {
                failed = true;
                throw new IllegalStateException("database down");
            }
            written.addAll(rows);
            return rows;
        }

        @Override
        public void delete(Collection<Integer> rows) {}
    }

    @Nested
    class Handle {
        @Test
        void handle_shouldSelectNothing_whileTheSecondaryPasswordIsMissing() {
            final SecondaryPasswordAuth password = mock(SecondaryPasswordAuth.class);
            when(secondaryAuth.isEnabled()).thenReturn(true);
            when(client.getSecondaryAuth()).thenReturn(password);

            WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));

            verify(password).openDialog();
            verify(client, never()).getCharSelection(anyInt());
            verifyNoInteractions(loader);
        }

        @Test
        void handle_shouldSelectAtOnce_whenNothingIsInFlight() {
            WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));

            verify(client).getConnectionState();
        }

        @Test
        void handle_shouldWaitForTheValueTransactionInFlight_beforeLoadingTheCharacter() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().tryBegin(characterId);
                handler.handle(client, new SelectCharacter(SLOT));
            });
            verify(client, never()).getConnectionState();

            verify(session).hold();
            verify(session, never()).release();

            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().end(characterId));

            verify(client).getConnectionState();
            verify(client, never()).getPlayer();
            verify(session).release();
        }

        @Test
        void handle_shouldHoldTheSessionAndReleaseIt_whenTheSelectionStartsNoLoad() {
            WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));

            final InOrder order = inOrder(session);
            order.verify(session).hold();
            order.verify(session).release();
        }

        @Test
        void handle_shouldLoadAfterThePreviousPlayerIsSaved_whenItsLogoutSaveIsTriedAgain() {
            final Player previous = mock(Player.class);
            when(previous.getObjectId()).thenReturn(registry.handleOf(characterId));
            final FailingOnceWriter writer = new FailingOnceWriter();
            final List<Integer> writtenAtLoad = new ArrayList<>();
            doAnswer(invocation -> writtenAtLoad.addAll(writer.written))
                    .when(loader)
                    .load(eq(characterId), eq(client), any());
            when(client.getConnectionState()).thenReturn(SessionState.AUTHED);
            new IdManager(registry);
            try (MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class)) {
                punishments.when(PunishmentManager::getInstance).thenReturn(mock(PunishmentManager.class));
                WorldLoopExtension.runInPass(() -> {
                    WorldPartition.writeBehind()
                            .register(CharacterAggregate.builder()
                                    .id(characterId)
                                    .player(previous)
                                    .parts(List.of(new AggregatePart<>(
                                            "test_rows",
                                            Map.of("level", 1),
                                            () -> Map.of("level", 2),
                                            writer,
                                            held -> Map.of("level", 1))))
                                    .build());
                    WorldPartition.loadedCharacters().loaded(characterId, previous);
                    handler.handle(client, new SelectCharacter(SLOT));
                });
                WorldLoopExtension.runInPass(() -> {});
                verify(loader, never()).load(any(), any(), any());
                verify(session, never()).release();

                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                WorldLoopExtension.runInPass(() -> {});

                assertThat(writtenAtLoad).containsExactly(2);
            }
            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.loadedCharacters().find(characterId)))
                    .isEmpty();
        }

        @Test
        void handle_shouldWaitForAnotherLoadOfTheCharacter_beforeSelecting() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().startLoading(characterId);
                handler.handle(client, new SelectCharacter(SLOT));
            });
            verify(client, never()).getConnectionState();

            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loadEnded(characterId));

            verify(client).getConnectionState();
            verify(session).release();
        }
    }
}
