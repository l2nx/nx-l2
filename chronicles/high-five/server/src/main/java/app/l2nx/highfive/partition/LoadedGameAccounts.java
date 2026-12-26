/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AccountStates;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.backoff.BackOffExecution;

/**
 * One shared {@link AccountState} per account with a loaded character. A load pins its account while it reads its
 * snapshot off the loop, so a release saving meanwhile is not shadowed by the stale snapshot. Loop-confined.
 */
@Slf4j
public final class LoadedGameAccounts {
    private final Map<UUID, GameAccount> accounts = new HashMap<>();

    /**
     * @param snapshot what the player's load read; dropped when the account already has a live instance
     */
    public AccountState attach(Player player, UUID accountId, StoredAccount snapshot) {
        final GameAccount account = accounts.computeIfAbsent(accountId, id -> new GameAccount());
        if (account.state == null) {
            account.state = new AccountState(accountId, snapshot);
            WorldPartition.writeBehind().register(AccountStates.getInstance().aggregate(accountId, account.state));
        }
        account.holders.add(player);
        return account.state;
    }

    /**
     * The last holder of an unpinned account saves it and forgets it once the save committed. A failed save keeps
     * its state in memory and is retried, so the next load does not read the older rows.
     */
    public void detach(Player player, UUID accountId) {
        final GameAccount account = accounts.get(accountId);
        if ((account == null) || !account.holders.remove(player)) {
            return;
        }
        releaseIfUnused(accountId, account);
    }

    public void pin(UUID accountId) {
        accounts.computeIfAbsent(accountId, id -> new GameAccount()).pins++;
    }

    public void unpin(UUID accountId) {
        final GameAccount account = accounts.get(accountId);
        if ((account == null) || (account.pins == 0)) {
            throw new IllegalStateException("Account " + accountId + " is not pinned");
        }
        account.pins--;
        releaseIfUnused(accountId, account);
    }

    public boolean isLoaded(UUID accountId) {
        return accounts.containsKey(accountId);
    }

    /**
     * With or without a client, in the world or not: also one that keeps an offline store and one that has left and waits
     * for its last save.
     */
    public Collection<Player> charactersOf(UUID accountId) {
        final GameAccount account = accounts.get(accountId);
        return account == null ? Set.of() : Collections.unmodifiableSet(account.holders);
    }

    private void releaseIfUnused(UUID accountId, GameAccount account) {
        if (!account.unused() || account.releasing) {
            return;
        }
        if (account.state == null) {
            accounts.remove(accountId);
            return;
        }
        account.releasing = true;
        saveAndRelease(accountId, account, ScheduledRetry.pauses());
    }

    /**
     * An account attached again while its save ran stays loaded: a character that came and left meanwhile changed its
     * state after the save's diff, so the account leaves memory only once a save wrote nothing.
     */
    private void saveAndRelease(UUID accountId, GameAccount account, BackOffExecution pauses) {
        WorldPartition.writeBehind().save(accountId, outcome -> {
            switch (outcome) {
                case SaveOutcome.Committed committed -> {
                    if (!account.unused()) {
                        account.releasing = false;
                    } else if (WorldPartition.writeBehind().hasUnsavedChanges(accountId)) {
                        saveAndRelease(accountId, account, pauses);
                    } else {
                        WorldPartition.writeBehind().unregister(accountId);
                        accounts.remove(accountId);
                    }
                }
                case SaveOutcome.Failed failed -> {
                    final long pause = pauses.nextBackOff();
                    log.error(
                            "Could not save account {}; its state stays loaded and is saved again in {} ms",
                            accountId,
                            pause,
                            failed.cause());
                    WorldPartition.loop()
                            .schedule(() -> saveAndRelease(accountId, account, pauses), pause, TimeUnit.MILLISECONDS);
                }
            }
        });
    }

    private static final class GameAccount {
        private final Set<Player> holders = Collections.newSetFromMap(new IdentityHashMap<>());
        private AccountState state;
        private int pins;
        private boolean releasing;

        private boolean unused() {
            return holders.isEmpty() && (pins == 0);
        }
    }
}
