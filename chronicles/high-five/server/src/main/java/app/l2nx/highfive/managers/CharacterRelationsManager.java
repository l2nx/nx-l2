/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterSummaryRow;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.repository.social.model.CharacterRelation;
import app.l2nx.highfive.repository.social.model.RelationType;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Relations between characters. A loaded character's relations live in its memory and are saved with it; only the
 * side of a character not in memory is written here.
 */
@Slf4j
@Component
@SingleWriter
public class CharacterRelationsManager {
    private static CharacterRelationsManager instance;

    private final CharacterRelationRepository relationRepository;
    private final CharacterRepository characterRepository;
    private final BackgroundQueries queries;

    public CharacterRelationsManager(
            CharacterRelationRepository relationRepository,
            CharacterRepository characterRepository,
            BackgroundQueries queries) {
        this.relationRepository = relationRepository;
        this.characterRepository = characterRepository;
        this.queries = queries;
        instance = this;
    }

    /** Both characters are in the world: an invitation is answered in it. */
    public void addFriendship(Player player, Player friend) {
        WorldPartition.assertOwner();
        player.addFriend(friend.getObjectId());
        friend.addFriend(player.getObjectId());
    }

    /**
     * Takes each character out of the other's friend list; blocks stay. A friend being loaded read the friendship
     * before the removal, so its side is decided once it is settled.
     *
     * @param loadedFriend told the friend once its memory forgot the friendship, when the friend is loaded
     */
    public void removeFriendship(Player player, int friendHandle, Consumer<Player> loadedFriend) {
        WorldPartition.assertOwner();
        player.removeFriend(friendHandle);
        forgetFriend(friendHandle, player.getObjectId(), player.getCharacterId(), loadedFriend);
    }

    /**
     * An offline friend's row is deleted as a write of that character: a load waits for it, so it cannot read the
     * friendship the delete is about to remove.
     */
    private void forgetFriend(int friendHandle, int playerHandle, UUID playerId, Consumer<Player> loadedFriend) {
        OfflineRows.whenSettled(friendHandle, () -> {
            final Player friend = World.getPlayer(friendHandle);
            if (friend != null) {
                friend.removeFriend(playerHandle);
                loadedFriend.accept(friend);
                return;
            }
            IdManager.getInstance().findId(friendHandle).ifPresent(friendId -> {
                final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
                if (!inFlight.tryBegin(friendId)) {
                    inFlight.whenIdle(friendId, () -> forgetFriend(friendHandle, playerHandle, playerId, loadedFriend));
                    return;
                }
                queries.run(
                        () -> {
                            relationRepository.deleteById(CharacterRelation.Key.builder()
                                    .characterId(friendId)
                                    .targetCharacterId(playerId)
                                    .relation(RelationType.FRIEND)
                                    .build());
                            return friendId;
                        },
                        WorldPartition::offer,
                        inFlight::end,
                        failure -> {
                            log.error(
                                    "Friendship of offline character {} with {} not deleted",
                                    friendId,
                                    playerId,
                                    failure);
                            inFlight.end(friendId);
                        });
            });
        });
    }

    /**
     * Reads the rows of the given characters off the loop.
     *
     * @param onRead on the world loop: the rows by handle; a character without a row is absent
     */
    public void findSummaries(
            Collection<Integer> characterHandles, Consumer<Map<Integer, CharacterSummaryRow>> onRead) {
        WorldPartition.assertOwner();
        final IdManager ids = IdManager.getInstance();
        final List<UUID> characterIds = characterHandles.stream()
                .map(ids::findId)
                .flatMap(Optional::stream)
                .toList();
        queries.run(
                () -> characterRepository.findSummaries(characterIds),
                WorldPartition::offer,
                rows -> onRead.accept(
                        rows.stream().collect(Collectors.toMap(CharacterSummaryRow::objectId, Function.identity()))));
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static CharacterRelationsManager getInstance() {
        WorldPartition.assertOwner();
        final CharacterRelationsManager current = instance;
        if (current == null) {
            throw new IllegalStateException("CharacterRelationsManager is used before the Spring context created it.");
        }
        return current;
    }
}
