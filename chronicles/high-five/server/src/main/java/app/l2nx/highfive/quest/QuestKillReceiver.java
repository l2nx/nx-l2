/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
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

    /** One of the party members in reach, drawn among those at the step. */
    public QuestKillAnswer byRandomMember() {
        return creditedTo(kill -> {
            final List<Player> members = membersAtStep(kill);
            return members.isEmpty()
                    ? members
                    : List.of(members.get(ClockBridge.random().nextInt(members.size())));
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
        members.removeIf(member -> !isAtStep(member) || !isInReach(member, kill));
        return members;
    }

    private boolean isAtStep(Player player) {
        return steps.include(quest.progressOf(player));
    }

    /** The killer always is: the hook runs seconds after the kill, when they may have left the place. */
    private static boolean isInReach(Player member, Kill kill) {
        final Npc npc = kill.npc();
        return (member == kill.player())
                || ((member.getInstanceId() == npc.getInstanceId())
                        && member.isInsideRadius3D(npc, PlayerConfig.ALT_PARTY_RANGE));
    }
}
