/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.engine.core.persistence.query.OwnerQueries;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.script.repository.CharacterScriptValueRepository;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.LongConsumer;
import org.springframework.stereotype.Component;

/** What any character of an account has for a {@link CharacterValue}: for something an account gets once, whoever takes it. */
@Component
public class AccountValues {
    // TODO: static bridge for the old scripts, which are no beans; delete with the last of them (#384).
    private static AccountValues current;

    private final CharacterScriptValueRepository values;
    private final OwnerQueries queries;

    AccountValues(CharacterScriptValueRepository values, OwnerQueries queries) {
        this.values = values;
        this.queries = queries;
        current = this;
    }

    public static AccountValues current() {
        return current;
    }

    /**
     * Takes in the characters that are loaded now: one of them may save a later value after the read and be gone before the answer. Who asks
     * again later, or may meet a character that is loaded after the question, adds {@link #latest}.
     *
     * @param result on a later pass, 0 when no character has one; not called when the player has left meanwhile
     */
    public void findStored(Player player, CharacterValue value, LongConsumer result) {
        WorldPartition.assertOwner();
        final int handle = player.getObjectId();
        final UUID accountId = player.getAccountId();
        final List<Player> loaded =
                List.copyOf(WorldPartition.loadedGameAccounts().charactersOf(accountId));
        queries.run(
                player.getCharacterId(),
                () -> values.findLatestOfAccount(
                        accountId, value.name().script(), value.name().name()),
                WorldPartition::offer,
                stored -> {
                    if (World.getPlayer(handle) == player) {
                        result.accept(latestOf(loaded, value, stored));
                    }
                },
                () -> {});
    }

    /** Also of characters without a client, such as one that keeps an offline store. */
    public long latest(Player player, CharacterValue value, long stored) {
        WorldPartition.assertOwner();
        return latestOf(WorldPartition.loadedGameAccounts().charactersOf(player.getAccountId()), value, stored);
    }

    private static long latestOf(Collection<Player> characters, CharacterValue value, long stored) {
        long latest = stored;
        for (Player character : characters) {
            latest = Math.max(latest, value.of(character));
        }
        return latest;
    }
}
