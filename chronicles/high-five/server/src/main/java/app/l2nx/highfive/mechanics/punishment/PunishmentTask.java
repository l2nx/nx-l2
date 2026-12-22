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
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IPunishmentHandler;
import app.l2nx.highfive.handler.PunishmentHandler;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.network.channel.guard.SourceAddress;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * @author UnAfraid
 */
@Slf4j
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
        this(EntityIds.next(), key, affect, type, expirationTime, reason, punishedBy, false);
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
        return new PunishmentTask(id, key, affect, type, expirationTime, reason, punishedBy, true);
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
            boolean isStored) {
        this.id = id;
        this.key = PunishmentManager.normalizeKey(key, affect);
        this.affect = affect;
        this.type = type;
        // Admin commands say -1 for ever.
        this.expirationTime = Math.max(expirationTime, 0);
        this.reason = reason;
        this.punishedBy = punishedBy;
        stored = isStored;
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

    /** The punishment is already in memory, so whatever fails here, it stays in force. */
    public void start() {
        if (!stored) {
            PunishmentManager.getInstance().store(this);
        }

        if (expirationTime > 0) {
            task = WorldPartition.loop()
                    .schedule(this, expirationTime - ClockBridge.wallMillis(), TimeUnit.MILLISECONDS);
        }

        tellHandler("start", handler -> handler.onStart(this));
    }

    public boolean outlasts(PunishmentTask other) {
        return (other.expirationTime > 0) && ((expirationTime == 0) || (expirationTime > other.expirationTime));
    }

    /** Another one takes over: the row ends, the players notice nothing. */
    public void replaced(LoginCommand lift) {
        endRow(lift);
    }

    /**
     * @param lift the command that lifts an account ban at the login server, {@code null} for none
     */
    public void stop(LoginCommand lift) {
        endRow(lift);
        tellHandler("end", handler -> handler.onEnd(this));
    }

    private void endRow(LoginCommand lift) {
        if (task != null) {
            task.cancel(false);
            task = null;
        }

        this.lift = lift;
        endedAt = ClockBridge.wallMillis();
        if (stored) {
            PunishmentManager.getInstance().updateExpiration(this, endedAt, lift);
        }
    }

    private void tellHandler(String step, Consumer<IPunishmentHandler> call) {
        final IPunishmentHandler handler = PunishmentHandler.getInstance().getHandler(type);
        if (handler == null) {
            return;
        }

        try {
            call.accept(handler);
        } catch (RuntimeException e) {
            log.warn("The players did not notice the {} of {} for {} {}", step, type, affect, key, e);
        }
    }

    /** Every player online the punishment covers; one that fails does not spare the others. */
    public void forEachOnlinePlayer(Consumer<Player> action) {
        for (Player player : onlinePlayers()) {
            try {
                action.accept(player);
            } catch (RuntimeException e) {
                log.warn("{} of {} {} did not reach {}", type, affect, key, player, e);
            }
        }
    }

    /** The players online the punishment covers now; a list of its own, since a ban takes them out of the world. */
    List<Player> onlinePlayers() {
        return switch (affect) {
            case CHARACTER -> {
                final Player player = World.getPlayer((Integer) key);
                yield player == null ? List.of() : List.of(player);
            }
            // Not through the client: an offline trader has none.
            case ACCOUNT ->
                World.getPlayers().stream()
                        .filter(player -> key.equals(player.getAccountId()))
                        .toList();
            case IP ->
                World.getPlayers().stream()
                        .filter(player ->
                                SourceAddress.key(player.getIPAddress()).equals(key))
                        .toList();
            case HWID ->
                World.getPlayers().stream()
                        .filter(player -> (player.getClient() != null)
                                && key.equals(player.getClient().getMacAddress()))
                        .toList();
        };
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
        PunishmentManager.getInstance().expirePunishment(this);
    }
}
