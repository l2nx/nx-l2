/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import app.l2nx.engine.core.loop.Loop;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Brings a commit to the memory of its members, in portions as they were taken. All of them stay in flight until the last one
 * has it.
 */
@Slf4j
@RequiredArgsConstructor
final class HandBack {
    private final Loop loop;
    private final LoopShare share;
    private final BiConsumer<LinkedMember, List<RowChanges<?, ?>>> toMemory;
    // The rest of each commit that some of its members do not have yet.
    private final Set<Runnable> pending = new LinkedHashSet<>();
    private boolean whole;

    /** @param onOutcome {@link SaveOutcome.Failed} also when memory did not take the commit: it has to be reconciled */
    void start(List<LinkedMember> members, AggregateWriter.Written written, Consumer<SaveOutcome> onOutcome) {
        goOn(members, written, 0, onOutcome);
    }

    /** At the last saves: no timer may come any more, and who does not have its commit would not be saved again. */
    void finish() {
        whole = true;
        List.copyOf(pending).forEach(this::run);
    }

    private void goOn(
            List<LinkedMember> members, AggregateWriter.Written written, int from, Consumer<SaveOutcome> onOutcome) {
        SaveOutcome outcome = written.outcome();
        if (outcome instanceof SaveOutcome.Committed) {
            // An exception would leave the members in flight for ever.
            try {
                for (int i = from; i < members.size(); i++) {
                    if ((i > from) && !whole && !share.isLeft()) {
                        final int next = i;
                        final Runnable rest = () -> goOn(members, written, next, onOutcome);
                        pending.add(rest);
                        loop.schedule(() -> run(rest), share.pauseMillis(), TimeUnit.MILLISECONDS);
                        return;
                    }
                    final LinkedMember member = members.get(i);
                    final List<RowChanges<?, ?>> changes = written.changes().get(i);
                    share.spend(() -> {
                        toMemory.accept(member, changes);
                        return member;
                    });
                }
                written.unheld().forEach(Runnable::run);
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                log.error("A committed save did not reach memory", e);
                outcome = new SaveOutcome.Failed(e);
            }
        }
        onOutcome.accept(outcome);
    }

    private void run(Runnable rest) {
        if (pending.remove(rest)) {
            rest.run();
        }
    }
}
