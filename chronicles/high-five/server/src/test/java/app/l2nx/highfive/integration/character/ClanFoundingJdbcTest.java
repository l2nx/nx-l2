/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clan.ClanFounding;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** A clan and the membership of its founder are stored together, whenever the server dies. */
class ClanFoundingJdbcTest extends ClanLoopFixture {
    private final List<Boolean> answers = new ArrayList<>();

    private static boolean isStoredClan() {
        return JDBC.sql("SELECT EXISTS (SELECT 1 FROM clans WHERE name = 'Newcomers')")
                .query(Boolean.class)
                .single();
    }

    @Test
    void clan_shouldBeStoredWithItsFounder_orNotAtAll() {
        final UUID founderId = storedCharacter();
        JDBC.sql("UPDATE characters SET character_level = 40 WHERE id = ?")
                .param(founderId)
                .update();
        final Player founder = enter(founderId);
        WorldLoopExtension.settle(executor);
        final ClanFounding founding = new ClanFounding(characters, registry, queries);

        WorldLoopExtension.runInPass(() -> founding.found(founder, "Newcomers", answers::add));
        for (int pass = 0; pass < 10; pass++) {
            WorldLoopExtension.runInPass(() -> {});
            while (!executor.isEmpty()) {
                executor.poll().run();
                assertThat(is("SELECT clan_id IS NOT NULL FROM characters WHERE id = ?", founderId))
                        .as("the clan with its founder, or neither")
                        .isEqualTo(isStoredClan());
            }
        }

        assertThat(answers).containsExactly(true);
        assertThat(isStoredClan()).isTrue();
        assertThat(WorldLoopExtension.callInPass(founder::isClanLeader)).isTrue();
    }
}
