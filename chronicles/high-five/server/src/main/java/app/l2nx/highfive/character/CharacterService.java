/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.character;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.highfive.character.repository.CharacterSlots;
import app.l2nx.highfive.character.view.CharacterListShown;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.OfflinePlayConfig;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.sql.OfflineTraderTable;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.model.CharacterSlotRow;
import app.l2nx.highfive.teleport.ReturnPlace;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CharacterService {
    public static final int MAX_NAME_LENGTH = 16;

    private static final Logger ACCOUNTING_LOG = LoggerFactory.getLogger("accounting");

    private final CharacterSlots slots;
    private final CharacterSummaries summaries;
    private final LobbyQueries queries;
    private final IdentityRegistry registry;

    /** Shows the list with the most recently used character preselected. */
    public void showCharacterList(GameClient client) {
        list(client, characters -> show(client, characters, mostRecent(characters)));
    }

    public void showCharacterList(GameClient client, int activeSlot) {
        list(client, characters -> show(client, characters, activeSlot));
    }

    public void refreshSlots(GameClient client) {
        list(client, client::setCharSelection);
    }

    /** Takes a character that is about to leave the world out of what it takes part in. */
    public void endActivities(Player player) {
        player.removeFromBossZone();

        if (OlympiadManager.getInstance().isRegistered(player)) {
            OlympiadManager.getInstance().unRegisterNoble(player);
        }

        if (!GameSettings.REFLECTION.get().keptAfterLogout()) {
            leaveInstance(player);
        }
    }

    /** @return whether the character stays in the world to trade or craft offline; its client is gone then */
    public boolean enteredOfflineMode(Player player) {
        final GameClient client = player.getClient();
        if (!OfflineTraderTable.getInstance().enteredOfflineMode(player)) {
            return false;
        }
        ACCOUNTING_LOG.info("Entered offline mode, {}", client);
        return true;
    }

    private static void leaveInstance(Player player) {
        final int instanceId = player.getInstanceId();
        if (instanceId <= 0) {
            return;
        }
        final Instance world = InstanceManager.getInstance().getInstance(instanceId);
        if (world == null) {
            return;
        }
        player.setInstanceId(0);
        Location location = world.getExitLoc();
        if (location == null) {
            location = MapRegionData.getInstance().getTeleToLocation(player, TeleportWhereType.TOWN);
        }

        ReturnPlace.set(player, location);
        world.removePlayer(player.getObjectId());
    }

    private void list(GameClient client, Consumer<List<CharacterSummary>> onListed) {
        final UUID accountId = client.getAccountId();
        if (queries.isDatabaseAway()) {
            client.port().emitAndClose(ServerClosed.INSTANCE);
            return;
        }
        queries.await(client);
        afterWrites(
                accountId,
                () -> queries.run(
                        client,
                        () -> slots.findByAccount(accountId),
                        stored -> {
                            try {
                                onListed.accept(build(stored));
                            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                                failed(client, accountId, e);
                            } finally {
                                client.session().release();
                            }
                        },
                        failure -> {
                            failed(client, accountId, failure);
                            client.session().release();
                        }));
    }

    /**
     * Runs the read once no character of the account has a write in flight, or a logout or creation save would be
     * listed with its old rows. Asked on the next pass: a save that waits for the other end of a move starts at the end of
     * this one. Each end is rechecked on the next pass as well: work queued behind the write starts then.
     */
    private static void afterWrites(UUID accountId, Runnable read) {
        WorldPartition.loop()
                .execute(() -> whenIdle(
                        WorldPartition.inFlightAggregates().aggregates().stream()
                                .filter(aggregateId -> isCharacterOf(accountId, aggregateId))
                                .toList(),
                        read));
    }

    private static void whenIdle(List<UUID> characterIds, Runnable read) {
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        for (UUID characterId : characterIds) {
            if (inFlight.isInFlight(characterId)) {
                inFlight.whenIdle(characterId, () -> WorldPartition.loop().execute(() -> whenIdle(characterIds, read)));
                return;
            }
        }
        read.run();
    }

    private static boolean isCharacterOf(UUID accountId, UUID aggregateId) {
        return WorldPartition.writeBehind()
                .find(aggregateId)
                .filter(aggregate -> aggregate instanceof CharacterAggregate character
                        && accountId.equals(character.player().getAccountId()))
                .isPresent();
    }

    private static void failed(GameClient client, UUID accountId, Throwable failure) {
        log.error("The character list of account {} could not be built", accountId, failure);
        client.port().emitAndClose(ServerClosed.INSTANCE);
    }

    private static void show(GameClient client, List<CharacterSummary> characters, int activeSlot) {
        client.setCharSelection(characters);
        client.port()
                .emit(CharacterListShown.builder()
                        .login(client.getAccountName())
                        .playOk1(client.getSessionId().playOk1())
                        .characters(characters)
                        .activeSlot(activeSlot)
                        .build());
    }

    private List<CharacterSummary> build(List<StoredCharacterSlot> stored) {
        final List<CharacterSummary> characters = new ArrayList<>();
        for (StoredCharacterSlot slot : stored) {
            final CharacterSlotRow row = slot.character();
            final long deleteAt = epochMillisOrZero(row.deleteAt());
            if ((deleteAt > 0) && (ClockBridge.wallMillis() >= deleteAt)) {
                final int objectId = registry.handleOf(row.id());
                final Clan clan = clanOf(row);
                // A loaded character, such as an offline trader, saves its row over the deletion, and the database
                // refuses to delete who leads a clan: they stay due.
                if (!OfflineRows.isLoaded(objectId) && ((clan == null) || (clan.getLeaderId() != objectId))) {
                    deleteExpired(objectId, clan);
                    continue;
                }
            }
            final CharacterSummary character = summaries.summarize(slot);
            characters.add(character);
            disconnectOfflineSession(character.objectId());
        }
        return characters;
    }

    private Clan clanOf(CharacterSlotRow row) {
        return row.clanId() == null ? null : ClanTable.getInstance().getClan(registry.handleOf(row.clanId()));
    }

    /** The clan loses the member only with its rows: a deletion that fails leaves both as they were. */
    private static void deleteExpired(int objectId, Clan clan) {
        GameClient.deleteCharByObjId(objectId, () -> {
            final ClanMember member = clan == null ? null : clan.getClanMember(objectId);
            if (member != null) {
                clan.forgetMember(member);
            }
        });
    }

    private static void disconnectOfflineSession(int objectId) {
        if (OfflineTradeConfig.OFFLINE_DISCONNECT_SAME_ACCOUNT) {
            final Player player = World.getPlayer(objectId);
            if ((player != null) && PrivateStores.isOpen(player)) {
                Disconnection.of(player).storeAndDelete();
                return;
            }
        }
        if (OfflinePlayConfig.OFFLINE_PLAY_DISCONNECT_SAME_ACCOUNT) {
            final Player player = World.getPlayer(objectId);
            if ((player != null) && OfflinePlays.isOn(player)) {
                Disconnection.of(player).storeAndDelete();
            }
        }
    }

    private static int mostRecent(List<CharacterSummary> characters) {
        int active = CharacterListShown.NO_SLOT;
        long lastAccess = 0;
        for (int slot = 0; slot < characters.size(); slot++) {
            if (lastAccess < characters.get(slot).lastAccess()) {
                lastAccess = characters.get(slot).lastAccess();
                active = slot;
            }
        }
        return active;
    }
}
