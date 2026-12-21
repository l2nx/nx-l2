/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.freight;

public enum FreightOutcome {
    SENT,
    /** An item or a character is in another transfer, or the transaction did not commit; nothing moved. */
    BUSY,
    /** The receiver's freight has no room, or an adena stack of it would pass the most a character may hold. */
    FREIGHT_FULL
}
