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
    /** A command channel has hundreds: too many to answer in one pass. */
    private static final int FULL_PARTY = 9;

    private final QuestRegistration quest;
    private final ScriptRegistration on;
    private final int[] npcIds;
    private final Function<Kill, List<Player>> credited;
    private final Runnable finished;

    public void run(Consumer<QuestKill> handler) {
        finished.run();
        on.npc(npcIds).kill(kill -> {
            // Decided at the death: who walks away before their turn has earned it all the same.
            final List<Player> players = credited.apply(kill);
            for (Player player : players) {
                final Runnable answer =
                        () -> handler.accept(new QuestKill(player, kill.npc(), quest.progressOf(player)));
                if (players.size() > FULL_PARTY) {
                    on.runInTurn("kill", player, () -> {
                        // Given up while it waited: nothing is left to credit.
                        if (quest.progressOf(player).isStarted()) {
                            answer.run();
                        }
                    });
                } else {
                    answer.run();
                }
            }
        });
    }

    /** For what the members of a party settle between them, as whose the one good trophy is; not called when nobody gets the credit. */
    public void runTogether(Consumer<List<QuestKill>> handler) {
        finished.run();
        on.npc(npcIds).kill(kill -> {
            final List<QuestKill> kills = credited.apply(kill).stream()
                    .map(player -> new QuestKill(player, kill.npc(), quest.progressOf(player)))
                    .toList();
            if (!kills.isEmpty()) {
                handler.accept(kills);
            }
        });
    }
}
