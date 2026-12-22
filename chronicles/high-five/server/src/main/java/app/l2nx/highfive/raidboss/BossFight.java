/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss;

/** What a game master may do with the fight of an epic boss. Each answers whether the fight was in a state for it. */
public interface BossFight {
    boolean skipWaiting();

    boolean respawn();

    boolean removeMinions();

    boolean abort();
}
