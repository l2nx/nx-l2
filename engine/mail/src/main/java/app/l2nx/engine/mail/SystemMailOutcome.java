/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.mail;

import lombok.Builder;

/** @param refusal why the mail was refused; {@code null} unless {@link SystemMailResult#REFUSED} */
@Builder(toBuilder = true)
public record SystemMailOutcome(SystemMailResult result, MailRefusal refusal) {
    public static final SystemMailOutcome SENT = new SystemMailOutcome(SystemMailResult.SENT, null);
    public static final SystemMailOutcome FAILED = new SystemMailOutcome(SystemMailResult.FAILED, null);

    public static SystemMailOutcome refused(MailRefusal refusal) {
        return new SystemMailOutcome(SystemMailResult.REFUSED, refusal);
    }
}
