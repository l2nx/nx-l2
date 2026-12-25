/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.village_master.ClassTransfer;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class TransferTableTest {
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
}
