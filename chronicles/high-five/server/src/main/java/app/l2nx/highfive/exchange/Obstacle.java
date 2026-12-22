/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange;

/** Why a character cannot exchange now. */
enum Obstacle {
    NOT_AUTHORIZED,
    REPORTED,
    /** The client is gone, the character is still in the world. */
    OFFLINE,
    DEAD,
    TELEPORTING,
    IN_OLYMPIAD,
    CHAOTIC,
    JAILED,
    STORE_OPEN
}
