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
package app.l2nx.highfive.mechanics.siege;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.actor.instance.Artefact;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.entity.residences.AbstractResidence;
import app.l2nx.highfive.entity.residences.function.AbstractResidenceFunction;
import app.l2nx.highfive.entity.residences.function.ResidenceFunctions;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.entity.zone.type.ResidenceTeleportZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.managers.CastleSiegeAggregate;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.TerritoryWarManager.Territory;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PlaySound;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeShowInfoUpdate;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.model.CastleDoorUpgrade;
import app.l2nx.highfive.repository.residence.model.CastleFunctionRow;
import app.l2nx.highfive.repository.residence.model.CastleState;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class Castle extends AbstractResidence {
    private final UUID persistentId;

    // Load order of the doors, which respawn and lose their upgrades in it.
    private final List<Door> doors = new ObjectArrayList<>();

    // The hp ratio of every upgraded door by door id: the doors themselves are loaded only once the world activates.
    private final Int2IntMap doorUpgrades = new Int2IntLinkedOpenHashMap();

    int ownerId = 0;

    private Siege siege = null;

    private Calendar siegeDate;

    private boolean timeRegistrationOver =
            true; // True if Castle Lords set the time, or 24h is elapsed after the siege.

    private Calendar siegeTimeRegistrationEndDate; // Last siege end date + 1 day.

    private int taxPercent = 0;

    private double taxRate = 0;

    private long treasury = 0;

    private boolean showNpcCrest = false;
    private Clan formerOwner = null;

    private final ObjectLinkedOpenHashSet<Artefact> artefacts = new ObjectLinkedOpenHashSet<>(1);

    private final ResidenceFunctions<CastleFunction> function = new ResidenceFunctions<>();

    private int ticketBuyCount = 0;

    private Instant manorPeriodStartedAt;

    private boolean firstMidVictory = false;

    public static final int FUNC_TELEPORT = 1;

    public static final int FUNC_RESTORE_HP = 2;
    public static final int FUNC_RESTORE_MP = 3;
    public static final int FUNC_RESTORE_EXP = 4;
    public static final int FUNC_SUPPORT = 5;

    @SingleWriter
    public class CastleFunction extends AbstractResidenceFunction {
        public CastleFunction(int type, int lvl, int lease, long rate, long time, boolean cwh) {
            super(type, lvl, lease, rate, time);
            startFee(cwh);
        }

        @Override
        protected int residenceId() {
            return getResidenceId();
        }

        @Override
        protected boolean isOwned() {
            return ownerId > 0;
        }

        @Override
        protected UUID residenceAggregateId() {
            return persistentId;
        }

        @Override
        protected ItemContainer ownerWarehouse() {
            return ClanTable.getInstance().getClan(ownerId).getWarehouse();
        }

        @Override
        protected void removeUnpaid() {
            removeFunction(getType());
        }
    }

    public Castle(int castleId, StoredCastle stored) {
        super(castleId);
        persistentId = AggregateIds.named(CastleAggregate.TYPE, castleId);
        restore(stored.state());
        if (ownerId != 0) {
            loadFunctions(stored.functions());
            loadDoorUpgrade(stored.doorUpgrades());
        }
    }

    public UUID getPersistentId() {
        WorldPartition.assertOwner();
        return persistentId;
    }

    public CastleFunction getFunction(int type) {
        WorldPartition.assertOwner();
        return function.get(type);
    }

    public int getOwnerId() {
        WorldPartition.assertOwner();
        return ownerId;
    }

    /**
     * @return a read-only snapshot of the castle doors in load order
     */
    public List<Door> getDoors() {
        WorldPartition.assertOwner();
        return ObjectLists.unmodifiable(new ObjectArrayList<>(doors));
    }

    /**
     * @return a copy of the siege date; {@link #setSiegeDate} changes it
     */
    public Calendar getSiegeDate() {
        WorldPartition.assertOwner();
        return (Calendar) siegeDate.clone();
    }

    public void setSiegeDate(long millis) {
        WorldPartition.assertOwner();
        siegeDate.setTimeInMillis(millis);
    }

    public boolean isTimeRegistrationOver() {
        WorldPartition.assertOwner();
        return timeRegistrationOver;
    }

    public void setTimeRegistrationOver(boolean timeRegistrationOver) {
        WorldPartition.assertOwner();
        this.timeRegistrationOver = timeRegistrationOver;
    }

    public int getTaxPercent() {
        WorldPartition.assertOwner();
        return taxPercent;
    }

    public double getTaxRate() {
        WorldPartition.assertOwner();
        return taxRate;
    }

    public long getTreasury() {
        WorldPartition.assertOwner();
        return treasury;
    }

    public boolean isArtefact(WorldObject object) {
        WorldPartition.assertOwner();
        return artefacts.contains(object);
    }

    public int getTicketBuyCount() {
        WorldPartition.assertOwner();
        return ticketBuyCount;
    }

    public boolean isFirstMidVictory() {
        WorldPartition.assertOwner();
        return firstMidVictory;
    }

    public void setFirstMidVictory(boolean firstMidVictory) {
        WorldPartition.assertOwner();
        this.firstMidVictory = firstMidVictory;
    }

    public void engrave(Clan clan, WorldObject target) {
        WorldPartition.assertOwner();
        if (!artefacts.contains(target)) {
            return;
        }

        setOwner(clan);
        final MessageShownBuilder msg =
                MessageShown.builder(MessageKey.CLAN_S1_HAS_SUCCESSFULLY_ENGRAVED_THE_HOLY_ARTIFACT);
        msg.text(clan.getName());
        World.broadcastToAllOnlinePlayers(msg.build());
    }

    public void depositTax(long tax) {
        WorldPartition.assertOwner();
        requireNotNegative(tax);
        if (ownerId <= 0) {
            return;
        }

        long amount = tax;
        if (getName().equalsIgnoreCase("Schuttgart") || getName().equalsIgnoreCase("Goddard")) {
            final Castle rune = CastleManager.getInstance().getCastle("rune");
            if (rune != null) {
                final long runeTax = (long) (amount * rune.getTaxRate());
                if (rune.getOwnerId() > 0) {
                    rune.depositTax(runeTax);
                }

                amount -= runeTax;
            }
        }

        if (!getName().equalsIgnoreCase("aden")
                && !getName().equalsIgnoreCase("Rune")
                && !getName().equalsIgnoreCase("Schuttgart")
                && !getName().equalsIgnoreCase("Goddard")) {
            final Castle aden = CastleManager.getInstance().getCastle("aden");
            if (aden != null) {
                final long adenTax = (long) (amount * aden.getTaxRate());
                if (aden.getOwnerId() > 0) {
                    aden.depositTax(adenTax);
                }

                amount -= adenTax;
            }
        }

        deposit(amount);
    }

    public void deposit(long amount) {
        WorldPartition.assertOwner();
        requireNotNegative(amount);
        if (ownerId <= 0) {
            return;
        }

        final long taken = Math.min(amount, PlayerConfig.MAX_ADENA - treasury);
        if (taken < amount) {
            log.info("The treasury of {} is full: {} adena of its income are lost", getName(), amount - taken);
        }

        treasury += taken;
        WorldPartition.writeBehind().join(persistentId);
    }

    public boolean withdraw(long amount) {
        WorldPartition.assertOwner();
        requireNotNegative(amount);
        if ((ownerId <= 0) || (treasury < amount)) {
            return false;
        }

        treasury -= amount;
        WorldPartition.writeBehind().join(persistentId);
        return true;
    }

    private static void requireNotNegative(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Negative amount of adena: " + amount);
        }
    }

    public void banishForeigners() {
        WorldPartition.assertOwner();
        getResidenceZone().banishForeigners(ownerId);
    }

    public boolean checkIfInZone(int x, int y, int z) {
        WorldPartition.assertOwner();
        final SiegeZone zone = getZone();
        return (zone != null) && zone.isInsideZone(x, y, z);
    }

    public SiegeZone getZone() {
        WorldPartition.assertOwner();
        return ZoneManager.getInstance().getZoneByResidenceId(getResidenceId(), SiegeZone.class);
    }

    @Override
    public CastleZone getResidenceZone() {
        WorldPartition.assertOwner();
        return (CastleZone) super.getResidenceZone();
    }

    public ResidenceTeleportZone getTeleZone() {
        WorldPartition.assertOwner();
        return ZoneManager.getInstance().getZoneByResidenceId(getResidenceId(), ResidenceTeleportZone.class);
    }

    public void oustAllPlayers() {
        WorldPartition.assertOwner();
        getTeleZone().oustAllPlayers();
    }

    public double getDistance(WorldObject obj) {
        WorldPartition.assertOwner();
        return getZone().getDistanceToZone(obj);
    }

    public void closeDoor(Player player, int doorId) {
        WorldPartition.assertOwner();
        openCloseDoor(player, doorId, false);
    }

    public void openDoor(Player player, int doorId) {
        WorldPartition.assertOwner();
        openCloseDoor(player, doorId, true);
    }

    public void openCloseDoor(Player player, int doorId, boolean open) {
        WorldPartition.assertOwner();
        if (player.getClanId() != ownerId) {
            return;
        }

        final Door door = getDoor(doorId);
        if (door != null) {
            if (open) {
                door.openMe();
            } else {
                door.closeMe();
            }
        }
    }

    public void removeUpgrade() {
        WorldPartition.assertOwner();
        removeDoorUpgrade();
        removeTrapUpgrade();
        removeAllFunctions();
    }

    private void removeAllFunctions() {
        function.forEachType(this::removeFunction);
    }

    public void setOwner(Clan clan) {
        WorldPartition.assertOwner();
        if ((ownerId > 0) && ((clan == null) || (clan.getId() != ownerId))) {
            final Clan oldOwner = ClanTable.getInstance().getClan(getOwnerId());
            if (oldOwner != null) {
                if (formerOwner == null) {
                    formerOwner = oldOwner;
                }
                if (PlayerConfig.REMOVE_CASTLE_CIRCLETS) {
                    CastleManager.getInstance().removeCirclet(oldOwner, getResidenceId());
                }

                try {
                    final Player oldleader = oldOwner.getLeader().getPlayer();
                    if ((oldleader != null) && (oldleader.getMountType() == MountType.WYVERN)) {
                        oldleader.dismount();
                    }
                } catch (Exception e) {
                    log.warn("Exception in setOwner: {}", e.getMessage(), e);
                }

                oldOwner.setCastleId(0);
                for (Player member : oldOwner.getOnlineMembers(0)) {
                    removeResidentialSkills(member);
                    member.sendSkillList();
                }
            }
        }

        applyOwner(clan);
        setShowNpcCrest(false);

        if ((clan != null) && (clan.getFortId() > 0)) {
            FortManager.getInstance().getFortByOwner(clan).removeOwner();
        }

        if (getSiege().isInProgress()) {
            getSiege().midVictory();
        }

        TerritoryWarManager.getInstance().getTerritory(getResidenceId()).setOwnerClan(clan);

        if (clan != null) {
            for (Player member : clan.getOnlineMembers(0)) {
                giveResidentialSkills(member);
                member.sendSkillList();
            }
        }
    }

    public void removeOwner(Clan clan) {
        WorldPartition.assertOwner();
        if (clan != null) {
            formerOwner = clan;
            if (PlayerConfig.REMOVE_CASTLE_CIRCLETS) {
                CastleManager.getInstance().removeCirclet(formerOwner, getResidenceId());
            }

            for (Player member : clan.getOnlineMembers(0)) {
                removeResidentialSkills(member);
                member.sendSkillList();
            }

            clan.setCastleId(0);
            clan.broadcastToOnlineMembers(new PledgeShowInfoUpdate(clan));
        }

        applyOwner(null);
        if (getSiege().isInProgress()) {
            getSiege().midVictory();
        }

        final Territory territory = TerritoryWarManager.getInstance().getTerritory(getResidenceId());
        if (territory != null) {
            territory.setOwnerClan(null);
        }

        removeAllFunctions();
    }

    public void setTaxPercent(int taxPercent) {
        WorldPartition.assertOwner();
        if ((taxPercent < 0) || (taxPercent > 100)) {
            throw new IllegalArgumentException("Tax outside 0 to 100 percent: " + taxPercent);
        }

        this.taxPercent = taxPercent;
        taxRate = this.taxPercent / 100.0;
    }

    public void spawnDoor() {
        WorldPartition.assertOwner();
        spawnDoor(false);
    }

    public void spawnDoor(boolean isDoorWeak) {
        WorldPartition.assertOwner();
        try (Snapshot<Door> walk = ScratchBuffers.snapshot(doors)) {
            for (Door door : walk) {
                if (door.isDead()) {
                    door.doRevive();
                    door.setCurrentHp((isDoorWeak) ? (door.getMaxHp() / 2) : (door.getMaxHp()));
                }

                if (door.isOpen()) {
                    door.closeMe();
                }
            }
        }
    }

    /** @param stored {@code null} for a castle without a state row, which has the initial state */
    private void restore(CastleState stored) {
        final CastleState state = stored != null
                ? stored
                : CastleState.builder()
                        .castleId(getResidenceId())
                        .registrationOver(true)
                        .build();
        setName(CastleData.getInstance().getCastle(getResidenceId()).name());
        // No scheduled siege reads as a date in the past, which makes the siege schedule the next one.
        siegeDate = ClockBridge.calendar();
        siegeDate.setTimeInMillis(epochMillisOrZero(state.siegeAt()));
        siegeTimeRegistrationEndDate = ClockBridge.calendar();
        siegeTimeRegistrationEndDate.setTimeInMillis(epochMillisOrZero(state.registrationEndsAt()));
        timeRegistrationOver = state.registrationOver();
        taxPercent = state.taxPercent();
        treasury = state.treasury();
        showNpcCrest = state.showNpcCrest();
        ticketBuyCount = state.ticketBuyCount();
        manorPeriodStartedAt = state.manorPeriodStartedAt();
        taxRate = taxPercent / 100.0;
        ownerId = state.ownerClanId() == null ? 0 : IdManager.getInstance().handleOf(state.ownerClanId());
    }

    private void loadFunctions(List<CastleFunctionRow> stored) {
        for (CastleFunctionRow row : stored) {
            function.put(new CastleFunction(
                    row.id().functionType(),
                    row.functionLevel(),
                    row.lease(),
                    row.rateMs(),
                    epochMillisOrZero(row.endsAt()),
                    true));
        }
    }

    public void removeFunction(int functionType) {
        WorldPartition.assertOwner();
        function.remove(functionType);
    }

    public boolean updateFunctions(Player player, int type, int lvl, int lease, long rate, boolean addNew) {
        WorldPartition.assertOwner();
        if (player == null) {
            return false;
        }

        if ((lease > 0) && !Items.charge(ItemProcessType.FEE, player, Inventory.ADENA_ID, lease, null)) {
            return false;
        }

        if (addNew) {
            function.put(new CastleFunction(type, lvl, lease, rate, 0, false));
        } else if ((lvl == 0) && (lease == 0)) {
            removeFunction(type);
        } else if ((lease - function.get(type).getLease()) > 0) {
            function.put(new CastleFunction(type, lvl, lease, rate, -1, false));
        } else {
            function.get(type).change(lvl, lease);
        }

        return true;
    }

    public void activateInstance() {
        WorldPartition.assertOwner();
        loadDoor();
    }

    private void loadDoor() {
        for (Door door : DoorData.getInstance().getDoors()) {
            if ((door.getCastle() != null) && (door.getCastle().getResidenceId() == getResidenceId())) {
                doors.add(door);
            }
        }
    }

    private void loadDoorUpgrade(List<CastleDoorUpgrade> stored) {
        for (CastleDoorUpgrade upgrade : stored) {
            setDoorUpgrade(upgrade.doorId(), upgrade.hpRatio());
        }
    }

    private void removeDoorUpgrade() {
        try (Snapshot<Door> walk = ScratchBuffers.snapshot(doors)) {
            for (Door door : walk) {
                door.getStat().setUpgradeHpRatio(1);
                door.setCurrentHp(door.getCurrentHp());
            }
        }

        doorUpgrades.clear();
    }

    public void setDoorUpgrade(int doorId, int ratio) {
        WorldPartition.assertOwner();
        final Door door = doors.isEmpty() ? DoorData.getInstance().getDoor(doorId) : getDoor(doorId);
        if (door == null) {
            return;
        }

        door.getStat().setUpgradeHpRatio(ratio);
        door.setCurrentHp(door.getMaxHp());
        doorUpgrades.put(doorId, ratio);
        WorldPartition.writeBehind().join(persistentId);
    }

    private void applyOwner(Clan clan) {
        final Clan loser = getOwner();
        if (loser != null) {
            loser.saveWithResidence(persistentId);
        }

        if (clan != null) {
            clan.saveWithResidence(persistentId);
            final Castle held = CastleManager.getInstance().getCastleByOwner(clan);
            if ((held != null) && (held != this)) {
                // A clan holds one castle: winning another frees the one it held.
                held.ownerId = 0;
                clan.saveWithResidence(held.persistentId);
            }

            if (clan.getId() != ownerId) {
                // The new owner's treasury must not pay the previous clan's plan.
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().join(persistentId);
                    CastleManorManager.getInstance().clearNextPlan(getResidenceId());
                });
            }

            ownerId = clan.getId();
        } else {
            ownerId = 0;
            CastleManorManager.getInstance().resetManorData(getResidenceId());
        }

        if (clan != null) {
            clan.setCastleId(getResidenceId());
            clan.broadcastToOnlineMembers(new PledgeShowInfoUpdate(clan));
            clan.broadcastToOnlineMembers(new PlaySound(1, "Siege_Victory", 0, 0, 0, 0, 0));
        }
    }

    public Door getDoor(int doorId) {
        WorldPartition.assertOwner();
        if (doorId <= 0) {
            return null;
        }

        for (Door door : doors) {
            if (door.getId() == doorId) {
                return door;
            }
        }

        return null;
    }

    public Clan getOwner() {
        WorldPartition.assertOwner();
        return (ownerId != 0) ? ClanTable.getInstance().getClan(ownerId) : null;
    }

    public Siege getSiege() {
        WorldPartition.assertOwner();
        if (siege == null) {
            siege = new Siege(this);
        }

        return siege;
    }

    /**
     * @return a copy of the end of the siege time registration; {@link #setTimeRegistrationOverDate} changes it
     */
    public Calendar getTimeRegistrationOverDate() {
        WorldPartition.assertOwner();
        return (Calendar) registrationEndDate().clone();
    }

    public void setTimeRegistrationOverDate(long millis) {
        WorldPartition.assertOwner();
        registrationEndDate().setTimeInMillis(millis);
    }

    private Calendar registrationEndDate() {
        if (siegeTimeRegistrationEndDate == null) {
            siegeTimeRegistrationEndDate = ClockBridge.calendar();
        }

        return siegeTimeRegistrationEndDate;
    }

    public boolean getShowNpcCrest() {
        WorldPartition.assertOwner();
        return showNpcCrest;
    }

    public void setShowNpcCrest(boolean showNpcCrest) {
        WorldPartition.assertOwner();
        this.showNpcCrest = showNpcCrest;
    }

    public void updateClansReputation() {
        WorldPartition.assertOwner();
        final Clan owner = ClanTable.getInstance().getClan(getOwnerId());
        // A dissolved former owner has nothing to lose and does not cap the winner's reward.
        final Clan former = (formerOwner != null) && (ClanTable.getInstance().getClan(formerOwner.getId()) != null)
                ? formerOwner
                : null;
        if (former != null) {
            if (former != owner) {
                final int maxreward = Math.max(0, former.getReputationScore());
                former.takeReputationScore(FeatureConfig.LOOSE_CASTLE_POINTS);
                if (owner != null) {
                    owner.addReputationScore(Math.min(FeatureConfig.TAKE_CASTLE_POINTS, maxreward));
                    owner.broadcastToOnlineMembers(MessageShown.builder(
                                    MessageKey
                                            .SINCE_YOUR_CLAN_EMERGED_VICTORIOUS_FROM_THE_SIEGE_S1_POINTS_HAVE_BEEN_ADDED_TO_YOUR_CLAN_S_REPUTATION_SCORE)
                            .number(Math.min(FeatureConfig.TAKE_CASTLE_POINTS, maxreward))
                            .build());
                }

                former.broadcastToOnlineMembers(MessageShown.builder(
                                MessageKey
                                        .SINCE_YOUR_CLAN_WAS_DEFEATED_IN_A_SIEGE_S1_POINTS_HAVE_BEEN_DEDUCTED_FROM_YOUR_CLAN_S_REPUTATION_SCORE_AND_GIVEN_TO_THE_OPPOSING_CLAN)
                        .number(FeatureConfig.LOOSE_CASTLE_POINTS)
                        .build());
            } else {
                former.addReputationScore(FeatureConfig.CASTLE_DEFENDED_POINTS);
                former.broadcastToOnlineMembers(MessageShown.builder(
                                MessageKey
                                        .SINCE_YOUR_CLAN_EMERGED_VICTORIOUS_FROM_THE_SIEGE_S1_POINTS_HAVE_BEEN_ADDED_TO_YOUR_CLAN_S_REPUTATION_SCORE)
                        .number(FeatureConfig.CASTLE_DEFENDED_POINTS)
                        .build());
            }
        } else if (owner != null) {
            owner.addReputationScore(FeatureConfig.TAKE_CASTLE_POINTS);
            owner.broadcastToOnlineMembers(MessageShown.builder(
                            MessageKey
                                    .SINCE_YOUR_CLAN_EMERGED_VICTORIOUS_FROM_THE_SIEGE_S1_POINTS_HAVE_BEEN_ADDED_TO_YOUR_CLAN_S_REPUTATION_SCORE)
                    .number(FeatureConfig.TAKE_CASTLE_POINTS)
                    .build());
        }
    }

    @Override
    public void giveResidentialSkills(Player player) {
        WorldPartition.assertOwner();
        final Territory territory = TerritoryWarManager.getInstance().getTerritory(getResidenceId());
        if ((territory != null) && territory.getOwnedWardIds().contains(getResidenceId() + 80)) {
            for (int wardId : territory.getOwnedWardIds()) {
                final List<SkillLearn> territorySkills =
                        SkillTreeData.getInstance().getAvailableResidentialSkills(wardId);
                for (SkillLearn s : territorySkills) {
                    final Skill sk = SkillData.getInstance().getSkill(s.getSkillId(), s.getSkillLevel());
                    if (sk != null) {
                        player.addSkill(sk, false);
                    } else {
                        log.warn(
                                "Trying to add a null skill for Territory Ward Id: {}, skill Id: {} level: {}!",
                                wardId,
                                s.getSkillId(),
                                s.getSkillLevel());
                    }
                }
            }
        }

        super.giveResidentialSkills(player);
    }

    @Override
    public void removeResidentialSkills(Player player) {
        WorldPartition.assertOwner();
        if (TerritoryWarManager.getInstance().getTerritory(getResidenceId()) != null) {
            for (int wardId : TerritoryWarManager.getInstance()
                    .getTerritory(getResidenceId())
                    .getOwnedWardIds()) {
                final List<SkillLearn> territorySkills =
                        SkillTreeData.getInstance().getAvailableResidentialSkills(wardId);
                for (SkillLearn s : territorySkills) {
                    final Skill sk = SkillData.getInstance().getSkill(s.getSkillId(), s.getSkillLevel());
                    if (sk != null) {
                        player.removeSkill(sk, false, true);
                    } else {
                        log.warn(
                                "Trying to remove a null skill for Territory Ward Id: {}, skill Id: {} level: {}!",
                                wardId,
                                s.getSkillId(),
                                s.getSkillLevel());
                    }
                }
            }
        }

        super.removeResidentialSkills(player);
    }

    public void registerArtefact(Artefact artefact) {
        WorldPartition.assertOwner();
        artefacts.add(artefact);
    }

    public void setTicketBuyCount(int count) {
        WorldPartition.assertOwner();
        ticketBuyCount = count;
        WorldPartition.writeBehind().join(persistentId);
    }

    /**
     * @return the scheduled moment of the last period change, {@code null} when the castle never had a period
     */
    public Instant getManorPeriodStartedAt() {
        WorldPartition.assertOwner();
        return manorPeriodStartedAt;
    }

    public void setManorPeriodStartedAt(Instant manorPeriodStartedAt) {
        WorldPartition.assertOwner();
        this.manorPeriodStartedAt = manorPeriodStartedAt;
        WorldPartition.writeBehind().join(persistentId);
    }

    public int getTrapUpgradeLevel(int towerIndex) {
        WorldPartition.assertOwner();
        final TowerSpawn spawn =
                SiegeManager.getInstance().getFlameTowers(getResidenceId()).get(towerIndex);
        return (spawn != null) ? spawn.getUpgradeLevel() : 0;
    }

    public void setTrapUpgrade(int towerIndex, int level) {
        WorldPartition.assertOwner();
        final TowerSpawn spawn =
                SiegeManager.getInstance().getFlameTowers(getResidenceId()).get(towerIndex);
        if (spawn != null) {
            spawn.setUpgradeLevel(level);
            // The trap's row is the castle siege's, not the castle's.
            WorldPartition.writeBehind().join(AggregateIds.named(CastleSiegeAggregate.TYPE, getResidenceId()));
        }
    }

    private void removeTrapUpgrade() {
        for (TowerSpawn ts : SiegeManager.getInstance().getFlameTowers(getResidenceId())) {
            ts.setUpgradeLevel(0);
        }
    }

    public List<CastleState> stateRows() {
        WorldPartition.assertOwner();
        return List.of(CastleState.builder()
                .castleId(getResidenceId())
                .ownerClanId(ClanTable.getInstance().findPersistentId(ownerId).orElse(null))
                .taxPercent(taxPercent)
                .treasury(treasury)
                .siegeAt(instantOrNull(siegeDate.getTimeInMillis()))
                .registrationEndsAt(instantOrNull(registrationEndDate().getTimeInMillis()))
                .registrationOver(timeRegistrationOver)
                .showNpcCrest(showNpcCrest)
                .ticketBuyCount(ticketBuyCount)
                .manorPeriodStartedAt(manorPeriodStartedAt)
                .build());
    }

    public List<CastleFunctionRow> functionRows() {
        WorldPartition.assertOwner();
        return function.rows(castleFunction -> CastleFunctionRow.builder()
                .id(new CastleFunctionRow.Key(getResidenceId(), castleFunction.getType()))
                .functionLevel(castleFunction.getLevel())
                .lease(castleFunction.getLease())
                .rateMs(castleFunction.getRate())
                .endsAt(instantOrNull(castleFunction.getEndTime()))
                .build());
    }

    public List<CastleDoorUpgrade> doorUpgradeRows() {
        WorldPartition.assertOwner();
        final List<CastleDoorUpgrade> rows = new ArrayList<>(doorUpgrades.size());
        doorUpgrades.forEach((doorId, ratio) -> rows.add(CastleDoorUpgrade.builder()
                .doorId(doorId)
                .castleId(getResidenceId())
                .hpRatio(ratio)
                .build()));
        return rows;
    }

    @Override
    protected Class<CastleZone> residenceZoneType() {
        return CastleZone.class;
    }
}
