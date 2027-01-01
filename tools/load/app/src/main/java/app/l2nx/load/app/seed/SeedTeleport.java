/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed;

import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.AdminTeleport;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.model.Position;
import lombok.RequiredArgsConstructor;

/**
 * Brings a load bot to its place, with one more teleport for each that failed: on a busy machine an answer comes too late by the
 * clock of the load bot. The time of the run is the limit.
 */
@RequiredArgsConstructor
final class SeedTeleport {
    private static final int NOT_SENT = -1;

    private final Position destination;
    private long failed = NOT_SENT;

    boolean hasLanded(LoadBotView bot) {
        return (failed != NOT_SENT)
                && (bot.position().x() == destination.x())
                && (bot.position().y() == destination.y());
    }

    /** @return {@code null} while the last one has no answer */
    Intent next(LoadBotView bot) {
        final long failedByNow = bot.failedIntents(IntentKind.ADMIN_TELEPORT);
        if (failedByNow <= failed) {
            return null;
        }
        failed = failedByNow;
        return new AdminTeleport(destination);
    }
}
