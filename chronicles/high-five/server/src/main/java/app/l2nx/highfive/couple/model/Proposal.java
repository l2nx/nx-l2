/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple.model;

import app.l2nx.highfive.entity.ComponentKey;

/**
 * Somebody asked the player to get engaged and waits for the answer.
 * @param until game time in milliseconds when the client closes the question
 */
public record Proposal(int suitor, long until) {
    public static final ComponentKey<Proposal> KEY = ComponentKey.of(Proposal.class);
}
