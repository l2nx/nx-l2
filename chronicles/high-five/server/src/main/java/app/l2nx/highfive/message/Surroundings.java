/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message;

/** What the compass of the client says about the place a player is at. */
public enum Surroundings {
    /** A zone with rules of its own for skills or movement. */
    ALTERED,
    SIEGE,
    PVP,
    SEVEN_SIGNS,
    PEACE,
    GENERAL
}
