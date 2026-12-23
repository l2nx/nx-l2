/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.List;
import lombok.Builder;

/**
 * What a character has who only enchants necklaces and has hennas drawn and erased.
 *
 * @param levels of the necklaces, from the lowest
 */
@Builder(toBuilder = true)
public record Workbench(
        long scrolls, long blessedScrolls, List<Integer> levels, long crystals, int hennas, long dyes, long adena) {
    public Workbench {
        levels = levels.stream().sorted().toList();
    }
}
