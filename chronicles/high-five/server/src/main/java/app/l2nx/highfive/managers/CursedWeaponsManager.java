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
package app.l2nx.highfive.managers;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.instance.FeedableBeast;
import app.l2nx.highfive.entity.actor.instance.FestivalMonster;
import app.l2nx.highfive.entity.actor.instance.FortCommander;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.RiftInvader;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.LinkedRecord;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.item.CursedWeaponRepository;
import app.l2nx.highfive.repository.item.model.CursedWeaponRow;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.io.File;
import java.util.Collection;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * @author Micht
 */
@Slf4j
@Component
@SingleWriter
public class CursedWeaponsManager {
    private static final String ROW = "cursed weapon";

    private static CursedWeaponsManager instance;

    private Int2ObjectMap<CursedWeapon> cursedWeapons = Int2ObjectMaps.emptyMap();

    private final CursedWeaponRepository cursedWeaponRepository;
    private final CharacterRepository characterRepository;
    private final ItemManager itemManager;
    private final TransactionTemplate transactionTemplate;

    public CursedWeaponsManager(
            CursedWeaponRepository cursedWeaponRepository,
            CharacterRepository characterRepository,
            ItemManager itemManager,
            TransactionTemplate transactionTemplate) {
        this.cursedWeaponRepository = cursedWeaponRepository;
        this.characterRepository = characterRepository;
        this.itemManager = itemManager;
        this.transactionTemplate = transactionTemplate;
        instance = this;
    }

    public void init() {
        WorldPartition.assertOwner();
        cursedWeapons = Int2ObjectMaps.emptyMap();
        if (!GeneralConfig.ALLOW_CURSED_WEAPONS) {
            return;
        }

        final Int2ObjectMap<CursedWeapon> loaded = new Int2ObjectLinkedOpenHashMap<>();
        load(loaded);
        cursedWeapons = Int2ObjectMaps.unmodifiable(loaded);
        restore();
        controlPlayers();
        log.info("Loaded : {} cursed weapon(s).", cursedWeapons.size());
    }

    public void reload() {
        WorldPartition.assertOwner();
        init();
    }

    private void load(Int2ObjectMap<CursedWeapon> loaded) {
        try {
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setValidating(false);
            factory.setIgnoringComments(true);

            final File file = new File(ServerConfig.DATAPACK_ROOT + "/data/CursedWeapons.xml");
            if (!file.exists()) {
                log.warn("Couldn't find data/{}", file.getName());
                return;
            }

            for (Node n = factory.newDocumentBuilder().parse(file).getFirstChild(); n != null; n = n.getNextSibling()) {
                if ("list".equalsIgnoreCase(n.getNodeName())) {
                    for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                        if ("item".equalsIgnoreCase(d.getNodeName())) {
                            NamedNodeMap attrs = d.getAttributes();
                            final int id =
                                    Integer.parseInt(attrs.getNamedItem("id").getNodeValue());
                            final int skillId = Integer.parseInt(
                                    attrs.getNamedItem("skillId").getNodeValue());
                            final String name = attrs.getNamedItem("name").getNodeValue();
                            final CursedWeapon cw = new CursedWeapon(id, skillId, name);
                            int val;
                            int durationLost = 0;
                            for (Node cd = d.getFirstChild(); cd != null; cd = cd.getNextSibling()) {
                                if ("dropRate".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    val = Integer.parseInt(
                                            attrs.getNamedItem("val").getNodeValue());
                                    cw.setDropRate(val);
                                } else if ("duration".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    val = Integer.parseInt(
                                            attrs.getNamedItem("val").getNodeValue());
                                    cw.setDuration(val);
                                } else if ("durationLost".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    val = Integer.parseInt(
                                            attrs.getNamedItem("val").getNodeValue());
                                    cw.setDurationLost(val);
                                    durationLost = val;
                                } else if ("disapearChance".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    val = Integer.parseInt(
                                            attrs.getNamedItem("val").getNodeValue());
                                    cw.setDisapearChance(val);
                                } else if ("stageKills".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    val = Integer.parseInt(
                                            attrs.getNamedItem("val").getNodeValue());
                                    cw.setStageKills(val);
                                }
                            }

                            if (durationLost <= 0) {
                                log.warn(
                                        "Skipping cursed weapon {}: durationLost must be positive, was {}.",
                                        id,
                                        durationLost);
                                continue;
                            }

                            loaded.put(id, cw);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error parsing cursed weapons file.", e);
        }
    }

    private void restore() {
        for (CursedWeaponRow row : cursedWeaponRepository.findAll()) {
            final CursedWeapon cw = cursedWeapons.get(row.itemId());
            if (cw == null) {
                log.warn("Stored cursed weapon {} is not in CursedWeapons.xml.", row.itemId());
                continue;
            }

            cw.setPlayerId(row.playerId());
            cw.setPlayerKarma(row.playerKarma());
            cw.setPlayerPkKills(row.playerPkKills());
            cw.setNbKills(row.nbKills());
            cw.setEndTime(epochMillisOrZero(row.endTime()));
            cw.reActivate();
        }
    }

    private void controlPlayers() {
        // TODO: remove this loop when CursedWeapon.endOfLife() is shown to clean up inactive weapons on its own.
        for (CursedWeapon cw : cursedWeapons.values()) {
            if (cw.isActivated()) {
                continue;
            }

            final int itemId = cw.getItemId();
            itemManager.findAnyOwner(itemId).ifPresent(playerId -> {
                log.info("PROBLEM : Player {} owns the cursed weapon {} but he shouldn't.", playerId, itemId);
                removeFromOfflinePlayer(cw, playerId);

                removeFromDb(itemId);
            });
        }
    }

    /** Takes the weapon from an offline holder, restores its karma and PK count and deletes the row in one transaction. */
    public void removeFromOfflinePlayer(CursedWeapon cw, int playerId) {
        WorldPartition.assertOwner();
        try {
            transactionTemplate.executeWithoutResult(status -> {
                cursedWeaponRepository.delete(cw.getItemId());
                if (itemManager.deleteItems(playerId, cw.getItemId()) != 1) {
                    log.warn("Error while deleting cursed weapon {} from userId {}", cw.getItemId(), playerId);
                }

                if (!characterRepository.updateKarmaAndPkKills(playerId, cw.getPlayerKarma(), cw.getPlayerPkKills())) {
                    log.warn("Error while updating karma & pkkills for userId {}", playerId);
                }
            });
        } catch (DataAccessException e) {
            log.warn("Could not delete cursed weapon {} of {}:", cw.getItemId(), playerId, e);
        }
    }

    public void checkDrop(Attackable attackable, Player player) {
        WorldPartition.assertOwner();
        if ((attackable instanceof Defender)
                || (attackable instanceof RiftInvader)
                || (attackable instanceof FestivalMonster)
                || (attackable instanceof Guard)
                || (attackable instanceof GrandBoss)
                || (attackable instanceof FeedableBeast)
                || (attackable instanceof FortCommander)) {
            return;
        }

        for (CursedWeapon cw : cursedWeapons.values()) {
            if (cw.isActive()) {
                continue;
            }

            if (cw.checkDrop(attackable, player)) {
                break;
            }
        }
    }

    public void activate(Player player, Item item) {
        WorldPartition.assertOwner();
        final CursedWeapon cw = cursedWeapons.get(item.getId());
        if (player.isCursedWeaponEquipped()) {
            final CursedWeapon cw2 = cursedWeapons.get(player.getCursedWeaponEquippedId());

            // TODO: compute the bonus level properly when the intended pk-count and stage-kills behaviour is known.
            cw2.setNbKills(cw2.getStageKills() - 1);
            cw2.increaseKills();

            // endOfLife finds the weapon's inventory through the player.
            cw.setPlayer(player);
            cw.endOfLife();
        } else {
            cw.activate(player, item);
        }
    }

    public void drop(int itemId, Creature killer) {
        WorldPartition.assertOwner();
        cursedWeapons.get(itemId).dropIt(killer);
    }

    public void increaseKills(int itemId) {
        WorldPartition.assertOwner();
        cursedWeapons.get(itemId).increaseKills();
    }

    public int getLevel(int itemId) {
        WorldPartition.assertOwner();
        return cursedWeapons.get(itemId).getLevel();
    }

    public static void announce(SystemMessage sm) {
        WorldPartition.assertOwner();
        World.broadcastToAllOnlinePlayers(sm);
    }

    public void checkPlayer(Player player) {
        WorldPartition.assertOwner();
        if (player == null) {
            return;
        }

        for (CursedWeapon cw : cursedWeapons.values()) {
            if (cw.isActivated() && (player.getObjectId() == cw.getPlayerId())) {
                cw.setPlayer(player);
                cw.setItem(player.getInventory().getItemByItemId(cw.getItemId()));
                cw.giveSkill();
                player.setCursedWeaponEquippedId(cw.getItemId());

                final SystemMessage sm = new SystemMessage(SystemMessageId.S1_HAS_S2_MINUTE_S_OF_USAGE_TIME_REMAINING);
                sm.addString(cw.getName());
                sm.addInt((int) ((cw.getEndTime() - ClockBridge.wallMillis()) / 60000));
                player.sendPacket(sm);
            }
        }
    }

    public int checkOwnsWeaponId(int ownerId) {
        WorldPartition.assertOwner();
        for (CursedWeapon cw : cursedWeapons.values()) {
            if (cw.isActivated() && (ownerId == cw.getPlayerId())) {
                return cw.getItemId();
            }
        }

        return -1;
    }

    /** Inside a move the row goes with the weapon's holder. */
    public void removeFromDb(int itemId) {
        WorldPartition.assertOwner();
        LinkedRecord.write(ROW, itemId, () -> cursedWeaponRepository.delete(itemId));
    }

    /** A weapon that is not activated has its row deleted; inside a move the row commits with the holder. */
    public void saveData(CursedWeapon cw) {
        WorldPartition.assertOwner();
        final int itemId = cw.getItemId();
        if (!cw.isActivated()) {
            removeFromDb(itemId);
            return;
        }

        final CursedWeaponRow row = CursedWeaponRow.builder()
                .itemId(itemId)
                .playerId(cw.getPlayerId())
                .playerKarma(cw.getPlayerKarma())
                .playerPkKills(cw.getPlayerPkKills())
                .nbKills(cw.getNbKills())
                .endTime(instantOrNull(cw.getEndTime()))
                .build();
        LinkedRecord.write(ROW, itemId, () -> cursedWeaponRepository.save(row));
    }

    public void saveData() {
        WorldPartition.assertOwner();
        for (CursedWeapon cw : cursedWeapons.values()) {
            cw.saveData();
        }
    }

    public boolean isCursed(int itemId) {
        WorldPartition.assertOwner();
        return cursedWeapons.containsKey(itemId);
    }

    public Collection<CursedWeapon> getCursedWeapons() {
        WorldPartition.assertOwner();
        return cursedWeapons.values();
    }

    public Set<Integer> getCursedWeaponsIds() {
        WorldPartition.assertOwner();
        return cursedWeapons.keySet();
    }

    public CursedWeapon getCursedWeapon(int itemId) {
        WorldPartition.assertOwner();
        return cursedWeapons.get(itemId);
    }

    public void givePassive(int itemId) {
        WorldPartition.assertOwner();
        try {
            cursedWeapons.get(itemId).giveSkill();
        } catch (Exception e) {
        }
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static CursedWeaponsManager getInstance() {
        WorldPartition.assertOwner();
        final CursedWeaponsManager current = instance;
        if (current == null) {
            throw new IllegalStateException("CursedWeaponsManager is used before the Spring context created it.");
        }
        return current;
    }
}
