/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** What a kill does for each player who gets its credit. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestKillAnswer {
    private final QuestRegistration quest;
    private final ScriptRegistration on;
    private final int[] npcIds;
    private final Function<Kill, List<Player>> credited;
    private final Runnable finished;

    public void run(Consumer<QuestKill> handler) {
        finished.run();
        on.npc(npcIds)
                .kill(kill -> credited.apply(kill)
                        .forEach(
                                player -> handler.accept(new QuestKill(player, kill.npc(), quest.progressOf(player)))));
    }
}
