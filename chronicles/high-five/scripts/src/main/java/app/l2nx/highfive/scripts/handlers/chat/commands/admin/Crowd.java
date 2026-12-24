/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/** What a command does to everybody goes in portions: thousands in one pass would hold up the world. */
final class Crowd {
    private Crowd() {}

    /**
     * @param crowd as it is now; whoever has gone by their turn is for the work to pass over
     * @param atTheEnd after the last of them
     */
    static <T> void each(Kind kind, Collection<? extends T> crowd, Consumer<T> work, Runnable atTheEnd) {
        for (T one : List.copyOf(crowd)) {
            MassWork.run(kind, () -> work.accept(one));
        }
        MassWork.run(kind, atTheEnd);
    }
}
