/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ReflectionEntryTest {
    private static final int OF_BEFORE = 142;
    private static final int WANTED = 143;

    private final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Player player = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final List<String> arrivals = new ArrayList<>();

    @BeforeEach
    void setUp() {
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        when(player.getPort()).thenReturn(port);
        final Instance made = instance(WANTED);
        when(manager.createDynamicInstance(WANTED)).thenReturn(made);
        when(manager.getInstance(WANTED)).thenReturn(made);
        final Instance before = instance(OF_BEFORE);
        when(manager.getInstance(OF_BEFORE)).thenReturn(before);
    }

    @AfterEach
    void close() {
        managers.close();
    }

    @Nested
    class Enter {
        @Test
        void enter_shouldOpenTheWantedRun_whenEverybodyHasLeftTheOneOfBefore() {
            belongsTo(OF_BEFORE, 0);

            enter();

            verify(manager).destroyInstance(OF_BEFORE);
            assertThat(arrivals).containsExactly(WANTED + " first true");
        }

        @Test
        void enter_shouldBeRefused_whileSomebodyIsInTheRunOfBefore() {
            belongsTo(OF_BEFORE, 1);

            enter();

            verify(port).emit(MessageShown.of(MessageKey.IN_ANOTHER_INSTANCE_ZONE));
            verify(manager, never()).destroyInstance(anyInt());
            assertThat(arrivals).isEmpty();
        }

        @Test
        void enter_shouldLeadBackIntoTheOwnRun() {
            belongsTo(WANTED, 0);

            enter();

            verify(manager, never()).createDynamicInstance(anyInt());
            assertThat(arrivals).containsExactly(WANTED + " first false");
        }
    }

    private void belongsTo(int template, int playersInside) {
        final InstanceWorld run = mock(InstanceWorld.class);
        when(run.getTemplateId()).thenReturn(template);
        when(run.getInstanceId()).thenReturn(template);
        when(run.getPlayersCount()).thenReturn(playersInside);
        when(manager.getPlayerWorld(player)).thenReturn(run);
    }

    private static Instance instance(int template) {
        final Instance instance = mock(Instance.class);
        when(instance.getId()).thenReturn(template);
        when(instance.getTemplateId()).thenReturn(template);
        return instance;
    }

    private void enter() {
        WorldLoopExtension.runInPass(() -> ReflectionEntry.enter(
                player,
                WANTED,
                any -> true,
                (who, run, first) -> arrivals.add(run.getTemplateId() + " first " + first)));
    }
}
