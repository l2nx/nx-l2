/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Map;

/**
 * @param points SP, or the reputation of the clan
 * @param items pieces by template
 */
public record SkillPrice(long points, Map<Integer, Long> items) {
    public SkillPrice {
        items = Map.copyOf(items);
    }
}
