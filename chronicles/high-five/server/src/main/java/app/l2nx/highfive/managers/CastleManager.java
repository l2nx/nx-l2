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

import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.holders.CastleTemplate;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.LinkedRecord;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.residence.CastleDoorUpgradeRepository;
import app.l2nx.highfive.repository.residence.CastleFunctionRepository;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import app.l2nx.highfive.repository.residence.model.CastleDoorUpgrade;
import app.l2nx.highfive.repository.residence.model.CastleState;
import app.l2nx.highfive.repository.residence.model.ResidenceFunction;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class CastleManager {
    private static CastleManager instance;

    private List<Castle> castles = List.of();

    private final Int2LongMap castleSiegeDate = new Int2LongLinkedOpenHashMap();

    private static final int[] castleCirclets = {0, 6838, 6835, 6839, 6837, 6840, 6834, 6836, 8182, 8183};

    private final CastleStateRepository stateRepository;
    private final CastleFunctionRepository functionRepository;
    private final CastleDoorUpgradeRepository doorUpgradeRepository;
    private final ItemRepository itemRepository;

    public CastleManager(
            CastleStateRepository stateRepository,
            CastleFunctionRepository functionRepository,
            CastleDoorUpgradeRepository doorUpgradeRepository,
            ItemRepository itemRepository) {
        this.stateRepository = stateRepository;
        this.functionRepository = functionRepository;
        this.doorUpgradeRepository = doorUpgradeRepository;
        this.itemRepository = itemRepository;
        instance = this;
    }

    public int findNearestCastleIndex(WorldObject obj) {
        WorldPartition.assertOwner();
        return findNearestCastleIndex(obj, Long.MAX_VALUE);
    }

    public int findNearestCastleIndex(WorldObject obj, long maxDistanceValue) {
        WorldPartition.assertOwner();
        int index = getCastleIndex(obj);
        if (index < 0) {
            Castle castle;
            double distance;
            long maxDistance = maxDistanceValue;
            for (int i = 0; i < castles.size(); i++) {
                castle = castles.get(i);
                if (castle == null) {
                    continue;
                }

                distance = castle.getDistance(obj);
                if (maxDistance > distance) {
                    maxDistance = (long) distance;
                    index = i;
                }
            }
        }

        return index;
    }

    public Castle getCastleById(int castleId) {
        WorldPartition.assertOwner();
        for (Castle temp : castles) {
            if (temp.getResidenceId() == castleId) {
                return temp;
            }
        }

        return null;
    }

    public Castle getCastleByOwner(Clan clan) {
        WorldPartition.assertOwner();
        if (clan == null) {
            return null;
        }

        for (Castle temp : castles) {
            if (temp.getOwnerId() == clan.getId()) {
                return temp;
            }
        }

        return null;
    }

    public Castle getCastle(String name) {
        WorldPartition.assertOwner();
        for (Castle temp : castles) {
            if (temp.getName().equalsIgnoreCase(name.trim())) {
                return temp;
            }
        }

        return null;
    }

    public Castle getCastle(int x, int y, int z) {
        WorldPartition.assertOwner();
        for (Castle temp : castles) {
            if (temp.checkIfInZone(x, y, z)) {
                return temp;
            }
        }

        return null;
    }

    public Castle getCastle(WorldObject activeObject) {
        WorldPartition.assertOwner();
        return getCastle(activeObject.getX(), activeObject.getY(), activeObject.getZ());
    }

    public int getCastleIndex(int castleId) {
        WorldPartition.assertOwner();
        Castle castle;
        for (int i = 0; i < castles.size(); i++) {
            castle = castles.get(i);
            if ((castle != null) && (castle.getResidenceId() == castleId)) {
                return i;
            }
        }

        return -1;
    }

    public int getCastleIndex(WorldObject activeObject) {
        WorldPartition.assertOwner();
        return getCastleIndex(activeObject.getX(), activeObject.getY(), activeObject.getZ());
    }

    public int getCastleIndex(int x, int y, int z) {
        WorldPartition.assertOwner();
        Castle castle;
        for (int i = 0; i < castles.size(); i++) {
            castle = castles.get(i);
            if ((castle != null) && castle.checkIfInZone(x, y, z)) {
                return i;
            }
        }

        return -1;
    }

    public List<Castle> getCastles() {
        WorldPartition.assertOwner();
        return castles;
    }

    public boolean hasOwnedCastle() {
        WorldPartition.assertOwner();
        boolean hasOwnedCastle = false;
        for (Castle castle : castles) {
            if (castle.getOwnerId() > 0) {
                hasOwnedCastle = true;
                break;
            }
        }

        return hasOwnedCastle;
    }

    public void validateTaxes(int sealStrifeOwner) {
        WorldPartition.assertOwner();
        int maxTax;
        switch (sealStrifeOwner) {
            case SevenSigns.CABAL_DUSK: {
                maxTax = 5;
                break;
            }
            case SevenSigns.CABAL_DAWN: {
                maxTax = 25;
                break;
            }
            default: {
                maxTax = 15;
                break;
            }
        }

        for (Castle castle : castles) {
            if (castle.getTaxPercent() > maxTax) {
                castle.setTaxPercent(maxTax);
            }
        }
    }

    public int getCirclet() {
        WorldPartition.assertOwner();
        return getCircletByCastleId(1);
    }

    public int getCircletByCastleId(int castleId) {
        WorldPartition.assertOwner();
        if ((castleId > 0) && (castleId < 10)) {
            return castleCirclets[castleId];
        }

        return 0;
    }

    public void removeCirclet(Clan clan, int castleId) {
        WorldPartition.assertOwner();
        try (Snapshot<ClanMember> members = ScratchBuffers.empty()) {
            clan.collectMembers(members);
            for (ClanMember member : members) {
                removeCirclet(member, castleId);
            }
        }
    }

    public void removeCirclet(ClanMember member, int castleId) {
        WorldPartition.assertOwner();
        if (member == null) {
            return;
        }

        final int circletId = getCircletByCastleId(castleId);
        if (circletId == 0) {
            return;
        }

        final int memberId = member.getObjectId();
        OfflineRows.whenSettled(memberId, () -> removeCirclet(World.getPlayer(memberId), member, circletId));
    }

    private void removeCirclet(Player player, ClanMember member, int circletId) {
        if (player != null) {
            try {
                final Item circlet = player.getInventory().getItemByItemId(circletId);
                if (circlet != null) {
                    if (circlet.isEquipped()) {
                        player.getInventory().unEquipItemInSlot(circlet.getLocationSlot());
                    }

                    player.destroyItemByItemId(ItemProcessType.DESTROY, circletId, 1, player, true);
                }
                return;
            } catch (NullPointerException e) {
                // Continue removing offline.
            }
        }
        try {
            itemRepository.deleteByOwner(member.getObjectId(), circletId);
        } catch (DataAccessException e) {
            log.warn("Failed to remove castle circlets offline for player {}: {}", member.getName(), e.getMessage(), e);
        }
    }

    public void loadInstances() {
        WorldPartition.assertOwner();
        try {
            // An owner clan deleted outside the game leaves its castle with the tax it set; the next owner starts at 0.
            stateRepository.resetTaxOfUnownedCastles();
        } catch (DataAccessException e) {
            log.warn("Could not reset the tax of unowned castles: {}", e.getMessage(), e);
        }

        final List<Castle> loaded = new ArrayList<>();
        for (CastleTemplate template : CastleData.getInstance().getCastles()) {
            loaded.add(new Castle(template.id()));
        }
        castles = List.copyOf(loaded);

        log.info("Loaded {} castles", castles.size());
    }

    public void activateInstances() {
        WorldPartition.assertOwner();
        for (Castle castle : castles) {
            castle.activateInstance();
        }
    }

    public void registerSiegeDate(int castleId, long siegeDate) {
        WorldPartition.assertOwner();
        castleSiegeDate.put(castleId, siegeDate);
    }

    public int getSiegeDates(long siegeDate) {
        WorldPartition.assertOwner();
        int count = 0;
        final LongIterator dates = castleSiegeDate.values().iterator();
        while (dates.hasNext()) {
            if (Math.abs(dates.nextLong() - siegeDate) < 1000) {
                count++;
            }
        }

        return count;
    }

    /**
     * @return the stored state, or the initial state of a castle that has none yet
     */
    public CastleState findState(int castleId) {
        WorldPartition.assertOwner();
        try {
            return stateRepository.findById(castleId).orElseGet(() -> initialState(castleId));
        } catch (DataAccessException e) {
            log.warn("Could not load the state of castle {}: {}", castleId, e.getMessage(), e);
            return initialState(castleId);
        }
    }

    private static CastleState initialState(int castleId) {
        return CastleState.builder().castleId(castleId).registrationOver(true).build();
    }

    /** Frees the castle the clan held before; {@code clanId} 0 leaves this castle without an owner. */
    public void saveOwner(int castleId, int clanId) {
        WorldPartition.assertOwner();
        try {
            stateRepository.updateOwner(castleId, clanId);
        } catch (DataAccessException e) {
            log.warn("Could not save the owner of castle {}: {}", castleId, e.getMessage(), e);
        }
    }

    /** The treasury takes and gives adena: inside a move it commits with the holders on the other end. */
    public void saveTreasury(int castleId, long treasury) {
        WorldPartition.assertOwner();
        LinkedRecord.write("castle treasury", castleId, () -> stateRepository.updateTreasury(castleId, treasury));
    }

    public void saveTaxPercent(int castleId, int taxPercent) {
        WorldPartition.assertOwner();
        try {
            stateRepository.updateTaxPercent(castleId, taxPercent);
        } catch (DataAccessException e) {
            log.warn("Could not save the tax of castle {}: {}", castleId, e.getMessage(), e);
        }
    }

    public void saveShowNpcCrest(int castleId, boolean showNpcCrest) {
        WorldPartition.assertOwner();
        try {
            stateRepository.updateShowNpcCrest(castleId, showNpcCrest);
        } catch (DataAccessException e) {
            log.warn("Could not save the NPC crest flag of castle {}: {}", castleId, e.getMessage(), e);
        }
    }

    public void saveTicketBuyCount(int castleId, int ticketBuyCount) {
        WorldPartition.assertOwner();
        try {
            stateRepository.updateTicketBuyCount(castleId, ticketBuyCount);
        } catch (DataAccessException e) {
            log.warn("Could not save the ticket buy count of castle {}: {}", castleId, e.getMessage(), e);
        }
    }

    /**
     * @param siegeDate epoch milliseconds
     * @param registrationEndDate epoch milliseconds
     */
    public void saveSiegeSchedule(int castleId, long siegeDate, long registrationEndDate, boolean registrationOver) {
        WorldPartition.assertOwner();
        try {
            stateRepository.updateSiegeSchedule(
                    castleId, instantOrNull(siegeDate), instantOrNull(registrationEndDate), registrationOver);
        } catch (DataAccessException e) {
            log.warn("Could not save the siege date of castle {}: {}", castleId, e.getMessage(), e);
        }
    }

    public List<ResidenceFunction> findFunctions(int castleId) {
        WorldPartition.assertOwner();
        try {
            return functionRepository.findByCastle(castleId);
        } catch (DataAccessException e) {
            log.error("Could not load the functions of castle {}: {}", castleId, e.getMessage(), e);
            return List.of();
        }
    }

    public void saveFunction(int castleId, ResidenceFunction function) {
        WorldPartition.assertOwner();
        try {
            functionRepository.save(castleId, function);
        } catch (DataAccessException e) {
            log.error("Could not save function {} of castle {}: {}", function.type(), castleId, e.getMessage(), e);
        }
    }

    public void deleteFunction(int castleId, int functionType) {
        WorldPartition.assertOwner();
        try {
            functionRepository.delete(castleId, functionType);
        } catch (DataAccessException e) {
            log.error("Could not delete function {} of castle {}: {}", functionType, castleId, e.getMessage(), e);
        }
    }

    public List<CastleDoorUpgrade> findDoorUpgrades(int castleId) {
        WorldPartition.assertOwner();
        try {
            return doorUpgradeRepository.findByCastle(castleId);
        } catch (DataAccessException e) {
            log.warn("Could not load the door upgrades of castle {}: {}", castleId, e.getMessage(), e);
            return List.of();
        }
    }

    public void saveDoorUpgrade(int castleId, CastleDoorUpgrade upgrade) {
        WorldPartition.assertOwner();
        try {
            doorUpgradeRepository.save(castleId, upgrade);
        } catch (DataAccessException e) {
            log.warn("Could not save door upgrade {} of castle {}: {}", upgrade.doorId(), castleId, e.getMessage(), e);
        }
    }

    public void deleteDoorUpgrades(int castleId) {
        WorldPartition.assertOwner();
        try {
            doorUpgradeRepository.deleteByCastle(castleId);
        } catch (DataAccessException e) {
            log.warn("Could not delete the door upgrades of castle {}: {}", castleId, e.getMessage(), e);
        }
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static CastleManager getInstance() {
        WorldPartition.assertOwner();
        final CastleManager current = instance;
        if (current == null) {
            throw new IllegalStateException("CastleManager is used before the Spring context created it.");
        }
        return current;
    }
}
