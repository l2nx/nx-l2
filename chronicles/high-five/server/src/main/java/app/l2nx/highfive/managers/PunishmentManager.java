/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.managers;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.holders.PunishmentHolder;
import app.l2nx.highfive.data.sql.CharacterAccessTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.IllegalActionPunishmentType;
import app.l2nx.highfive.entity.actor.tasks.player.IllegalPlayerActionTask;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.world.PunishmentRepository;
import app.l2nx.highfive.repository.world.model.Punishment;
import app.l2nx.network.channel.guard.SourceAddress;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Punishment keys are typed by affect: the account id ({@link UUID}) for {@link PunishmentAffect#ACCOUNT}, the
 * character object id ({@link Integer}) for {@link PunishmentAffect#CHARACTER}, the address or hardware id
 * ({@link String}) for {@link PunishmentAffect#IP} and {@link PunishmentAffect#HWID}. An IP key is the
 * {@link SourceAddress} form, so an IPv6 punishment covers its /64.
 * @author UnAfraid, Skache
 */
@Slf4j
@Component
public class PunishmentManager {
    private static volatile PunishmentManager instance;

    // Filled once here and never changed: the IP ban check at connection accept reads it off the loop.
    private final Map<PunishmentAffect, PunishmentHolder> tasks = new EnumMap<>(PunishmentAffect.class);

    private final PunishmentRepository punishmentRepository;
    private final CharacterRepository characterRepository;
    private final CharacterAccessTable characterAccess;
    private final BackgroundQueries queries;
    private final TransactionTemplate transactionTemplate;
    private final LoginService login;

    public PunishmentManager(
            PunishmentRepository punishmentRepository,
            CharacterRepository characterRepository,
            CharacterAccessTable characterAccess,
            BackgroundQueries queries,
            TransactionTemplate transactionTemplate,
            LoginService login) {
        this.punishmentRepository = punishmentRepository;
        this.characterRepository = characterRepository;
        this.characterAccess = characterAccess;
        this.queries = queries;
        this.transactionTemplate = transactionTemplate;
        this.login = login;
        for (PunishmentAffect affect : PunishmentAffect.values()) {
            tasks.put(affect, new PunishmentHolder());
        }
        instance = this;
    }

    @StartupPass
    public void load() {
        int initiated = 0;
        int expired = 0;

        // Load punishments.
        try {
            for (Punishment punishment : punishmentRepository.findAll()) {
                final long expirationTime = epochMillisOrZero(punishment.expiration());
                if ((expirationTime > 0) && (ClockBridge.wallMillis() > expirationTime)) // expired task.
                {
                    expired++;
                } else {
                    initiated++;
                    final PunishmentTask loaded = PunishmentTask.loaded(
                            punishment.id(),
                            keyOf(punishment),
                            punishment.affect(),
                            punishment.type(),
                            expirationTime,
                            punishment.reason(),
                            punishment.punishedBy());
                    final PunishmentTask inForce = getPunishment(loaded.getKey(), loaded.getAffect(), loaded.getType());
                    if ((inForce == null) || loaded.outlasts(inForce)) {
                        begin(loaded);
                    }
                }
            }
        } catch (DataAccessException e) {
            log.warn("Error while loading punishments: {}", e.getMessage());
        }

        log.info("Loaded {} active and {} expired punishments.", initiated, expired);
    }

    private static Object keyOf(Punishment punishment) {
        return switch (punishment.affect()) {
            case ACCOUNT -> punishment.accountId();
            case CHARACTER -> punishment.characterId();
            case IP -> punishment.ip();
            case HWID -> punishment.hwid();
        };
    }

    /**
     * @throws IllegalArgumentException when the key cannot be one of the affect, an account name for an account
     *     punishment among them
     */
    public static Object normalizeKey(Object key, PunishmentAffect affect) {
        return switch (affect) {
            case ACCOUNT -> key instanceof UUID accountId ? accountId : UUID.fromString(String.valueOf(key));
            case CHARACTER -> key instanceof Integer objectId ? objectId : Integer.valueOf(String.valueOf(key));
            case IP -> SourceAddress.key(String.valueOf(key));
            case HWID -> String.valueOf(key);
        };
    }

    public void store(PunishmentTask task) {
        final Object key = task.getKey();
        final PunishmentAffect affect = task.getAffect();
        final Punishment row = Punishment.builder()
                .id(task.getId())
                .affect(affect)
                .accountId(affect == PunishmentAffect.ACCOUNT ? (UUID) key : null)
                .characterId(affect == PunishmentAffect.CHARACTER ? (Integer) key : null)
                .ip(affect == PunishmentAffect.IP ? (String) key : null)
                .hwid(affect == PunishmentAffect.HWID ? (String) key : null)
                .type(task.getType())
                .expiration(instantOrNull(task.getExpirationTime()))
                .reason(task.getReason())
                .punishedBy(task.getPunishedBy())
                .build();
        final LoginCommand command = isAccountBan(task) ? banCommand(task) : null;
        // The command is sent only after the commit.
        queries.runUntilCommitted(
                "Store of punishment " + task.getId() + " (" + affect + " " + task.getType() + ")",
                () -> transactionTemplate.execute(status -> {
                    punishmentRepository.insert(row);
                    return Optional.ofNullable(command).map(login::storeCommand);
                }),
                WorldPartition::offer,
                stored -> {
                    task.stored();
                    stored.ifPresent(login::sendCommand);
                });
    }

    /**
     * @param expiration epoch milliseconds, the time the punishment ended
     * @param lift stored with the end and sent once it commits, {@code null} for none
     */
    public void updateExpiration(PunishmentTask task, long expiration, LoginCommand lift) {
        final UUID id = task.getId();
        queries.runUntilCommitted(
                "End of punishment " + id,
                () -> transactionTemplate.execute(status -> {
                    punishmentRepository.updateExpiration(id, instantOrNull(expiration));
                    return Optional.ofNullable(lift).map(login::storeCommand);
                }),
                WorldPartition::offer,
                stored -> stored.ifPresent(login::sendCommand));
    }

    private static boolean isAccountBan(PunishmentTask task) {
        return (task.getAffect() == PunishmentAffect.ACCOUNT) && (task.getType() == PunishmentType.BAN);
    }

    private LoginCommand banCommand(PunishmentTask task) {
        final UUID accountId = (UUID) task.getKey();
        return task.getExpirationTime() > 0
                ? login.bannedUntil(accountId, Instant.ofEpochMilli(task.getExpirationTime()), null)
                : login.accessLevel(accountId, -1);
    }

    private LoginCommand liftCommand(PunishmentTask task) {
        final UUID accountId = (UUID) task.getKey();
        return task.getExpirationTime() > 0
                ? login.bannedUntil(accountId, null, null)
                : login.accessLevel(accountId, 0);
    }

    public void findAccountId(int objectId, Consumer<Optional<UUID>> found) {
        queries.run(() -> characterRepository.findAccountId(objectId), WorldPartition::offer, found);
    }

    /** @return {@code false} when one of its type is in force that ends no sooner: then nothing changes */
    public boolean startPunishment(PunishmentTask task) {
        final PunishmentTask inForce = getPunishment(task.getKey(), task.getAffect(), task.getType());
        if (task.isExpired() || ((inForce != null) && !task.outlasts(inForce))) {
            return false;
        }

        if (inForce != null) {
            // The login server keeps the date and the ban for ever apart: lifting the new one would leave the date.
            final boolean dateLeft =
                    isAccountBan(inForce) && (inForce.getExpirationTime() > 0) && (task.getExpirationTime() == 0);
            inForce.replaced(dateLeft ? liftCommand(inForce) : null);
        }

        begin(task);
        if (isCharacterBan(task)) {
            changeCharAccessLevel((Integer) task.getKey(), -1);
        }
        return true;
    }

    private void begin(PunishmentTask task) {
        tasks.get(task.getAffect()).addPunishment(task);
        task.start();
    }

    /** The end of what {@link PunishmentTask#inMemory} started; a punishment an admin gave stays. */
    public void stopInMemory(Object key, PunishmentAffect affect, PunishmentType type) {
        final PunishmentTask task = getPunishment(key, affect, type);
        if ((task != null) && !task.isPersistent()) {
            end(task, null);
        }
    }

    /** An explicit stop, an admin's unban among them: the login server lifts an account ban too. */
    public void stopPunishment(Object key, PunishmentAffect affect, PunishmentType type) {
        final PunishmentTask task = getPunishment(key, affect, type);
        if (task != null) {
            end(task, isAccountBan(task) ? liftCommand(task) : null);
        }
    }

    /**
     * The punishment ran out: the login server ends a timed account ban by its own time, so it is not told. One that
     * was replaced by another of its type ends nothing.
     */
    public void expirePunishment(PunishmentTask task) {
        if (getPunishment(task.getKey(), task.getAffect(), task.getType()) == task) {
            end(task, null);
        }
    }

    private void end(PunishmentTask task, LoginCommand lift) {
        tasks.get(task.getAffect()).remove(task);
        task.stop(lift);
        if (isCharacterBan(task)) {
            changeCharAccessLevel((Integer) task.getKey(), 0);
        }
    }

    private static boolean isCharacterBan(PunishmentTask task) {
        return (task.getAffect() == PunishmentAffect.CHARACTER) && (task.getType() == PunishmentType.BAN);
    }

    private void changeCharAccessLevel(int objectId, int lvl) {
        characterAccess.setAccessLevel(objectId, lvl, player -> player.setAccessLevel(lvl));
    }

    /** Whether the character may not enter: a ban of its own, of its account, its address or its hardware. */
    public boolean isBanned(GameClient client, int characterHandle) {
        return hasPunishment(characterHandle, PunishmentAffect.CHARACTER, PunishmentType.BAN)
                || hasPunishment(client.getAccountId(), PunishmentAffect.ACCOUNT, PunishmentType.BAN)
                || hasPunishment(client.getIp(), PunishmentAffect.IP, PunishmentType.BAN)
                || client.isPunishedByHardware(PunishmentType.BAN);
    }

    public boolean hasPunishment(Object key, PunishmentAffect affect, PunishmentType type) {
        return getPunishment(key, affect, type) != null;
    }

    public long getPunishmentExpiration(Object key, PunishmentAffect affect, PunishmentType type) {
        final PunishmentTask p = getPunishment(key, affect, type);
        return p != null ? p.getExpirationTime() : 0;
    }

    public PunishmentTask getPunishment(Object key, PunishmentAffect affect, PunishmentType type) {
        return tasks.get(affect).getPunishment(String.valueOf(normalizeKey(key, affect)), type);
    }

    public static void handleIllegalPlayerAction(Player actor, String message, IllegalActionPunishmentType punishment) {
        WorldPartition.loop()
                .schedule(new IllegalPlayerActionTask(actor, message, punishment), 5000, TimeUnit.MILLISECONDS);
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static PunishmentManager getInstance() {
        final PunishmentManager current = instance;
        if (current == null) {
            throw new IllegalStateException("PunishmentManager is used before the Spring context created it.");
        }
        return current;
    }
}
