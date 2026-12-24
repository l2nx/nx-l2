/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartyChanged;
import app.l2nx.highfive.party.PartyTestObjects;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.mockito.MockedStatic;

/** Players with real parties and command channels, whose changes reach the rooms as they do on a server. */
public final class ChannelPlayers implements AutoCloseable {
    public static final RoomSettings SETTINGS = RoomSettings.builder()
            .title("Antharas")
            .minLevel(40)
            .maxLevel(60)
            .maxMembers(ChannelRooms.MAX_MEMBERS)
            .build();

    public final ChannelRooms rooms = new ChannelRooms();
    public final MatchingRooms partyRooms = new MatchingRooms(new PartySeekers());
    private final RoomPlayers players = new RoomPlayers();
    private final Map<Player, Party> parties = new HashMap<>();
    private final MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class);

    public ChannelPlayers() {
        events.when(() -> DomainEvents.publish(any(PartyChanged.class))).thenAnswer(call -> {
            rooms.on(call.<PartyChanged>getArgument(0));
            return null;
        });
    }

    public Player enter(String name, int level) {
        final Player player = PartyTestObjects.shownInAParty(players.enter(name, level));
        when(player.getParty()).thenAnswer(_ -> parties.get(player));
        when(player.isInParty()).thenAnswer(_ -> parties.get(player) != null);
        doAnswer(call -> parties.put(player, call.getArgument(0))).when(player).setParty(any());
        return player;
    }

    /** The first of them leads it. */
    public Party party(Player... members) {
        return WorldLoopExtension.callInPass(() -> {
            final Party party = new Party(members[0], PartyDistributionType.FINDERS_KEEPERS);
            members[0].setParty(party);
            for (Player member : List.of(members).subList(1, members.length)) {
                join(member, party);
            }
            return party;
        });
    }

    /** The leader of the first party leads it. */
    public CommandChannel channel(Party... parties) {
        return WorldLoopExtension.callInPass(() -> {
            final CommandChannel channel = new CommandChannel(parties[0].getLeader());
            for (Party party : List.of(parties).subList(1, parties.length)) {
                channel.addParty(party);
            }
            return channel;
        });
    }

    public static void join(Player player, Party party) {
        player.setParty(party);
        party.addPartyMember(player);
    }

    public ChannelRoom room(Player leader, Player... guests) {
        return WorldLoopExtension.callInPass(() -> {
            rooms.open(leader, SETTINGS);
            final ChannelRoom room = rooms.ledBy(leader);
            for (Player guest : guests) {
                rooms.enter(guest, room);
            }
            return room;
        });
    }

    /** Who is in the room, and as what. */
    public static String membersOf(ChannelRoom room) {
        return WorldLoopExtension.callInPass(() -> room.members().stream()
                .map(member -> member.getName() + " " + room.standingOf(member))
                .collect(Collectors.joining(", ")));
    }

    public List<ViewEvent> told(Player player) {
        return players.told(player);
    }

    @Override
    public void close() {
        events.close();
        players.close();
    }
}
