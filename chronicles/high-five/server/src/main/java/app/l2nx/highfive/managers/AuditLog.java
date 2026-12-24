/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.highfive.entity.actor.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** What a character was found to have and must not have, for the staff to look into. */
public final class AuditLog {
    private static final Logger AUDIT_LOG = LoggerFactory.getLogger("audit");

    private AuditLog() {}

    public static void found(Player player, String what) {
        AUDIT_LOG.warn("{}: {}", player, what);
    }
}
