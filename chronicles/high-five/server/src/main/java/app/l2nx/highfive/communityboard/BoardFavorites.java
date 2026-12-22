/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.communityboard.repository.BoardFavoriteRepository;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

/** The board pages a character bookmarked. Answers come on the world loop; a player whose query fails gets a message instead. */
@Component
@SingleWriter
public class BoardFavorites {
    public static final int MAX_PER_CHARACTER = 50;

    private static BoardFavorites instance;

    private final BoardFavoriteRepository favorites;
    private final OwnerQueries queries;

    BoardFavorites(BoardFavoriteRepository favorites, OwnerQueries queries) {
        this.favorites = favorites;
        this.queries = queries;
        instance = this;
    }

    // TODO (#41): callers receive the bean through their constructor.
    public static BoardFavorites getInstance() {
        WorldPartition.assertOwner();
        final BoardFavorites bound = instance;
        if (bound == null) {
            throw new IllegalStateException("BoardFavorites is not bound: the Spring context has not created it");
        }
        return bound;
    }

    /** @param listed newest first */
    public void list(Player player, Consumer<List<BoardFavorite>> listed) {
        WorldPartition.assertOwner();
        final UUID characterId = player.getCharacterId();
        queries.run(player, characterId, () -> favorites.findAllByCharacterId(characterId), listed);
    }

    public void count(Player player, Consumer<Integer> counted) {
        WorldPartition.assertOwner();
        final UUID characterId = player.getCharacterId();
        queries.run(player, characterId, () -> favorites.countByCharacterId(characterId), counted);
    }

    /**
     * A page the character has already is renamed and moves to the top.
     *
     * @param added {@code false} when the character has {@link #MAX_PER_CHARACTER} other pages
     */
    public void add(Player player, String title, String bypass, Consumer<Boolean> added) {
        WorldPartition.assertOwner();
        final UUID characterId = player.getCharacterId();
        final Instant now = ClockBridge.wallClock().instant();
        queries.run(
                player, characterId, () -> favorites.save(characterId, title, bypass, now, MAX_PER_CHARACTER), added);
    }

    /** @param listed what is left, newest first */
    public void delete(Player player, int id, Consumer<List<BoardFavorite>> listed) {
        WorldPartition.assertOwner();
        final UUID characterId = player.getCharacterId();
        queries.run(
                player,
                characterId,
                () -> {
                    favorites.delete(id, characterId);
                    return favorites.findAllByCharacterId(characterId);
                },
                listed);
    }
}
