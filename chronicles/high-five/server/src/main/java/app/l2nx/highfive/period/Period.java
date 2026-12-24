/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.period;

/**
 * Both in milliseconds of the wall clock.
 *
 * @param beginsAt 0 when it is not known
 * @param endsAt the same
 */
public record Period(long beginsAt, long endsAt) {
    public static final Period NONE = new Period(0, 0);
}
