/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.mail.NewItem;
import app.l2nx.engine.mail.SystemMail;
import app.l2nx.engine.mail.SystemMailOutcome;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** A payer who is still in the game is saved first: that is in the tests of the clan hall auction. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AdenaByMailTest {
    private static final int RECEIVER = 268_200_002;

    @Test
    void sendOnceSaved_shouldSendTheSameMailUntilItIsTaken_whenThePayerHasLeft() {
        final UUID receiver = UUID.randomUUID();
        final IdManager ids = mock(IdManager.class);
        when(ids.findId(RECEIVER)).thenReturn(Optional.of(receiver));
        final List<SystemMail> sent = new ArrayList<>();
        final WorldMail mails = mock(WorldMail.class);
        doAnswer(call -> {
                    sent.add(call.getArgument(0));
                    call.<Consumer<SystemMailOutcome>>getArgument(1)
                            .accept(sent.size() == 1 ? SystemMailOutcome.FAILED : SystemMailOutcome.SENT);
                    return null;
                })
                .when(mails)
                .sendSystem(any(), any());

        try (MockedStatic<IdManager> idManager = mockStatic(IdManager.class);
                MockedStatic<WorldMail> mail = mockStatic(WorldMail.class)) {
            idManager.when(IdManager::getInstance).thenReturn(ids);
            mail.when(WorldMail::getInstance).thenReturn(mails);
            WorldLoopExtension.runInPass(
                    () -> AdenaByMail.sendOnceSaved(UUID.randomUUID(), RECEIVER, 200, "Divorce", "Your share."));
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofSeconds(60));
            WorldLoopExtension.passAfter(Duration.ofSeconds(60));
        }

        assertThat(sent).hasSize(2);
        assertThat(sent.getLast()).isEqualTo(sent.getFirst());
        assertThat(sent.getFirst().receiverId()).isEqualTo(receiver);
        assertThat(sent.getFirst().items())
                .containsExactly(NewItem.builder()
                        .itemTemplateId(Inventory.ADENA_ID)
                        .count(200)
                        .build());
    }
}
