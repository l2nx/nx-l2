/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

/** Of a pet or a servitor, for its owner alone. */
public interface SummonStateView {
    int level();

    long exp();

    /** What its level begins with. */
    long levelExp();

    /** 0 on the last level. */
    long nextLevelExp();

    long sp();

    /** The food of a pet, the time a servitor has left. */
    int feed();

    int maxFeed();

    int load();

    int maxLoad();

    boolean mountable();

    int soulshotsPerHit();

    int spiritshotsPerHit();
}
