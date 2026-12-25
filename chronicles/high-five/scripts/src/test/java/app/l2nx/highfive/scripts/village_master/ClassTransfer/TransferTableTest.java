/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.village_master.ClassTransfer;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class TransferTableTest {
    private static final Path PAGES = Path.of("data/scripts/village_master/ClassTransfer");

    @Test
    void transfers_shouldLeadToEveryFirstAndSecondClassOnce() {
        final List<PlayerClass> taught = TransferTable.ALL.stream()
                .flatMap(masters -> masters.transfers().stream())
                .map(Transfer::to)
                .toList();

        // An inspector comes of a subclass only.
        assertThat(taught)
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(PlayerClass.values())
                        .filter(playerClass -> (playerClass.level() == 1) || (playerClass.level() == 2))
                        .filter(playerClass -> playerClass != PlayerClass.INSPECTOR)
                        .toList());
    }

    @Test
    void transfer_shouldBeginAtTheClassBefore() {
        assertThat(TransferTable.ALL.stream().flatMap(masters -> masters.transfers().stream()))
                .allMatch(transfer -> transfer.to().getParent() == transfer.from());
    }

    @Test
    void master_shouldStandInOneRow() {
        assertThat(TransferTable.ALL.stream().flatMap(masters -> masters.npcIds().stream()))
                .doesNotHaveDuplicates();
    }

    /** The pages have come in another order for one of them than for the rest. */
    @Test
    void kamaelBelowTheLevel_shouldReadWhetherTheProofIsThere() {
        final List<Masters> kamaels = TransferTable.ALL.stream()
                .filter(masters -> masters.transfers().getFirst().proof().quest() != null)
                .toList();

        assertThat(kamaels).flatExtracting(Masters::transfers).hasSize(6);
        for (Masters masters : kamaels) {
            for (Transfer transfer : masters.transfers()) {
                assertThat(textOf(masters, transfer.tooLowWithoutProof()))
                        .as("neither level nor proof for %s", transfer.to())
                        .contains("either");
                assertThat(textOf(masters, transfer.tooLow()))
                        .as("only the level is missing for %s", transfer.to())
                        .doesNotContain("either");
            }
        }
    }

    private static String textOf(Masters masters, int page) {
        final Path file = PAGES.resolve(masters.page(masters.npcIds().getFirst(), page));
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
