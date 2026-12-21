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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.mechanics.siege.manor.ManorMode;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.partition.LinkedRecord;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.CastleManorRepository;
import app.l2nx.highfive.repository.residence.model.ManorProcurement;
import app.l2nx.highfive.repository.residence.model.ManorProduction;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.io.File;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * Castle manor system.
 * @author malyelfik, Stayway
 */
@Slf4j
@Component
@SingleWriter
public class CastleManorManager implements IXmlReader {
    private static CastleManorManager instance;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");

    private ManorMode mode = ManorMode.APPROVED;

    private Calendar nextModeChange = null;

    private final Int2ObjectMap<Seed> seeds = new Int2ObjectLinkedOpenHashMap<>();

    private final Int2ObjectMap<List<CropProcure>> procure = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<List<CropProcure>> procureNext = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<List<SeedProduction>> production = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<List<SeedProduction>> productionNext = new Int2ObjectLinkedOpenHashMap<>();

    private final CastleManorRepository manorRepository;

    public CastleManorManager(CastleManorRepository manorRepository) {
        this.manorRepository = manorRepository;
        instance = this;
    }

    /**
     * Loads the seeds and the manor of every castle and starts the manor cycle; {@link #load()} reads the seeds only.
     */
    public void init() {
        WorldPartition.assertOwner();
        if (GeneralConfig.ALLOW_MANOR) {
            load();
            loadDb();

            final Calendar currentTime = ClockBridge.calendar();
            final int hour = currentTime.get(Calendar.HOUR_OF_DAY);
            final int min = currentTime.get(Calendar.MINUTE);
            final int maintenanceMin = GeneralConfig.ALT_MANOR_REFRESH_MIN + GeneralConfig.ALT_MANOR_MAINTENANCE_MIN;
            if (((hour >= GeneralConfig.ALT_MANOR_REFRESH_TIME) && (min >= maintenanceMin))
                    || (hour < GeneralConfig.ALT_MANOR_APPROVE_TIME)
                    || ((hour == GeneralConfig.ALT_MANOR_APPROVE_TIME)
                            && (min <= GeneralConfig.ALT_MANOR_APPROVE_MIN))) {
                mode = ManorMode.MODIFIABLE;
            } else if ((hour == GeneralConfig.ALT_MANOR_REFRESH_TIME)
                    && (min >= GeneralConfig.ALT_MANOR_REFRESH_MIN)
                    && (min < maintenanceMin)) {
                mode = ManorMode.MAINTENANCE;
            } else {
                mode = ManorMode.APPROVED;
            }

            scheduleModeChange();

            if (!GeneralConfig.ALT_MANOR_SAVE_ALL_ACTIONS) {
                WorldPartition.loop()
                        .scheduleAtFixedRate(
                                this::storeMe,
                                TimeUnit.HOURS.toMillis(GeneralConfig.ALT_MANOR_SAVE_PERIOD_RATE),
                                TimeUnit.HOURS.toMillis(GeneralConfig.ALT_MANOR_SAVE_PERIOD_RATE),
                                TimeUnit.MILLISECONDS);
            }
        } else {
            mode = ManorMode.DISABLED;
            nextModeChange = null;
            log.info("Manor system is deactivated.");
        }
    }

    @Override
    public void load() {
        WorldPartition.assertOwner();
        parseDatapackFile("data/Seeds.xml");
        log.info("Loaded {} seeds.", seeds.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        WorldPartition.assertOwner();
        StatSet set;
        NamedNodeMap attrs;
        Node att;
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("castle".equalsIgnoreCase(d.getNodeName())) {
                        final int castleId = parseInteger(d.getAttributes(), "id");
                        for (Node c = d.getFirstChild(); c != null; c = c.getNextSibling()) {
                            if ("crop".equalsIgnoreCase(c.getNodeName())) {
                                set = new StatSet();
                                set.set("castleId", castleId);
                                attrs = c.getAttributes();
                                for (int i = 0; i < attrs.getLength(); i++) {
                                    att = attrs.item(i);
                                    set.set(att.getNodeName(), att.getNodeValue());
                                }

                                seeds.put(set.getInt("seedId"), new Seed(set));
                            }
                        }
                    }
                }
            }
        }
    }

    private void loadDb() {
        try {
            final Set<Integer> knownCropIds = getCropIds();
            for (Castle castle : CastleManager.getInstance().getCastles()) {
                final int castleId = castle.getResidenceId();
                production.put(castleId, knownProductions(manorRepository.findProductions(castleId, false)));
                productionNext.put(castleId, knownProductions(manorRepository.findProductions(castleId, true)));
                procure.put(
                        castleId, knownProcurements(manorRepository.findProcurements(castleId, false), knownCropIds));
                procureNext.put(
                        castleId, knownProcurements(manorRepository.findProcurements(castleId, true), knownCropIds));
            }

            log.info("Manor data loaded.");
        } catch (DataAccessException e) {
            log.warn("Unable to load manor data!", e);
        }
    }

    private List<SeedProduction> knownProductions(List<ManorProduction> stored) {
        final List<SeedProduction> known = new ArrayList<>(stored.size());
        for (ManorProduction row : stored) {
            if (seeds.containsKey(row.seedId())) {
                known.add(new SeedProduction(row.seedId(), row.amount(), row.price(), row.startAmount()));
            } else {
                log.warn("Unknown seed ID: {}", row.seedId());
            }
        }

        return known;
    }

    private static List<CropProcure> knownProcurements(List<ManorProcurement> stored, Set<Integer> knownCropIds) {
        final List<CropProcure> known = new ArrayList<>(stored.size());
        for (ManorProcurement row : stored) {
            if (knownCropIds.contains(row.cropId())) {
                known.add(
                        new CropProcure(row.cropId(), row.amount(), row.rewardType(), row.startAmount(), row.price()));
            } else {
                log.warn("Unknown crop ID: {}", row.cropId());
            }
        }

        return known;
    }

    private void scheduleModeChange() {
        nextModeChange = ClockBridge.calendar();
        nextModeChange.set(Calendar.SECOND, 0);

        switch (mode) {
            case MODIFIABLE: {
                nextModeChange.set(Calendar.HOUR_OF_DAY, GeneralConfig.ALT_MANOR_APPROVE_TIME);
                nextModeChange.set(Calendar.MINUTE, GeneralConfig.ALT_MANOR_APPROVE_MIN);

                if (nextModeChange.before(ClockBridge.calendar())) {
                    nextModeChange.add(Calendar.DATE, 1);
                }
                break;
            }
            case MAINTENANCE: {
                nextModeChange.set(Calendar.HOUR_OF_DAY, GeneralConfig.ALT_MANOR_REFRESH_TIME);
                nextModeChange.set(
                        Calendar.MINUTE, GeneralConfig.ALT_MANOR_REFRESH_MIN + GeneralConfig.ALT_MANOR_MAINTENANCE_MIN);

                if (nextModeChange.before(ClockBridge.calendar())) {
                    nextModeChange.add(Calendar.DATE, 1);
                }
                break;
            }
            case APPROVED: {
                nextModeChange.set(Calendar.HOUR_OF_DAY, GeneralConfig.ALT_MANOR_REFRESH_TIME);
                nextModeChange.set(Calendar.MINUTE, GeneralConfig.ALT_MANOR_REFRESH_MIN);

                if (nextModeChange.before(ClockBridge.calendar())) {
                    nextModeChange.add(Calendar.DATE, 1);
                }
                break;
            }
            case DISABLED: {
                return;
            }
            default: {
                return;
            }
        }

        long delay = nextModeChange.getTimeInMillis() - ClockBridge.wallMillis();

        if (delay < 1000) {
            delay = 1000;
            nextModeChange.setTimeInMillis(ClockBridge.wallMillis() + delay);
        }

        WorldPartition.loop().schedule(this::changeMode, delay, TimeUnit.MILLISECONDS);
    }

    public void changeMode() {
        WorldPartition.assertOwner();
        switch (mode) {
            case APPROVED: {
                mode = ManorMode.MAINTENANCE;

                // One move: delivered crops commit with the treasury refunds and the new period's manor.
                WorldPartition.writeBehind().move(() -> {
                    for (Castle castle : CastleManager.getInstance().getCastles()) {
                        final Clan owner = castle.getOwner();
                        if (owner == null) {
                            continue;
                        }

                        final int castleId = castle.getResidenceId();
                        final ItemContainer cwh = owner.getWarehouse();

                        for (CropProcure crop : procure.get(castleId)) {
                            if (crop.getStartAmount() > 0) {
                                if (crop.getStartAmount() != crop.getAmount()) {
                                    long harvestedAmount = (long) ((crop.getStartAmount() - crop.getAmount()) * 0.9);
                                    if ((harvestedAmount < 1)
                                            && (ClockBridge.random().nextInt(99) < 90)) {
                                        harvestedAmount = 1;
                                    }

                                    if (harvestedAmount > 0) {
                                        cwh.addItem(
                                                ItemProcessType.REWARD,
                                                getSeedByCrop(crop.getId()).getMatureId(),
                                                harvestedAmount,
                                                null,
                                                null);
                                    }
                                }

                                if (crop.getAmount() > 0) {
                                    castle.addToTreasuryNoTax(crop.getAmount() * crop.getPrice());
                                }
                            }
                        }

                        production.put(castleId, productionNext.get(castleId));
                        procure.put(castleId, procureNext.get(castleId));

                        if (castle.getTreasury() < getManorCost(castleId, false)) {
                            productionNext.put(castleId, Collections.emptyList());
                            procureNext.put(castleId, Collections.emptyList());
                        } else {
                            final List<SeedProduction> productionList = new ArrayList<>(productionNext.get(castleId));
                            for (SeedProduction seed : productionList) {
                                seed.setAmount(seed.getStartAmount());
                            }

                            productionNext.put(castleId, productionList);

                            final List<CropProcure> procureList = new ArrayList<>(procureNext.get(castleId));
                            for (CropProcure crop : procureList) {
                                crop.setAmount(crop.getStartAmount());
                            }

                            procureNext.put(castleId, procureList);
                        }

                        saveManor(castleId);
                    }
                });
                break;
            }
            case MAINTENANCE: {
                for (Castle castle : CastleManager.getInstance().getCastles()) {
                    final Clan owner = castle.getOwner();
                    if (owner != null) {
                        final ClanMember clanLeader = owner.getLeader();
                        if ((clanLeader != null) && clanLeader.isOnline()) {
                            clanLeader.getPlayer().sendPacket(SystemMessageId.THE_MANOR_INFORMATION_HAS_BEEN_UPDATED);
                        }
                    }
                }

                mode = ManorMode.MODIFIABLE;
                break;
            }
            case MODIFIABLE: {
                mode = ManorMode.APPROVED;

                for (Castle castle : CastleManager.getInstance().getCastles()) {
                    final Clan owner = castle.getOwner();
                    if (owner == null) {
                        continue;
                    }

                    final int castleId = castle.getResidenceId();
                    final ItemContainer cwh = owner.getWarehouse();

                    int requiredSlots = 0;
                    for (CropProcure crop : procureNext.get(castleId)) {
                        if ((crop.getStartAmount() > 0)
                                && (cwh.getAllItemsByItemId(
                                                getSeedByCrop(crop.getId()).getMatureId())
                                        == null)) {
                            requiredSlots++;
                        }
                    }

                    final long manorCost = getManorCost(castleId, true);

                    if (!cwh.validateCapacity(requiredSlots) && (castle.getTreasury() < manorCost)) {
                        productionNext.get(castleId).clear();
                        procureNext.get(castleId).clear();

                        final ClanMember clanLeader = owner.getLeader();
                        if ((clanLeader != null) && clanLeader.isOnline()) {
                            clanLeader
                                    .getPlayer()
                                    .sendPacket(
                                            SystemMessageId
                                                    .YOU_DO_NOT_HAVE_ENOUGH_FUNDS_IN_THE_CLAN_WAREHOUSE_FOR_THE_MANOR_TO_OPERATE);
                        }
                    } else {
                        castle.addToTreasuryNoTax(-manorCost);
                    }
                }

                if (GeneralConfig.ALT_MANOR_SAVE_ALL_ACTIONS) {
                    storeMe();
                }
                break;
            }
            case DISABLED: {
                return;
            }
        }

        scheduleModeChange();
    }

    public void setNextSeedProduction(List<SeedProduction> list, int castleId) {
        WorldPartition.assertOwner();
        productionNext.put(castleId, list);

        if (GeneralConfig.ALT_MANOR_SAVE_ALL_ACTIONS) {
            saveManor(castleId);
        }
    }

    public void setNextCropProcure(List<CropProcure> list, int castleId) {
        WorldPartition.assertOwner();
        procureNext.put(castleId, list);

        if (GeneralConfig.ALT_MANOR_SAVE_ALL_ACTIONS) {
            saveManor(castleId);
        }
    }

    /**
     * @return a read-only copy, {@code null} for a castle without a manor
     */
    public List<SeedProduction> getSeedProduction(int castleId, boolean nextPeriod) {
        WorldPartition.assertOwner();
        final List<SeedProduction> productions = productions(castleId, nextPeriod);
        return productions == null ? null : List.copyOf(productions);
    }

    private List<SeedProduction> productions(int castleId, boolean nextPeriod) {
        return nextPeriod ? productionNext.get(castleId) : production.get(castleId);
    }

    public SeedProduction getSeedProduct(int castleId, int seedId, boolean nextPeriod) {
        WorldPartition.assertOwner();
        for (SeedProduction sp : productions(castleId, nextPeriod)) {
            if (sp.getId() == seedId) {
                return sp;
            }
        }

        return null;
    }

    /**
     * @return a read-only copy, {@code null} for a castle without a manor
     */
    public List<CropProcure> getCropProcure(int castleId, boolean nextPeriod) {
        WorldPartition.assertOwner();
        final List<CropProcure> procurements = procurements(castleId, nextPeriod);
        return procurements == null ? null : List.copyOf(procurements);
    }

    private List<CropProcure> procurements(int castleId, boolean nextPeriod) {
        return nextPeriod ? procureNext.get(castleId) : procure.get(castleId);
    }

    public CropProcure getCropProcure(int castleId, int cropId, boolean nextPeriod) {
        WorldPartition.assertOwner();
        for (CropProcure cp : procurements(castleId, nextPeriod)) {
            if (cp.getId() == cropId) {
                return cp;
            }
        }

        return null;
    }

    public long getManorCost(int castleId, boolean nextPeriod) {
        WorldPartition.assertOwner();
        final List<CropProcure> procureList = procurements(castleId, nextPeriod);
        final List<SeedProduction> productionList = productions(castleId, nextPeriod);
        long totalCost = 0;

        for (SeedProduction seed : productionList) {
            Seed s = getSeed(seed.getId());
            totalCost += (s != null) ? (s.getSeedReferencePrice() * seed.getStartAmount()) : 1;
        }

        for (CropProcure crop : procureList) {
            totalCost += crop.getPrice() * crop.getStartAmount();
        }

        return totalCost;
    }

    public void storeMe() {
        WorldPartition.assertOwner();
        for (int castleId : production.keySet().toIntArray()) {
            saveManor(castleId);
        }
    }

    /**
     * Writes the castle's manor as memory holds it now. Inside a move it commits with the deal that changed the stock,
     * so no crash hands out seeds, crops or adena without it.
     */
    public void saveManor(int castleId) {
        WorldPartition.assertOwner();
        final List<ManorProduction> currentProduction = productionRows(production.get(castleId));
        final List<ManorProduction> nextProduction = productionRows(productionNext.get(castleId));
        final List<ManorProcurement> currentProcure = procurementRows(procure.get(castleId));
        final List<ManorProcurement> nextProcure = procurementRows(procureNext.get(castleId));
        LinkedRecord.write(
                "castle manor",
                castleId,
                () -> manorRepository.replaceCastle(
                        castleId, currentProduction, nextProduction, currentProcure, nextProcure));
    }

    private static List<ManorProduction> productionRows(List<SeedProduction> productions) {
        final List<ManorProduction> rows = new ArrayList<>(productions.size());
        for (SeedProduction production : productions) {
            rows.add(new ManorProduction(
                    production.getId(), production.getAmount(), production.getStartAmount(), production.getPrice()));
        }

        return rows;
    }

    private static List<ManorProcurement> procurementRows(List<CropProcure> procurements) {
        final List<ManorProcurement> rows = new ArrayList<>(procurements.size());
        for (CropProcure procurement : procurements) {
            rows.add(new ManorProcurement(
                    procurement.getId(),
                    procurement.getAmount(),
                    procurement.getStartAmount(),
                    procurement.getPrice(),
                    procurement.getReward()));
        }

        return rows;
    }

    public void resetManorData(int castleId) {
        WorldPartition.assertOwner();
        if (!GeneralConfig.ALLOW_MANOR) {
            return;
        }

        procure.get(castleId).clear();
        procureNext.get(castleId).clear();
        production.get(castleId).clear();
        productionNext.get(castleId).clear();

        if (GeneralConfig.ALT_MANOR_SAVE_ALL_ACTIONS) {
            saveManor(castleId);
        }
    }

    public boolean isUnderMaintenance() {
        WorldPartition.assertOwner();
        return mode == ManorMode.MAINTENANCE;
    }

    public boolean isManorApproved() {
        WorldPartition.assertOwner();
        return mode == ManorMode.APPROVED;
    }

    public boolean isModifiablePeriod() {
        WorldPartition.assertOwner();
        return mode == ManorMode.MODIFIABLE;
    }

    public String getCurrentModeName() {
        WorldPartition.assertOwner();
        return mode.toString();
    }

    public String getNextModeChange() {
        WorldPartition.assertOwner();
        if (nextModeChange == null) {
            return "Disabled";
        }

        return DATE_FORMAT.format(Instant.ofEpochMilli(nextModeChange.getTimeInMillis())
                .atZone(ClockBridge.wallClock().getZone()));
    }

    public List<Seed> getCrops() {
        WorldPartition.assertOwner();
        final List<Seed> seeds = new ArrayList<>();
        final List<Integer> cropIds = new ArrayList<>();
        for (Seed seed : this.seeds.values()) {
            if (!cropIds.contains(seed.getCropId())) {
                seeds.add(seed);
                cropIds.add(seed.getCropId());
            }
        }

        cropIds.clear();
        return seeds;
    }

    public Set<Seed> getSeedsForCastle(int castleId) {
        WorldPartition.assertOwner();
        final Set<Seed> result = new ObjectLinkedOpenHashSet<>();
        for (Seed seed : seeds.values()) {
            if (seed.getCastleId() == castleId) {
                result.add(seed);
            }
        }

        return result;
    }

    public Set<Integer> getSeedIds() {
        WorldPartition.assertOwner();
        return Set.copyOf(seeds.keySet());
    }

    public Set<Integer> getCropIds() {
        WorldPartition.assertOwner();
        final Set<Integer> result = new HashSet<>();
        for (Seed seed : seeds.values()) {
            result.add(seed.getCropId());
        }

        return result;
    }

    public Seed getSeed(int seedId) {
        WorldPartition.assertOwner();
        return seeds.get(seedId);
    }

    public Seed getSeedByCrop(int cropId, int castleId) {
        WorldPartition.assertOwner();
        for (Seed seed : getSeedsForCastle(castleId)) {
            if (seed.getCropId() == cropId) {
                return seed;
            }
        }

        return null;
    }

    public Seed getSeedByCrop(int cropId) {
        WorldPartition.assertOwner();
        for (Seed seed : seeds.values()) {
            if (seed.getCropId() == cropId) {
                return seed;
            }
        }

        return null;
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static CastleManorManager getInstance() {
        WorldPartition.assertOwner();
        final CastleManorManager current = instance;
        if (current == null) {
            throw new IllegalStateException("CastleManorManager is used before the Spring context created it.");
        }
        return current;
    }
}
