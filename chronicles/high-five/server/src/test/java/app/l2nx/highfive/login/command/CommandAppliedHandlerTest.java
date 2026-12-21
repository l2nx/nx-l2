/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.login.FakeLoginPort;
import app.l2nx.highfive.login.FakeLoginPort.Call;
import app.l2nx.highfive.login.repository.LoginCommandRepository;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.scheduling.TaskScheduler;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CommandAppliedHandlerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final FakeLoginPort port = new FakeLoginPort();
    private final LoginCommandRepository repository = mock(LoginCommandRepository.class);
    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final CommandAppliedHandler handler = new CommandAppliedHandler(
            port, repository, new BackgroundQueries(executor::add, mock(TaskScheduler.class)));

    @Test
    void handle_shouldStopSendingTheCommandAtOnce_andDeleteItsRowOffTheLinkThread() {
        final UUID commandId = UUID.randomUUID();

        handler.handle(new CommandApplied(commandId));

        assertThat(port.getCalls()).containsExactly(Call.of("commandApplied", commandId));
        verifyNoInteractions(repository);
        WorldLoopExtension.settle(executor);
        verify(repository).deleteByCommandId(commandId);
    }
}
