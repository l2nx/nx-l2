/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.security;

import lombok.Builder;

/** @param attempts the wrong ones in a row, this one included */
@Builder(toBuilder = true)
public record SecondaryPasswordCheck(Status status, int attempts) {
    public enum Status {
        ACCEPTED,
        WRONG,
        /** The last attempt allowed was wrong, or an earlier one was and its ban is not issued yet. */
        EXHAUSTED,
        /** The check did not finish; its attempt may already be counted. */
        UNAVAILABLE
    }
}
