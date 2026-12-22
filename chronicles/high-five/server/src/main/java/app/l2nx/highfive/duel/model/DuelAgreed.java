/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel.model;

import app.l2nx.highfive.entity.ComponentKey;

/** The player waits for the start of a duel both sides have agreed to. */
public record DuelAgreed() {
    public static final ComponentKey<DuelAgreed> KEY = ComponentKey.of(DuelAgreed.class);
}
