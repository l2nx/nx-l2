/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import app.l2nx.engine.core.persistence.query.OwnerQueries;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The queries of the board: the player is told when one gives no answer. */
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class BoardQueries {
    private final OwnerQueries queries;

    /** @param onResult on the world loop */
    <T> void run(Player player, Supplier<T> query, Consumer<T> onResult) {
        queries.run(
                player.getCharacterId(),
                query,
                WorldPartition::offer,
                onResult,
                () -> player.tell(ServerText.BOARD_DOES_NOT_ANSWER));
    }
}
