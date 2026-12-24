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

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.events.Containers;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogin;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogout;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.account.AccountPremiumRepository;
import app.l2nx.highfive.repository.account.model.AccountPremium;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * Premium status of an account or, with {@code AccountWidePremium=false}, of a single character. Every method names
 * the holder by a character: with an account-wide premium, the character's account holds it.
 *
 * @author Mobius
 */
@Component
@SingleWriter
public class PremiumManager {
    private static PremiumManager instance;

    private final AccountPremiumRepository accountPremiumRepository;
    private final CharacterPremiumRepository characterPremiumRepository;
    private final CharacterRepository characterRepository;
    private final JdbcAggregateOperations template;
    private final BackgroundQueries queries;
    private final PlayerPersistenceManager persistence;

    private final Map<UUID, Instant> accountPremiums = new HashMap<>();

    // By the object id of the online character.
    private final Int2ObjectMap<ScheduledFuture<?>> expireTasks = new Int2ObjectLinkedOpenHashMap<>();

    private final ListenersContainer listenerContainer = Containers.Players();

    private final Consumer<OnPlayerLogin> playerLoginEvent = event -> {
        final Player player = event.player();
        final long now = ClockBridge.wallMillis();
        final long premiumExpiration = getPremiumExpiration(player);
        if (premiumExpiration > now) {
            Premiums.begin(player);
        } else {
            Premiums.end(player);
        }
        if (Premiums.isOn(player)) {
            startExpireTask(player, premiumExpiration - now);
        } else if (premiumExpiration > 0) {
            deletePremium(player);
        }
    };

    private final Consumer<OnPlayerLogout> playerLogoutEvent = event -> stopExpireTask(event.player());

    public PremiumManager(
            AccountPremiumRepository accountPremiumRepository,
            CharacterPremiumRepository characterPremiumRepository,
            CharacterRepository characterRepository,
            JdbcAggregateOperations template,
            BackgroundQueries queries,
            PlayerPersistenceManager persistence) {
        this.accountPremiumRepository = accountPremiumRepository;
        this.characterPremiumRepository = characterPremiumRepository;
        this.characterRepository = characterRepository;
        this.template = template;
        this.queries = queries;
        this.persistence = persistence;
        instance = this;
    }

    /** Runs in the startup pass, which may read on the loop. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        if (PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            for (AccountPremium premium : accountPremiumRepository.findAll()) {
                accountPremiums.put(premium.accountId(), premium.endsAt());
                register(premium.accountId(), List.of(premium));
            }
        }
        listenerContainer.addListener(
                new ConsumerEventListener(listenerContainer, EventType.ON_PLAYER_LOGIN, playerLoginEvent, this));
        listenerContainer.addListener(
                new ConsumerEventListener(listenerContainer, EventType.ON_PLAYER_LOGOUT, playerLogoutEvent, this));
    }

    // Never unregistered: a removed premium leaves the part empty, so its save deletes the row.
    private void register(UUID accountId, List<AccountPremium> stored) {
        WorldPartition.writeBehind()
                .register(new AccountPremiumAggregate(
                        AccountPremiumAggregate.forAccount(accountId),
                        List.of(AggregatePart.keyed(
                                "account_premiums",
                                stored,
                                () -> Optional.ofNullable(accountPremiums.get(accountId))
                                        .map(endsAt -> new AccountPremium(accountId, endsAt))
                                        .stream()
                                        .toList(),
                                AccountPremium::accountId,
                                new TemplatePartWriter<>(template),
                                () -> accountPremiumRepository.findById(accountId).stream()
                                        .toList()))));
    }

    void startExpireTask(Player player, long delay) {
        WorldPartition.assertOwner();
        stopExpireTask(player);
        expireTasks.put(
                player.getObjectId(),
                WorldPartition.loop()
                        .schedule(
                                () -> {
                                    expireTasks.remove(player.getObjectId());
                                    Premiums.end(player);
                                },
                                delay,
                                TimeUnit.MILLISECONDS));
    }

    boolean hasExpireTask(Player player) {
        WorldPartition.assertOwner();
        return expireTasks.containsKey(player.getObjectId());
    }

    private void stopExpireTask(Player player) {
        final ScheduledFuture<?> task = expireTasks.remove(player.getObjectId());
        if (task != null) {
            task.cancel(false);
        }
    }

    /**
     * @return when the premium of the player's holder ends, in epoch milliseconds; {@code 0} for none
     */
    public long getPremiumExpiration(Player player) {
        WorldPartition.assertOwner();
        return PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM
                ? accountExpiration(player.getAccountId())
                : epochMillis(Premiums.endOf(player));
    }

    /**
     * The premium of any character: a character that is not loaded is read off the loop, after the writes already
     * asked for it.
     *
     * @param onAnswer on the world loop: when the premium ends, in epoch milliseconds; {@code 0} for none
     */
    public void findPremiumExpiration(int objectId, LongConsumer onAnswer) {
        WorldPartition.assertOwner();
        if (PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            withAccount(
                    objectId,
                    accountId -> onAnswer.accept(
                            accountId.map(this::accountExpiration).orElse(0L)));
            return;
        }
        OfflineRows.whenSettled(objectId, () -> {
            final Player player = World.getPlayer(objectId);
            if (player != null) {
                onAnswer.accept(epochMillis(Premiums.endOf(player)));
                return;
            }
            IdManager.getInstance()
                    .findId(objectId)
                    .ifPresentOrElse(
                            characterId -> WorldPartition.inFlightAggregates()
                                    .whenIdle(
                                            characterId,
                                            () -> queries.run(
                                                    () -> characterPremiumRepository
                                                            .findById(characterId)
                                                            .map(CharacterPremium::endsAt),
                                                    WorldPartition::offer,
                                                    endsAt -> onAnswer.accept(epochMillis(endsAt.orElse(null))))),
                            () -> onAnswer.accept(0));
        });
    }

    /**
     * @param onAdded on the world loop: when the premium now ends, in epoch milliseconds
     */
    public void addPremiumTime(int objectId, int timeValue, TimeUnit timeUnit, LongConsumer onAdded) {
        WorldPartition.assertOwner();
        final long duration = timeUnit.toMillis(timeValue);
        if (PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            withAccount(objectId, accountId -> accountId.ifPresent(id -> onAdded.accept(extendAccount(id, duration))));
            return;
        }
        // The write of an absent character runs off the loop, where the game clock is not read.
        final long now = ClockBridge.wallMillis();
        // Run again after a lost commit answer, the write reads the extended end: the grant id makes it a no-op.
        final UUID grantId = EntityIds.next();
        persistence.applyToCharacter(
                objectId,
                player -> {
                    final long settledAt = ClockBridge.wallMillis();
                    final long endsAt = Math.max(settledAt, epochMillis(Premiums.endOf(player))) + duration;
                    Premiums.setEnd(player, Instant.ofEpochMilli(endsAt));
                    premiumUntil(player, endsAt, settledAt);
                },
                characterId -> {
                    final long stored = epochMillis(characterPremiumRepository
                            .findById(characterId)
                            .map(CharacterPremium::endsAt)
                            .orElse(null));
                    characterPremiumRepository.upsert(
                            characterId, grantId, Instant.ofEpochMilli(Math.max(now, stored) + duration));
                });
        findPremiumExpiration(objectId, onAdded);
    }

    private long extendAccount(UUID accountId, long duration) {
        final long now = ClockBridge.wallMillis();
        final long endsAt = Math.max(now, accountExpiration(accountId)) + duration;
        final UUID aggregateId = AccountPremiumAggregate.forAccount(accountId);
        if (WorldPartition.writeBehind().find(aggregateId).isEmpty()) {
            register(accountId, List.of());
        }
        accountPremiums.put(accountId, Instant.ofEpochMilli(endsAt));
        WorldPartition.writeBehind().join(aggregateId);
        onlineHolders(accountId).forEach(player -> premiumUntil(player, endsAt, now));
        return endsAt;
    }

    private void premiumUntil(Player player, long endsAt, long now) {
        startExpireTask(player, endsAt - now);
        Premiums.begin(player);
    }

    public void removePremiumStatus(int objectId) {
        WorldPartition.assertOwner();
        if (PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            withAccount(
                    objectId,
                    accountId -> accountId.ifPresent(id -> {
                        accountPremiums.remove(id);
                        for (Player player : onlineHolders(id)) {
                            Premiums.end(player);
                            stopExpireTask(player);
                        }
                    }));
            return;
        }
        persistence.applyToCharacter(
                objectId,
                player -> {
                    Premiums.end(player);
                    stopExpireTask(player);
                    Premiums.setEnd(player, null);
                },
                characterPremiumRepository::deleteById);
    }

    private void deletePremium(Player player) {
        if (PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            accountPremiums.remove(player.getAccountId());
        } else {
            Premiums.setEnd(player, null);
        }
    }

    private long accountExpiration(UUID accountId) {
        return epochMillis(accountPremiums.get(accountId));
    }

    private static long epochMillis(Instant endsAt) {
        return endsAt == null ? 0 : endsAt.toEpochMilli();
    }

    private static List<Player> onlineHolders(UUID accountId) {
        return World.getPlayers().stream()
                .filter(player -> accountId.equals(player.getAccountId()))
                .toList();
    }

    private void withAccount(int objectId, Consumer<Optional<UUID>> action) {
        final Player player = World.getPlayer(objectId);
        if (player != null) {
            action.accept(Optional.of(player.getAccountId()));
            return;
        }
        queries.run(() -> characterRepository.findAccountId(objectId), WorldPartition::offer, action);
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static PremiumManager getInstance() {
        WorldPartition.assertOwner();
        final PremiumManager current = instance;
        if (current == null) {
            throw new IllegalStateException("PremiumManager is used before the Spring context created it.");
        }
        return current;
    }
}
