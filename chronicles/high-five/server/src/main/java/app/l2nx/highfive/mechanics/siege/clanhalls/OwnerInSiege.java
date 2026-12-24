/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

/** What becomes of the clan that owns a hall when the siege for it comes; it fights in every one. */
public enum OwnerInSiege {
    /** From the end of the registration on the hall belongs to nobody. */
    LEAVES_THE_HALL,
    /** Until the end of the siege, which takes it away unless the owner wins. */
    KEEPS_THE_HALL
}
