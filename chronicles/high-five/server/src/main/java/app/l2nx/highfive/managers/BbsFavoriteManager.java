/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.forum.model.BbsFavorite;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class BbsFavoriteManager {
    private static final Comparator<BbsFavorite> NEWEST_FIRST = Comparator.comparing(BbsFavorite::addedAt)
            .thenComparingInt(BbsFavorite::id)
            .reversed();

    private static BbsFavoriteManager instance;

    private final JdbcAggregateOperations template;
    private final BackgroundQueries queries;

    public BbsFavoriteManager(JdbcAggregateOperations template, BackgroundQueries queries) {
        this.template = template;
        this.queries = queries;
        instance = this;
    }

    /**
     * @return the favorites, newest first
     */
    public List<BbsFavorite> findFavorites(Player player) {
        WorldPartition.assertOwner();
        return player.getBbsFavorites().values().stream().sorted(NEWEST_FIRST).toList();
    }

    public int countFavorites(Player player) {
        WorldPartition.assertOwner();
        return player.getBbsFavorites().size();
    }

    /**
     * Adds the link, or renames and moves to the top a link already bookmarked. A new link's id comes from the
     * database, so it enters memory once its row is inserted.
     *
     * @param added on the world loop, once the list holds the link
     */
    public void addFavorite(Player player, String title, String bypass, Instant now, Runnable added) {
        WorldPartition.assertOwner();
        if (renamed(player, title, bypass, now)) {
            added.run();
            return;
        }

        final UUID characterId = player.getCharacterId();
        // A deleted link keeps its row until the character's window, and the unique bypass would refuse the new one.
        WorldPartition.writeBehind().save(characterId, CommitMode.SYNCHRONOUS, saved -> {
            if (saved instanceof SaveOutcome.Failed failed) {
                log.error("Favorite {} of {} not added", bypass, characterId, failed.cause());
                return;
            }
            final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
            inFlight.whenIdle(characterId, () -> {
                if (renamed(player, title, bypass, now)) {
                    added.run();
                    return;
                }
                inFlight.tryBegin(characterId);
                queries.run(
                        () -> template.insert(BbsFavorite.builder()
                                .characterId(characterId)
                                .title(title)
                                .bypass(bypass)
                                .addedAt(now)
                                .build()),
                        WorldPartition::offer,
                        stored -> {
                            // The shutdown may have released the character meanwhile: its next load reads the link.
                            final Optional<CharacterAggregate> held = heldBy(characterId, player);
                            held.ifPresent(character -> {
                                character.bbsFavorites().committedElsewhere(Map.of(stored.id(), stored), List.of());
                                player.getBbsFavorites().put(stored.id(), stored);
                            });
                            inFlight.end(characterId);
                            if (held.isPresent()) {
                                added.run();
                            }
                        },
                        failure -> {
                            log.error("Favorite {} of {} not added", bypass, characterId, failure);
                            inFlight.end(characterId);
                        });
            });
        });
    }

    private static Optional<CharacterAggregate> heldBy(UUID characterId, Player player) {
        return WorldPartition.writeBehind()
                .find(characterId)
                .filter(aggregate -> aggregate instanceof CharacterAggregate character && character.player() == player)
                .map(CharacterAggregate.class::cast);
    }

    private static boolean renamed(Player player, String title, String bypass, Instant now) {
        final Map<Integer, BbsFavorite> favorites = player.getBbsFavorites();
        for (BbsFavorite favorite : favorites.values()) {
            if (favorite.bypass().equals(bypass)) {
                favorites.put(
                        favorite.id(),
                        favorite.toBuilder().title(title).addedAt(now).build());
                return true;
            }
        }
        return false;
    }

    public boolean deleteFavorite(Player player, int favoriteId) {
        WorldPartition.assertOwner();
        return player.getBbsFavorites().remove(favoriteId) != null;
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static BbsFavoriteManager getInstance() {
        WorldPartition.assertOwner();
        final BbsFavoriteManager current = instance;
        if (current == null) {
            throw new IllegalStateException("BbsFavoriteManager is used before the Spring context created it.");
        }
        return current;
    }
}
