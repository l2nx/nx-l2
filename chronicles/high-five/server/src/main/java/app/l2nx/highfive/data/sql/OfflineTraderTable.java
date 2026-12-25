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
package app.l2nx.highfive.data.sql;

import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.OfflineStores;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.custom.DualboxCheckConfig;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.Workshops;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.offline.model.OfflineTrade;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.OfflineTradeStarted;
import app.l2nx.highfive.trade.PrivateStoreClosed;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreLists;
import java.util.Calendar;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class OfflineTraderTable {
    private static OfflineTraderTable instance;

    private static final Logger ACCOUNTING_LOG = LoggerFactory.getLogger("accounting");

    private final OfflineTradeRepository offlineTradeRepository;
    private final CharacterLoader characterLoader;
    private final PunishmentManager punishments;

    public OfflineTraderTable(
            OfflineTradeRepository offlineTradeRepository,
            CharacterLoader characterLoader,
            PunishmentManager punishments) {
        this.offlineTradeRepository = offlineTradeRepository;
        this.characterLoader = characterLoader;
        this.punishments = punishments;
        instance = this;
    }

    @StartupPass
    public void restoreOfflineTraders() {
        log.info("Loading offline traders...");
        int nTraders = 0;
        try {
            for (OfflineTrade trade : offlineTradeRepository.findAll()) {
                final long time = trade.startedAt().toEpochMilli();
                if (OfflineTradeConfig.OFFLINE_MAX_DAYS > 0) {
                    final Calendar cal = ClockBridge.calendar();
                    cal.setTimeInMillis(time);
                    cal.add(Calendar.DAY_OF_YEAR, OfflineTradeConfig.OFFLINE_MAX_DAYS);
                    if (cal.getTimeInMillis() <= ClockBridge.wallMillis()) {
                        continue;
                    }
                }

                final boolean isSellBuff = trade.storeType() == PrivateStoreType.SELL_BUFFS;
                final PrivateStoreType type = isSellBuff ? PrivateStoreType.PACKAGE_SELL : trade.storeType();
                Player player = null;

                try {
                    final StoredCharacter stored = characterLoader
                            .read(trade.characterId())
                            .orElseThrow(() ->
                                    new IllegalStateException("Character " + trade.characterId() + " has no row"));
                    if (isBanned(stored)) {
                        continue;
                    }

                    player = characterLoader.restore(stored);
                    OfflineStores.begin(player, time);
                    PlayTimes.stop(player);

                    player.spawnMe(player.getX(), player.getY(), player.getZ());
                    final List<OfflineTradeItem> items = stored.offlineTradeItems();
                    switch (type) {
                        case BUY: {
                            StoreLists.buyListOf(player)
                                    .fill(items.stream()
                                            .map(item -> StoreLists.rowToBuy(
                                                    item.id().targetId(), item.itemCount(), item.price()))
                                            .filter(Objects::nonNull)
                                            .toList());

                            StoreLists.buyListOf(player).setTitle(trade.title());
                            break;
                        }
                        case SELL:
                        case PACKAGE_SELL: {
                            if (isSellBuff) {
                                for (OfflineTradeItem item : items) {
                                    BuffSales.setOffer(player, item.id().targetId(), item.price());
                                }
                            } else {
                                final Player owner = player;
                                StoreLists.sellListOf(player)
                                        .fill(items.stream()
                                                .map(item -> StoreLists.rowToSell(
                                                        owner,
                                                        IdManager.getInstance()
                                                                .handleOf(item.id()
                                                                        .itemId()),
                                                        item.itemCount(),
                                                        item.price()))
                                                .filter(Objects::nonNull)
                                                .toList());
                            }

                            StoreLists.sellListOf(player).setTitle(trade.title());
                            StoreLists.sellListOf(player).setSoldAsAWhole(type == PrivateStoreType.PACKAGE_SELL);
                            break;
                        }
                        case MANUFACTURE: {
                            Workshops.setOffers(
                                    player,
                                    items.stream()
                                            .map(item ->
                                                    new WorkshopOffer(item.id().targetId(), item.price()))
                                            .toList());
                            Workshops.setTitle(player, trade.title());
                            break;
                        }
                        default: {
                            break;
                        }
                    }

                    Postures.sitDown(player);
                    if (OfflineTradeConfig.OFFLINE_SET_NAME_COLOR) {
                        player.getAppearance().setNameColor(OfflineTradeConfig.OFFLINE_NAME_COLOR);
                    }

                    PrivateStores.open(player, type);
                    if (isSellBuff) {
                        BuffSales.open(player);
                    }

                    player.restoreEffects();
                    if (!OfflineTradeConfig.OFFLINE_ABNORMAL_EFFECTS.isEmpty()) {
                        VisualEffects.start(
                                player,
                                false,
                                OfflineTradeConfig.OFFLINE_ABNORMAL_EFFECTS.get(ClockBridge.random()
                                        .nextInt(OfflineTradeConfig.OFFLINE_ABNORMAL_EFFECTS.size())));
                    }

                    player.broadcastUserInfo();
                    PlayerLifecycles.current().entered(player);
                    nTraders++;
                } catch (Exception e) {
                    log.warn("Error loading trader: {}", player, e);
                    if (player != null) {
                        Disconnection.of(player).storeAndCloseWith(WorldLeft.INSTANCE);
                    }
                }
            }

            log.info("Loaded {} offline traders.", nTraders);

        } catch (DataAccessException e) {
            log.warn("Error while loading offline traders: ", e);
        }
    }

    @EventListener
    void on(PrivateStoreClosed closed) {
        final Player player = closed.player();
        if (OfflineTradeConfig.OFFLINE_DISCONNECT_FINISHED && player.isInOfflineMode()) {
            Disconnection.of(player).storeAndDelete();
        }
    }

    private boolean isBanned(StoredCharacter stored) {
        return (stored.character().accessLevel() < 0)
                || punishments.isBanned(
                        stored.character().accountId(), IdManager.getInstance().handleOf(stored.characterId()));
    }

    public static boolean isStoreKept(PrivateStoreType type) {
        return switch (type) {
            case BUY, SELL, PACKAGE_SELL -> OfflineTradeConfig.OFFLINE_TRADE_ENABLE;
            case MANUFACTURE -> OfflineTradeConfig.OFFLINE_CRAFT_ENABLE;
            default -> false;
        };
    }

    private boolean offlineMode(Player player) {
        if ((player == null)
                || OlympiadMatches.isInArena(player)
                || EventPlayers.isRegistered(player)
                || player.isJailed()
                || Vehicle.isAboard(player)) {
            return false;
        }

        boolean canSetShop = isStoreKept(PrivateStores.kindOf(player));
        if (OfflineTradeConfig.OFFLINE_MODE_IN_PEACE_ZONE && !player.isInsideZone(ZoneId.PEACE)) {
            canSetShop = false;
        }

        final GameClient client = player.getClient();
        if ((client == null) || client.isDetached()) {
            return false;
        }

        return canSetShop;
    }

    public boolean enteredOfflineMode(Player player) {
        if (!offlineMode(player)) {
            return false;
        }

        final GameClient client = player.getClient();
        client.port().emitAndClose(ServerClosed.INSTANCE);
        if (!DualboxCheckConfig.DUALBOX_COUNT_OFFLINE_TRADERS) {
            AntiFeedManager.getInstance().onDisconnect(client, player);
        }

        client.setDetached(true);
        player.clientView().close();

        player.leaveParty();
        DomainEvents.publish(new OfflineTradeStarted(player));
        OlympiadManager.getInstance().unRegisterNoble(player);

        Summon pet = player.getSummon();
        if (pet != null) {
            pet.setRestoreSummon(true);
            pet.unSummon(player);
            pet = player.getSummon();

            // A dead pet stays summoned; refresh its npcinfo so it shows no owner name.
            if (pet != null) {
                pet.broadcastInfo();
            }
        }

        if (OfflineTradeConfig.OFFLINE_SET_NAME_COLOR) {
            player.getAppearance().setNameColor(OfflineTradeConfig.OFFLINE_NAME_COLOR);
            player.broadcastUserInfo();
        }

        if (!OfflineStores.isLeft(player)) {
            OfflineStores.begin(player, ClockBridge.wallMillis());
            PlayTimes.stop(player);
        }

        ACCOUNTING_LOG.info("Entering offline mode, {}", client);

        if (!OfflineTradeConfig.OFFLINE_ABNORMAL_EFFECTS.isEmpty()) {
            VisualEffects.start(
                    player,
                    true,
                    OfflineTradeConfig.OFFLINE_ABNORMAL_EFFECTS.get(
                            ClockBridge.random().nextInt(OfflineTradeConfig.OFFLINE_ABNORMAL_EFFECTS.size())));
        }

        return true;
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static OfflineTraderTable getInstance() {
        final OfflineTraderTable current = instance;
        if (current == null) {
            throw new IllegalStateException("OfflineTraderTable is used before the Spring context created it.");
        }
        return current;
    }
}
