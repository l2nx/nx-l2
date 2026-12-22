/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

/** For the owner alone. */
public interface ProgressView {
    long exp();

    /** From 0 to 1 of the way to the next level. */
    double levelShare();

    long sp();

    int load();

    int maxLoad();

    int inventoryLimit();

    int fame();

    int pkKills();

    int pvpKills();

    int recommendationsLeft();

    int vitality();

    boolean crafts();

    int clanPrivileges();
}
