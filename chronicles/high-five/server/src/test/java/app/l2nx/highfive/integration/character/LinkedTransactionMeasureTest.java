/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Timeout(3_000)
class LinkedTransactionMeasureTest extends CharacterLoopFixture {
    @ParameterizedTest
    @ValueSource(ints = {50, 50, 500, 2_500})
    void measure(int members) {
        final List<Player> players = new ArrayList<>();
        final List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < members; i++) {
            final UUID id = storedCharacter();
            for (int item = 0; item < 46; item++) {
                insertItem(id, STONE_ID, 1);
            }
            players.add(login(id));
            ids.add(id);
        }
        for (int round = 0; round < 3; round++) {
            WorldLoopExtension.runInPass(() -> {
                players.forEach(player -> ItemTransfers.take(
                        ItemProcessType.NONE, player, player.getInventory().getAdenaInstance(), 1, null));
                WorldPartition.writeBehind().link(ids, List.of());
            });
            WorldLoopExtension.passAfter(Duration.ZERO);
            unanswered = 1;
            time(members, round, "ordinary, then fails");
            WorldLoopExtension.passAfter(Duration.ZERO);
            for (int second = 0; executor.isEmpty() && (second < 10); second++) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }
            time(members, round, "against the database");
            WorldLoopExtension.settle(executor);
        }
    }

    private void time(int members, int round, String what) {
        if (executor.size() != 1) {
            throw new IllegalStateException(executor.size() + " writes, not one");
        }
        final long startedAt = System.nanoTime();
        executor.poll().run();
        System.out.println("MEASURED members " + members + " round " + round + " " + what + " ms "
                + (System.nanoTime() - startedAt) / 1_000_000);
    }
}
