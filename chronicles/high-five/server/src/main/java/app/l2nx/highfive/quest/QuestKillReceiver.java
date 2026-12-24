/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** Who gets the credit of a kill: always a player at the named step. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestKillReceiver {
    private final QuestRegistration quest;
    private final ScriptRegistration on;
    private final int[] npcIds;
    private final Steps steps;
    private final Runnable finished;

    public QuestKillAnswer byKiller() {
        return creditedTo(kill -> isAtStep(kill.player()) ? List.of(kill.player()) : List.of());
    }

    /** One of the party members at the step, by {@link PartyDraw}. */
    public QuestKillAnswer byRandomMember() {
        return byRandomMember(_ -> true);
    }

    /** One of the party members at the step who meet this as well. */
    public QuestKillAnswer byRandomMember(Predicate<Player> condition) {
        return creditedTo(kill -> {
            final Player drawn =
                    PartyDraw.draw(kill.player(), kill.npc(), member -> isAtStep(member) && condition.test(member));
            return drawn == null ? List.of() : List.of(drawn);
        });
    }

    public QuestKillAnswer byEveryMember() {
        return creditedTo(this::membersAtStep);
    }

    private QuestKillAnswer creditedTo(Function<Kill, List<Player>> credited) {
        return new QuestKillAnswer(quest, on, npcIds, credited, finished);
    }

    private List<Player> membersAtStep(Kill kill) {
        final List<Player> members = new ArrayList<>();
        final Party party = kill.player().getParty();
        if (party == null) {
            members.add(kill.player());
        } else {
            party.collectMembers(members);
        }
        members.removeIf(member -> !isAtStep(member) || !PartyDraw.isInReach(member, kill.player(), kill.npc()));
        return members;
    }

    private boolean isAtStep(Player player) {
        return steps.include(quest.progressOf(player));
    }
}
