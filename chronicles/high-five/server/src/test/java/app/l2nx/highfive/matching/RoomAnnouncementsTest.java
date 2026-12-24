/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.view.PartyRoomAnnounced;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RoomAnnouncementsTest {
    private static final RoomSettings SETTINGS = RoomSettings.builder()
            .title("Hunters")
            .minLevel(40)
            .maxLevel(60)
            .maxMembers(3)
            .build();

    private final RoomPlayers players = new RoomPlayers();
    private final MatchingRooms rooms = new MatchingRooms(new PartySeekers());
    private final RoomAnnouncements announcements = new RoomAnnouncements(rooms);
    private final Player alice = online("Alice");
    private final Player bob = online("Bob");
    private final Player carol = online("Carol");

    /** The loop is that of all tests here: what still waits would reach the players of the next one. */
    @AfterEach
    void close() {
        for (int i = 0; i <= RoomAnnouncements.MOST_WAITING; i++) {
            WorldLoopExtension.passAfter(RoomAnnouncements.INTERVAL);
        }
        players.close();
    }

    private Player online(String name) {
        final Player player = players.enter(name, 50);
        when(player.isOnline()).thenReturn(true);
        return player;
    }

    private MatchingRoom room(Player owner) {
        return WorldLoopExtension.callInPass(() -> {
            rooms.open(owner, SETTINGS);
            return rooms.ownedBy(owner);
        });
    }

    private boolean announce(MatchingRoom room) {
        return WorldLoopExtension.callInPass(() -> announcements.announce(room));
    }

    /** Who made the announcements the player has read. */
    private List<String> readBy(Player player) {
        return players.told(player).stream()
                .filter(PartyRoomAnnounced.class::isInstance)
                .map(event -> ((PartyRoomAnnounced) event).ownerName())
                .toList();
    }

    @Test
    void announce_shouldReachEverybodyOnlineOnce_howeverManyPortionsThereAre() {
        final List<Player> crowd = IntStream.range(0, RoomAnnouncements.PORTION)
                .mapToObj(i -> online("Player" + i))
                .toList();
        when(carol.isOnline()).thenReturn(false);

        assertThat(announce(room(alice))).isTrue();
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        assertThat(crowd).allSatisfy(player -> assertThat(readBy(player)).containsExactly("Alice"));
        assertThat(readBy(alice)).containsExactly("Alice");
        assertThat(readBy(carol)).isEmpty();
    }

    @Test
    void announce_shouldNotReachWhoIgnoresTheOwner() {
        WorldLoopExtension.runInPass(() -> BlockLists.restore(bob, List.of(alice.getObjectId())));

        announce(room(alice));

        assertThat(readBy(bob)).isEmpty();
        assertThat(readBy(carol)).containsExactly("Alice");
    }

    @Test
    void announce_shouldBeRefused_untilTheMinuteOfThePlayerIsOver_alsoForAnotherRoom() {
        final MatchingRoom first = room(alice);
        assertThat(announce(first)).isTrue();
        assertThat(announce(first)).isFalse();

        WorldLoopExtension.runInPass(() -> rooms.dissolve(first));
        WorldLoopExtension.passAfter(Duration.ofSeconds(59));
        assertThat(announce(room(alice))).isFalse();

        WorldLoopExtension.passAfter(Duration.ofSeconds(2));
        assertThat(announce(WorldLoopExtension.callInPass(() -> rooms.ownedBy(alice))))
                .isTrue();
    }

    @Test
    void announcements_shouldFollowOneAnother_andPassOverARoomThatIsGone() {
        final MatchingRoom ofBob = room(bob);
        announce(room(alice));
        announce(ofBob);
        announce(room(carol));
        assertThat(readBy(alice)).containsExactly("Alice");

        WorldLoopExtension.runInPass(() -> rooms.dissolve(ofBob));
        WorldLoopExtension.passAfter(RoomAnnouncements.INTERVAL);

        assertThat(readBy(alice)).containsExactly("Alice", "Carol");
    }

    @Test
    void announce_shouldBeRefused_whenTooManyWait() {
        announce(room(alice));
        for (int i = 0; i < RoomAnnouncements.MOST_WAITING; i++) {
            assertThat(announce(room(online("Owner" + i)))).isTrue();
        }

        assertThat(announce(room(bob))).isFalse();
        // It cost nothing: once there is place, the same player may announce.
        WorldLoopExtension.passAfter(RoomAnnouncements.INTERVAL);
        assertThat(announce(WorldLoopExtension.callInPass(() -> rooms.ownedBy(bob))))
                .isTrue();
    }

    @Test
    void announcement_shouldNotGoOut_inTheNameOfAnotherOwner_orOfWhoMayNotSpeakAnyMore() {
        final MatchingRoom ofBob = room(bob);
        final Player dave = online("Dave");
        WorldLoopExtension.runInPass(() -> rooms.enter(dave, ofBob));
        announce(room(alice));
        announce(ofBob);
        announce(room(carol));

        WorldLoopExtension.runInPass(() -> rooms.leave(bob));
        WorldLoopExtension.runInPass(() -> CursedHolders.take(carol, 8_190));
        WorldLoopExtension.passAfter(RoomAnnouncements.INTERVAL);

        assertThat(readBy(alice)).containsExactly("Alice");
    }

    /** The client reads the link of an item between two of them. */
    @Test
    void announcement_shouldBeWithoutControlCharacters() {
        final MatchingRoom room = WorldLoopExtension.callInPass(() -> {
            rooms.open(alice, SETTINGS.toBuilder().title("\bHunters\b").build());
            return rooms.ownedBy(alice);
        });

        announce(room);

        assertThat(players.told(bob))
                .singleElement(InstanceOfAssertFactories.type(PartyRoomAnnounced.class))
                .satisfies(event -> assertThat(event.room().title()).isEqualTo("Hunters"));
    }
}
