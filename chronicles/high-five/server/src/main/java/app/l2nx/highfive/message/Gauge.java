/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message;

/** What the bar in the middle of the screen measures. */
public enum Gauge {
    CAST,
    /** The time until a bow or a crossbow may shoot again. */
    RELOAD,
    BREATH,
    /** The hunger of the mount, or the time it is rented for. */
    MOUNT
}
