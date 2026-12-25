/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import java.util.Map;
import lombok.Builder;

/**
 * Why a player cannot begin a quest.
 *
 * @param values what the places of the page stand for
 */
@Builder(toBuilder = true)
public record Refusal(String page, Map<String, String> values) {
    public static Refusal of(String page) {
        return new Refusal(page, Map.of());
    }
}
