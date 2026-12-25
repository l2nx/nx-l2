/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.AbstractPlayerGroup;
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
        return byRandomMemberWithKillerLots(PartyDraw.LOTS_OF_THE_KILLER, condition);
    }

    /** The killer has this many lots instead of the usual three, each other member has one. */
    public QuestKillAnswer byRandomMemberWithKillerLots(int lotsOfTheKiller) {
        return byRandomMemberWithKillerLots(lotsOfTheKiller, _ -> true);
    }

    /** As {@link #byRandomMemberWithKillerLots(int)}, among those who meet this as well. */
    public QuestKillAnswer byRandomMemberWithKillerLots(int lotsOfTheKiller, Predicate<Player> condition) {
        return creditedTo(kill -> {
            final Player drawn = PartyDraw.draw(
                    kill.player(), lotsOfTheKiller, kill.npc(), member -> isAtStep(member) && condition.test(member));
            return drawn == null ? List.of() : List.of(drawn);
        });
    }

    /** Of the party only; for a boss see {@link #byEveryRaidMember}. */
    public QuestKillAnswer byEveryMember() {
        return creditedTo(kill ->
                atStep(kill.player().getParty(), kill, GameSettings.PARTY.get().range()));
    }

    /** Of the command channel of the killer, else of the party; a player without one is credited alone. */
    public QuestKillAnswer byEveryRaidMember() {
        return creditedTo(
                kill -> atStep(raidOf(kill), kill, GameSettings.PARTY.get().range()));
    }

    /**
     * As {@link #byEveryRaidMember()}, but a player without a party gets nothing.
     *
     * @param reach how far a member may stand from the monster
     */
    public QuestKillAnswer byRaidOnly(int reach) {
        return creditedTo(kill -> kill.player().isInParty() ? atStep(raidOf(kill), kill, reach) : List.of());
    }

    /** @return {@code null} for a player alone */
    private static AbstractPlayerGroup raidOf(Kill kill) {
        final Party party = kill.player().getParty();
        return (party != null) && party.isInCommandChannel() ? party.getCommandChannel() : party;
    }

    private QuestKillAnswer creditedTo(Function<Kill, List<Player>> credited) {
        return new QuestKillAnswer(
                quest,
                on,
                npcIds,
                kill -> credited.apply(kill).stream()
                        .filter(player -> isStillThere(player, kill.npc()))
                        .toList(),
                finished);
    }

    /** The hook of a kill runs seconds after it: who has left the game by then is saved already, and would be given the item on top. */
    private static boolean isStillThere(Player player, Npc npc) {
        return player.isOnline() && (player.getInstanceId() == npc.getInstanceId());
    }

    /** @param group {@code null} for a player alone */
    private List<Player> atStep(AbstractPlayerGroup group, Kill kill, int reach) {
        final List<Player> members = new ArrayList<>();
        if (group == null) {
            members.add(kill.player());
        } else {
            group.collectMembers(members);
        }
        members.removeIf(member -> !isAtStep(member) || !PartyDraw.isInReach(member, kill.player(), kill.npc(), reach));
        return members;
    }

    private boolean isAtStep(Player player) {
        return steps.include(quest.progressOf(player));
    }
}
