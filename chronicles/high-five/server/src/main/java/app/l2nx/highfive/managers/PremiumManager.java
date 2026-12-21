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

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.character.StoredCharacter;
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
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * Premium status of an account or, with {@code AccountWidePremium=false}, of a single character. Every method names
 * the holder by a character: with an account-wide premium, the character's account holds it.
 *
 * @author Mobius
 */
@Component
@Slf4j
@SingleWriter
public class PremiumManager {
    private static PremiumManager instance;

    private final AccountPremiumRepository accountPremiumRepository;
    private final CharacterPremiumRepository characterPremiumRepository;
    private final CharacterRepository characterRepository;

    // By the object id of the online character.
    private final Int2ObjectMap<ScheduledFuture<?>> expireTasks = new Int2ObjectLinkedOpenHashMap<>();

    private final ListenersContainer listenerContainer = Containers.Players();

    private final Consumer<OnPlayerLogin> playerLoginEvent = event -> {
        final Player player = event.player();
        try {
            final long now = ClockBridge.wallMillis();
            final StoredCharacter.WorldEntry stored = event.stored();
            final long premiumExpiration = (stored == null) || (stored.premiumEndsAt() == null)
                    ? 0
                    : stored.premiumEndsAt().toEpochMilli();
            player.setPremiumStatus(premiumExpiration > now);
            if (player.hasPremiumStatus()) {
                startExpireTask(player, premiumExpiration - now);
            } else if (premiumExpiration > 0) {
                deletePremium(player);
            }
        } catch (DataAccessException e) {
            log.warn("Could not load the premium status of {}: {}", player.getName(), e.getMessage(), e);
        }
    };

    private final Consumer<OnPlayerLogout> playerLogoutEvent = event -> stopExpireTask(event.player());

    public PremiumManager(
            AccountPremiumRepository accountPremiumRepository,
            CharacterPremiumRepository characterPremiumRepository,
            CharacterRepository characterRepository) {
        this.accountPremiumRepository = accountPremiumRepository;
        this.characterPremiumRepository = characterPremiumRepository;
        this.characterRepository = characterRepository;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        listenerContainer.addListener(
                new ConsumerEventListener(listenerContainer, EventType.ON_PLAYER_LOGIN, playerLoginEvent, this));
        listenerContainer.addListener(
                new ConsumerEventListener(listenerContainer, EventType.ON_PLAYER_LOGOUT, playerLogoutEvent, this));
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
                                    player.setPremiumStatus(false);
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
     * @return when the premium of the character's holder ends, in epoch milliseconds; {@code 0} for none
     */
    public long getPremiumExpiration(int objectId) {
        WorldPartition.assertOwner();
        if (PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            return findAccountId(objectId)
                    .flatMap(accountPremiumRepository::findEndsAt)
                    .map(Instant::toEpochMilli)
                    .orElse(0L);
        }
        final Player player = World.getPlayer(objectId);
        final Optional<Instant> endsAt = player != null
                ? Optional.ofNullable(player.getPremiumEndsAt())
                : IdManager.getInstance()
                        .findId(objectId)
                        .flatMap(characterPremiumRepository::findById)
                        .map(CharacterPremium::endsAt);
        return endsAt.map(Instant::toEpochMilli).orElse(0L);
    }

    /** The premium of a loaded character lives in its memory; a character being loaded is written once settled. */
    public void addPremiumTime(int objectId, int timeValue, TimeUnit timeUnit) {
        WorldPartition.assertOwner();
        if (PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            final long now = ClockBridge.wallMillis();
            final long endsAt = Math.max(now, getPremiumExpiration(objectId)) + timeUnit.toMillis(timeValue);
            accountPremiumRepository.save(requireAccountId(objectId), Instant.ofEpochMilli(endsAt));
            onlineHolders(objectId).forEach(player -> premiumUntil(player, endsAt, now));
            return;
        }
        OfflineRows.whenSettled(objectId, () -> {
            final long now = ClockBridge.wallMillis();
            final long endsAt = Math.max(now, getPremiumExpiration(objectId)) + timeUnit.toMillis(timeValue);
            final Player player = World.getPlayer(objectId);
            if (player != null) {
                player.setPremiumEndsAt(Instant.ofEpochMilli(endsAt));
                premiumUntil(player, endsAt, now);
                return;
            }
            IdManager.getInstance()
                    .findId(objectId)
                    .ifPresent(characterId ->
                            characterPremiumRepository.upsert(characterId, Instant.ofEpochMilli(endsAt)));
        });
    }

    private void premiumUntil(Player player, long endsAt, long now) {
        startExpireTask(player, endsAt - now);
        player.setPremiumStatus(true);
    }

    public void removePremiumStatus(int objectId) {
        WorldPartition.assertOwner();
        if (PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            for (Player player : onlineHolders(objectId)) {
                player.setPremiumStatus(false);
                stopExpireTask(player);
            }
            findAccountId(objectId).ifPresent(accountPremiumRepository::delete);
            return;
        }
        OfflineRows.whenSettled(objectId, () -> {
            final Player player = World.getPlayer(objectId);
            if (player != null) {
                player.setPremiumStatus(false);
                stopExpireTask(player);
                player.setPremiumEndsAt(null);
                return;
            }
            IdManager.getInstance().findId(objectId).ifPresent(characterPremiumRepository::deleteById);
        });
    }

    private void deletePremium(Player player) {
        if (PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM) {
            accountPremiumRepository.delete(player.getAccountId());
        } else {
            player.setPremiumEndsAt(null);
        }
    }

    private List<Player> onlineHolders(int objectId) {
        return findAccountId(objectId)
                .map(accountId -> World.getPlayers().stream()
                        .filter(player -> accountId.equals(player.getAccountId()))
                        .toList())
                .orElse(List.of());
    }

    private Optional<UUID> findAccountId(int objectId) {
        final Player player = World.getPlayer(objectId);
        return player != null ? Optional.of(player.getAccountId()) : characterRepository.findAccountId(objectId);
    }

    private UUID requireAccountId(int objectId) {
        return findAccountId(objectId)
                .orElseThrow(() -> new IllegalArgumentException("No character with object id " + objectId + "."));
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
