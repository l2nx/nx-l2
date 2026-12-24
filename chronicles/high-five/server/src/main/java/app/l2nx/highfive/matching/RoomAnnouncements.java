/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.chat.ChatBans;
import app.l2nx.highfive.chat.ChatRules;
import app.l2nx.highfive.chat.WordFilter;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.view.PartyRoomAnnounced;
import app.l2nx.highfive.matching.view.RoomShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.PacketLimit;
import io.github.bucket4j.Bucket;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Announces party rooms to everybody online, one after another: with thousands of rooms the chat of each player would be
 * nothing else. Each goes out in portions, so that the world does not wait for ten thousand players.
 */
@Component
@SingleWriter
@RequiredArgsConstructor
public class RoomAnnouncements {
    /** From one announcement to the next, whoever makes them. */
    static final Duration INTERVAL = Duration.ofSeconds(5);

    /** A minute of announcements: who comes later is told to try again. */
    static final int MOST_WAITING = 12;

    static final int PORTION = 500;

    private static final Logger CHAT_LOG = LoggerFactory.getLogger("chat");
    // The client of High Five reads one of them as the link of an item.
    private static final Pattern CONTROL_CHARACTERS = Pattern.compile("\\p{Cntrl}");

    private final MatchingRooms rooms;
    private final Deque<Announcement> waiting = new ArrayDeque<>();
    // By character, so that a new connection does not begin with a new limit.
    private final Int2ObjectOpenHashMap<Bucket> limits = new Int2ObjectOpenHashMap<>();
    private boolean pausing;

    /** @return whether the room is or will be announced; not when its owner or everybody together did so too often */
    public boolean announce(MatchingRoom room) {
        WorldPartition.assertOwner();
        // Whoever may announce again is as good as one who never has.
        limits.values().removeIf(limit -> limit.getAvailableTokens() > 0);
        final int owner = room.owner().getObjectId();
        if ((waiting.size() >= MOST_WAITING) || limits.containsKey(owner)) {
            return false;
        }
        final Bucket limit = PacketLimit.ROOM_ANNOUNCEMENT.newBucket();
        limit.tryConsume(1);
        limits.put(owner, limit);
        waiting.add(new Announcement(room.id(), owner));
        if (!pausing) {
            next();
        }
        return true;
    }

    /** What is no longer so when its turn comes is passed over. */
    private void next() {
        pausing = false;
        while (!pausing && !waiting.isEmpty()) {
            final Announcement announcement = waiting.remove();
            final MatchingRoom room = rooms.find(announcement.room());
            if ((room != null) && isStillWanted(room, announcement.owner())) {
                tellEverybody(room);
                pausing = true;
                WorldPartition.loop().schedule(this::next, INTERVAL.toMillis(), TimeUnit.MILLISECONDS);
            }
        }
    }

    private static boolean isStillWanted(MatchingRoom room, int owner) {
        return !room.isFull() && (room.owner().getObjectId() == owner) && (ChatBans.toEverybody(room.owner()) == null);
    }

    private static void tellEverybody(MatchingRoom room) {
        final Player owner = room.owner();
        final RoomShown shown = RoomWindows.room(room);
        final String title = CONTROL_CHARACTERS.matcher(shown.title()).replaceAll("");
        if (GeneralConfig.LOG_CHAT) {
            CHAT_LOG.info("ROOM ANNOUNCEMENT [{}] {}", owner, title);
        }
        final PartyRoomAnnounced event = new PartyRoomAnnounced(
                owner.getObjectId(),
                owner.getName(),
                shown.toBuilder().title(WordFilter.filtered(title)).build(),
                room.members().size());
        // Taken once: between two portions players come and go, and nobody is to be told twice or passed over.
        final List<Player> everybody = List.copyOf(World.getPlayers());
        for (int from = 0; from < everybody.size(); from += PORTION) {
            final List<Player> portion = everybody.subList(from, Math.min(from + PORTION, everybody.size()));
            MassWork.run(MassWork.Kind.CROWD, () -> tell(portion, owner, event));
        }
    }

    private static void tell(List<Player> players, Player owner, PartyRoomAnnounced event) {
        Replication.tell(
                players.stream()
                        .filter(Player::isOnline)
                        .filter(player -> !BlockLists.isBlocked(player, event.ownerHandle()))
                        .filter(player -> ChatRules.sameFactionOrNone(owner, player))
                        .toList(),
                event);
    }

    private record Announcement(int room, int owner) {}
}
