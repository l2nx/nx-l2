/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.List;
import lombok.Builder;

/**
 * What a character has who only enchants.
 *
 * @param levels of the necklaces, from the lowest
 */
@Builder(toBuilder = true)
public record Workbench(long scrolls, long blessedScrolls, List<Integer> levels, long crystals) {
    public Workbench {
        levels = levels.stream().sorted().toList();
    }
}
