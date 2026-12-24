/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.friend;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.HiddenGameMasters;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.view.FriendAdded;
import app.l2nx.highfive.friend.view.FriendPresenceChanged;
import app.l2nx.highfive.friend.view.FriendRemoved;
import app.l2nx.highfive.friend.view.FriendView;
import app.l2nx.highfive.friend.view.FriendsShown;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.HeldRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterSummaryRow;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Makes and ends friendships, for both sides at once, and shows them. What each side has is in {@link FriendLists}. */
@Component
@SingleWriter
@Slf4j
public class Friendships implements PlayerLifecycle {
    private static final ComponentKey<Reading> READING = ComponentKey.of(Reading.class);

    private static Friendships instance;

    private final CharacterRelationRepository relationRepository;
    private final CharacterRepository characterRepository;
    private final BackgroundQueries queries;
    /** The friendships whose end is on its way, each as the ids of the two. */
    private final Set<Set<UUID>> ending = new HashSet<>();

    public Friendships(
            CharacterRelationRepository relationRepository,
            CharacterRepository characterRepository,
            BackgroundQueries queries) {
        this.relationRepository = relationRepository;
        this.characterRepository = characterRepository;
        this.queries = queries;
        instance = this;
    }

    /** Both characters are in the world: an invitation is answered in it. Both sides are stored together. */
    public void begin(Player player, Player friend) {
        WorldPartition.assertOwner();
        FriendLists.add(player, friend.getObjectId());
        FriendLists.add(friend, player.getObjectId());
        WorldPartition.writeBehind().link(List.of(player.getCharacterId(), friend.getCharacterId()), List.of());
        player.tell(new FriendAdded(viewOf(friend.getObjectId(), null)));
        friend.tell(new FriendAdded(viewOf(player.getObjectId(), null)));
    }

    /**
     * Ends the friendship of both, wherever the two are: both are held, their rows go in one statement, and then the
     * memory of whoever is loaded follows. So a crash leaves both sides or neither, and nobody enters with a row that is
     * about to go. A second end of the same friendship meanwhile does nothing.
     */
    public void end(Player player, int friendHandle) {
        WorldPartition.assertOwner();
        final UUID playerId = player.getCharacterId();
        final Optional<UUID> friendId = IdManager.getInstance().findId(friendHandle);
        if (friendId.isPresent() && ending.add(Set.of(playerId, friendId.get()))) {
            endHeld(playerId, friendId.get());
        }
    }

    /** The end is on its way: the friend is still on both lists. */
    public boolean isEnding(Player player, int friendHandle) {
        WorldPartition.assertOwner();
        return IdManager.getInstance()
                .findId(friendHandle)
                .map(friendId -> ending.contains(Set.of(player.getCharacterId(), friendId)))
                .orElse(false);
    }

    private void endHeld(UUID playerId, UUID friendId) {
        final Set<UUID> both = Set.of(playerId, friendId);
        HeldRows.change(
                queries,
                "End of the friendship of " + both,
                both,
                () -> () -> relationRepository.deleteFriendship(playerId, friendId),
                committed -> {
                    ending.remove(both);
                    // Before the hold ends: a save that waits for it would write the rows again.
                    if (committed) {
                        ended(playerId, friendId);
                    }
                });
    }

    private static void ended(UUID playerId, UUID friendId) {
        takeOff(playerId, friendId)
                .ifPresent(friend -> WorldPartition.loadedCharacters()
                        .find(playerId)
                        .ifPresent(player ->
                                player.tell(MessageShown.builder(MessageKey.S1_HAS_BEEN_DELETED_FROM_YOUR_FRIENDS_LIST)
                                        .text(friend.name())
                                        .build())));
        takeOff(friendId, playerId);
    }

    /** @return the friend taken off, empty when the owner is not loaded or the friend was deleted meanwhile */
    private static Optional<FriendView> takeOff(UUID ownerId, UUID friendId) {
        WorldPartition.writeBehind()
                .find(ownerId)
                .ifPresent(owner -> ((FriendRowsOwner) owner).friendRowDeleted(friendId));
        final Player owner = WorldPartition.loadedCharacters().find(ownerId).orElse(null);
        final OptionalInt handle = IdManager.getInstance().findHandle(friendId);
        if ((owner == null) || handle.isEmpty()) {
            return Optional.empty();
        }
        final FriendView friend = viewOf(handle.getAsInt(), null);
        FriendLists.remove(owner, friend.handle());
        owner.tell(new FriendRemoved(friend));
        return Optional.of(friend);
    }

    /** The window of friends. A second one while the first is on its way does nothing. */
    public void show(Player player) {
        WorldPartition.assertOwner();
        if (READING.get(player) == null) {
            READING.attach(player, new Reading());
            read(player, friends -> {
                READING.detach(player);
                player.tell(new FriendsShown(friends));
            });
        }
    }

    /**
     * The level and the class of a friend who is not in the world are in the database only: one query for all friends,
     * none when all are there. Without its answer they are 0.
     *
     * @param onRead on the world loop, at once when nothing has to be read
     */
    public void read(Player player, Consumer<List<FriendView>> onRead) {
        WorldPartition.assertOwner();
        final IntSet friends = FriendLists.of(player);
        if (friends.intStream().allMatch(handle -> World.getPlayer(handle) != null)) {
            onRead.accept(viewsOf(player, Map.of()));
            return;
        }
        // All of them: one who is in the world now may have left it when the answer comes.
        final List<UUID> ids = friends.intStream()
                .mapToObj(IdManager.getInstance()::findId)
                .flatMap(Optional::stream)
                .toList();
        queries.run(
                () -> characterRepository.findSummaries(ids),
                WorldPartition::offer,
                rows -> onRead.accept(viewsOf(
                        player,
                        rows.stream().collect(Collectors.toMap(CharacterSummaryRow::objectId, Function.identity())))),
                failure -> {
                    log.error("Friends of {} shown without their levels", player, failure);
                    onRead.accept(viewsOf(player, Map.of()));
                });
    }

    private static List<FriendView> viewsOf(Player player, Map<Integer, CharacterSummaryRow> stored) {
        return FriendLists.of(player)
                .intStream()
                .mapToObj(handle -> viewOf(handle, stored.get(handle)))
                .toList();
    }

    @Override
    public void entered(Player player) {
        WorldPartition.assertOwner();
        if (!HiddenGameMasters.isHidden(player)) {
            tellPresence(player, true);
        }
    }

    @Override
    public void leaving(Player player) {
        WorldPartition.assertOwner();
        if (!HiddenGameMasters.isHidden(player)) {
            tellPresence(player, false);
        }
    }

    @Override
    public void hidingChanged(Player player) {
        WorldPartition.assertOwner();
        tellPresence(player, !HiddenGameMasters.isHidden(player));
    }

    /** As the friends of the player know it: a hidden game master is away. */
    public static boolean isKnownOnline(Player friend) {
        WorldPartition.assertOwner();
        return (friend != null) && friend.isOnline() && !HiddenGameMasters.isHidden(friend);
    }

    private static void tellPresence(Player player, boolean online) {
        final FriendPresenceChanged event = new FriendPresenceChanged(
                viewOf(player.getObjectId(), null).toBuilder().online(online).build());
        final List<Player> friends = new ArrayList<>();
        FriendLists.forEach(player, handle -> {
            final Player friend = World.getPlayer(handle);
            if (friend != null) {
                friends.add(friend);
            }
        });
        Replication.tell(friends, event);
    }

    /** @param stored the row of a character who is not in the world, {@code null} when it is not known */
    private static FriendView viewOf(int handle, CharacterSummaryRow stored) {
        final Player friend = World.getPlayer(handle);
        final FriendView.FriendViewBuilder view = FriendView.builder()
                .handle(handle)
                .name(CharInfoTable.getInstance().getNameById(handle))
                .online(isKnownOnline(friend));
        if (friend != null) {
            view.level(friend.getLevel()).classId(friend.getPlayerClass().getId());
        } else if (stored != null) {
            view.level(stored.level()).classId(stored.classId());
        }
        return view.build();
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static Friendships getInstance() {
        WorldPartition.assertOwner();
        final Friendships current = instance;
        if (current == null) {
            throw new IllegalStateException("Friendships is used before the Spring context created it.");
        }
        return current;
    }

    /** The rows of the friends are on their way. */
    private record Reading() {}
}
