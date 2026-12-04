/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.value.ValueOutcomeHandler;
import app.l2nx.engine.core.persistence.value.ValueTransaction;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.persistence.value.ValueTransactionType;
import app.l2nx.engine.mail.MailService;
import app.l2nx.engine.mail.MailSettings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mail.repository.ItemTemplatePurge;
import app.l2nx.highfive.mail.repository.MailItemRepository;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.scheduling.TaskScheduler;

@Execution(ExecutionMode.SAME_THREAD)
class WorldMailTest {
    private static final Executor LOOP = Runnable::run;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final MailService mailService = mock(MailService.class);
    private final WorldMailParticipants participants = mock(WorldMailParticipants.class);
    private final ValueTransactionSubmitter submitter = mock(ValueTransactionSubmitter.class);
    private final MailItemRepository mailItems = mock(MailItemRepository.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final UUID characterId = EntityIds.next();
    private final int handle = registry.handleOf(characterId);
    private final Player player = mock(Player.class);
    private final List<Boolean> answers = new ArrayList<>();
    private MockedStatic<World> world;

    @BeforeEach
    void setUp() {
        when(participants.loop()).thenReturn(LOOP);
        when(player.getObjectId()).thenReturn(handle);
        world = mockStatic(World.class);
        world.when(() -> World.getPlayer(handle)).thenReturn(player);
    }

    @AfterEach
    void tearDown() {
        world.close();
    }

    private WorldMail worldMail() {
        return new WorldMail(
                mailService, MailSettings.defaults(), participants, registry, submitter, mailItems, scheduler);
    }

    @Nested
    class HasAttached {
        @Test
        void hasAttached_shouldAskForTheCharacterAndItemsOnTheWorldLoop() {
            answerAttached(true);

            worldMail().hasAttached(player, new int[] {13539, 57}, answers::add);

            final ArgumentCaptor<IntSet> templates = ArgumentCaptor.forClass(IntSet.class);
            verify(mailService).hasAttached(eq(characterId), templates.capture(), eq(LOOP), any());
            assertThat(templates.getValue()).containsExactlyInAnyOrder(13539, 57);
            assertThat(answers).containsExactly(true);
        }

        @Test
        void hasAttached_shouldDropTheAnswer_whenThePlayerLeftTheWorld() {
            doAnswer(invocation -> {
                        world.when(() -> World.getPlayer(handle)).thenReturn(null);
                        invocation.<Consumer<Boolean>>getArgument(3).accept(false);
                        return null;
                    })
                    .when(mailService)
                    .hasAttached(eq(characterId), any(), eq(LOOP), any());

            worldMail().hasAttached(player, new int[] {13539}, answers::add);

            assertThat(answers).isEmpty();
        }

        private void answerAttached(boolean attached) {
            doAnswer(invocation -> {
                        invocation.<Consumer<Boolean>>getArgument(3).accept(attached);
                        return null;
                    })
                    .when(mailService)
                    .hasAttached(eq(characterId), any(), eq(LOOP), any());
        }
    }

    @Nested
    class OnCharacterDeleted {
        @Test
        void onCharacterDeleted_shouldUseTheNameBasedKeyOfTheCharacterOnTheWorldLoop() {
            final UUID deleted = UUID.fromString("01a00000-0000-7000-8000-000000000001");
            final Consumer<Boolean> done = answers::add;

            worldMail().onCharacterDeleted(deleted, done);

            verify(mailService)
                    .onCharacterDeleted(deleted, UUID.fromString("9ef9b43e-9890-5c0e-bf14-ba9d715543aa"), LOOP, done);
        }
    }

    @Nested
    class PurgeItemTemplates {
        @Test
        void purgeItemTemplates_shouldSubmitOnePurgeOfTheTemplatesOnTheWorldLoop() {
            worldMail().purgeItemTemplates(List.of(13539, 57));

            final ArgumentCaptor<ValueTransaction<Integer>> purge = ArgumentCaptor.captor();
            verify(submitter).submit(purge.capture(), eq(LOOP), any());
            assertThat(purge.getValue()).isInstanceOfSatisfying(ItemTemplatePurge.class, actual -> {
                assertThat(actual.type()).isEqualTo(ValueTransactionType.ITEM_TEMPLATE_PURGE);
                assertThat(actual.itemTemplateIds()).containsExactly(13539, 57);
            });
        }

        @Test
        void purgeItemTemplates_shouldSubmitThePurgeAgainWithTheSameKey_whenItFailed() {
            when(scheduler.getClock()).thenReturn(Clock.systemUTC());
            worldMail().purgeItemTemplates(List.of(13539));
            final ArgumentCaptor<ValueTransaction<Integer>> purges = ArgumentCaptor.captor();
            final ArgumentCaptor<ValueOutcomeHandler<Integer>> handler = ArgumentCaptor.captor();
            verify(submitter).submit(purges.capture(), eq(LOOP), handler.capture());

            handler.getValue().failed();
            final ArgumentCaptor<Runnable> retry = ArgumentCaptor.captor();
            verify(scheduler).schedule(retry.capture(), any(Instant.class));
            retry.getValue().run();

            verify(submitter, times(2)).submit(purges.capture(), eq(LOOP), any());
            assertThat(purges.getAllValues())
                    .extracting(ValueTransaction::idempotencyKey)
                    .containsOnly(purges.getAllValues().getFirst().idempotencyKey());
        }

        @Test
        void purgeItemTemplates_shouldNotSubmitAgain_whenItCommitted() {
            worldMail().purgeItemTemplates(List.of(13539));
            final ArgumentCaptor<ValueOutcomeHandler<Integer>> handler = ArgumentCaptor.captor();
            verify(submitter).submit(any(), eq(LOOP), handler.capture());

            handler.getValue().committed(2);

            verifyNoInteractions(scheduler);
        }
    }
}
