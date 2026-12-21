/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.mechanics.punishment;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.handler.IPunishmentHandler;
import app.l2nx.highfive.handler.PunishmentHandler;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.Getter;

/**
 * @author UnAfraid
 */
public class PunishmentTask implements Runnable {

    // Given before the first insert attempt, so an attempt after a commit whose answer was lost inserts nothing.
    @Getter
    private final UUID id;

    private final Object key;

    @Getter
    private final PunishmentAffect affect;

    @Getter
    private final PunishmentType type;

    @Getter
    private final long expirationTime;

    @Getter
    private final String reason;

    @Getter
    private final String punishedBy;

    // False for a punishment kept in memory only, which never touches the database.
    private final boolean persistent;

    @Getter
    private boolean stored;

    // Epoch ms of the end, 0 while active; written by stored() when the end preceded the insert.
    private long endedAt;

    // Stored with the end, null when the login server is not to hear of it.
    private LoginCommand lift;

    private ScheduledFuture<?> task = null;

    public PunishmentTask(
            Object key,
            PunishmentAffect affect,
            PunishmentType type,
            long expirationTime,
            String reason,
            String punishedBy) {
        this(EntityIds.next(), key, affect, type, expirationTime, reason, punishedBy, true, false);
    }

    /** A punishment read back from its row. */
    public static PunishmentTask loaded(
            UUID id,
            Object key,
            PunishmentAffect affect,
            PunishmentType type,
            long expirationTime,
            String reason,
            String punishedBy) {
        return new PunishmentTask(id, key, affect, type, expirationTime, reason, punishedBy, true, true);
    }

    /** A punishment kept in memory only, such as the blocks a skill starts: it has no row. */
    public static PunishmentTask inMemory(
            Object key, PunishmentAffect affect, PunishmentType type, String reason, String punishedBy) {
        return new PunishmentTask(null, key, affect, type, 0, reason, punishedBy, false, false);
    }

    /**
     * @param key the key in any form {@link PunishmentManager#normalizeKey} accepts for the affect
     */
    private PunishmentTask(
            UUID id,
            Object key,
            PunishmentAffect affect,
            PunishmentType type,
            long expirationTime,
            String reason,
            String punishedBy,
            boolean persistent,
            boolean isStored) {
        this.id = id;
        this.persistent = persistent;
        this.key = PunishmentManager.normalizeKey(key, affect);
        this.affect = affect;
        this.type = type;
        this.expirationTime = expirationTime;
        this.reason = reason;
        this.punishedBy = punishedBy;
        stored = isStored;
        startPunishment();
    }

    /**
     * @return the account id, character object id, address or hardware id, by affect
     */
    public Object getKey() {
        return key;
    }

    /**
     * @return {@code true} if current punishment task has expired, {@code false} otherwise.
     */
    public boolean isExpired() {
        return (expirationTime > 0) && (ClockBridge.wallMillis() > expirationTime);
    }

    /**
     * Activates the punishment task.
     */
    private void startPunishment() {
        if (isExpired()) {
            return;
        }

        onStart();
        if (expirationTime > 0) // Has expiration?
        {
            task = WorldPartition.loop()
                    .schedule(this, expirationTime - ClockBridge.wallMillis(), TimeUnit.MILLISECONDS);
        }
    }

    /**
     * @param lift the command that lifts an account ban at the login server, {@code null} for none
     */
    public void stopPunishment(LoginCommand lift) {
        abortTask();
        this.lift = lift;
        onEnd();
    }

    /**
     * Aborts the scheduled task.
     */
    private void abortTask() {
        if (task == null) {
            return;
        }

        if (!task.isCancelled() && !task.isDone()) {
            task.cancel(false);
        }

        task = null;
    }

    /**
     * Store and activate punishment upon start.
     */
    private void onStart() {
        if (persistent && !stored) {
            PunishmentManager.getInstance().store(this);
        }

        final IPunishmentHandler handler = PunishmentHandler.getInstance().getHandler(type);
        if (handler != null) {
            handler.onStart(this);
        }
    }

    /**
     * Remove and deactivate punishment when it ends.
     */
    private void onEnd() {
        endedAt = ClockBridge.wallMillis();
        if (stored) {
            PunishmentManager.getInstance().updateExpiration(this, endedAt, lift);
        }

        final IPunishmentHandler handler = PunishmentHandler.getInstance().getHandler(type);
        if (handler != null) {
            handler.onEnd(this);
        }
    }

    /**
     * On the world loop, once the row of a new punishment is stored.
     */
    public void stored() {
        stored = true;
        if (endedAt > 0) {
            PunishmentManager.getInstance().updateExpiration(this, endedAt, lift);
        }
    }

    @Override
    public void run() {
        PunishmentManager.getInstance().expirePunishment(key, affect, type);
    }
}
