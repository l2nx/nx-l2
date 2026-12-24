/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestTimersTest {
    private static final long BODY_STAYS = 4_500;

    private final Quest quest = mock(Quest.class);
    private final Npc npc = mock(Npc.class);
    private final QuestTimers timers = new QuestTimers(quest);
    private final Logger logger = (Logger) LoggerFactory.getLogger(QuestTimers.class);
    private final ListAppender<ILoggingEvent> log = new ListAppender<>();
    private final InstanceManager instances = mock(InstanceManager.class);
    private MockedStatic<InstanceManager> instanceManager;
    private MockedStatic<DecayTaskManager> decayManager;

    @BeforeEach
    void setUp() {
        final DecayTaskManager bodies = mock(DecayTaskManager.class);
        when(bodies.getRemainingTime(npc)).thenReturn(BODY_STAYS);
        decayManager = mockStatic(DecayTaskManager.class);
        decayManager.when(DecayTaskManager::getInstance).thenReturn(bodies);
        instanceManager = mockStatic(InstanceManager.class);
        instanceManager.when(InstanceManager::getInstance).thenReturn(instances);
        when(quest.getName()).thenReturn("Tower");
        when(npc.isDead()).thenReturn(true);
        log.start();
        logger.addAppender(log);
        WorldLoopExtension.runInPass(timers::register);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(log);
        instanceManager.close();
        decayManager.close();
    }

    @Test
    void startAfterDeath_shouldFireWithTheNpc_whichDoesNotEndIt() {
        WorldLoopExtension.runInPass(() -> timers.startAfterDeath("CLOSE", 60_000, npc, null));

        WorldLoopExtension.passAfter(Duration.ofMinutes(1));

        verify(npc, never()).addQuestTimer(any());
        verify(quest).notifyEvent("CLOSE", npc, null);
        assertThat(log.list).isEmpty();
    }

    @ParameterizedTest(name = "the instance is still there: {0}")
    @ValueSource(booleans = {true, false})
    void startAfterDeath_shouldFireOnlyWhileTheInstanceIsOpen(boolean open) {
        when(npc.getInstanceId()).thenReturn(300_001);
        when(instances.getInstance(300_001)).thenReturn(open ? mock(Instance.class) : null);
        WorldLoopExtension.runInPass(() -> timers.startAfterDeath("CLOSE", 60_000, npc, null));

        WorldLoopExtension.passAfter(Duration.ofMinutes(1));

        verify(quest, times(open ? 1 : 0)).notifyEvent("CLOSE", npc, null);
        assertThat(WorldLoopExtension.callInPass(timers::getAll)).isEmpty();
    }

    @ParameterizedTest(name = "on a body: {0}, after {1} ms")
    @CsvSource({"true, 6000, true", "true, 4000, false", "false, 6000, false"})
    void start_shouldReportATimerThatCannotFire(boolean dead, long time, boolean reported) {
        when(npc.isDead()).thenReturn(dead);

        WorldLoopExtension.runInPass(() -> timers.start("CLOSE", time, npc, null, false));

        verify(npc).addQuestTimer(any());
        assertThat(log.list)
                .extracting(ILoggingEvent::getFormattedMessage)
                .hasSize(reported ? 1 : 0)
                .allMatch(line -> line.startsWith("Tower never fires its timer CLOSE"));
    }

    /** A check that goes on until its NPC is gone, as many bosses have one. */
    @Test
    void start_shouldReportNothing_whenATimerSetsItselfAgain() {
        doAnswer(_ -> {
                    timers.start("CHECK", 10_000, npc, null, false);
                    return null;
                })
                .when(quest)
                .notifyEvent("CHECK", npc, null);
        WorldLoopExtension.runInPass(() -> timers.start("CHECK", 1_000, npc, null, false));

        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        verify(quest).notifyEvent("CHECK", npc, null);
        assertThat(log.list).isEmpty();
    }
}
