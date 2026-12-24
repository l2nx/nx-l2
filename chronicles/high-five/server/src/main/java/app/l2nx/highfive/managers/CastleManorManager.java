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
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.mechanics.siege.manor.ManorMode;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.CastleManorProcurementRepository;
import app.l2nx.highfive.repository.residence.CastleManorProductionRepository;
import app.l2nx.highfive.repository.residence.model.ManorProcurement;
import app.l2nx.highfive.repository.residence.model.ManorProduction;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.io.File;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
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

    private Instant nextModeChange;

    private final Int2ObjectMap<Seed> seeds = new Int2ObjectLinkedOpenHashMap<>();

    private final Int2ObjectMap<List<CropProcure>> procure = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<List<CropProcure>> procureNext = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<List<SeedProduction>> production = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<List<SeedProduction>> productionNext = new Int2ObjectLinkedOpenHashMap<>();

    private final CastleManorProductionRepository productionRepository;
    private final CastleManorProcurementRepository procurementRepository;
    private final JdbcAggregateOperations template;

    public CastleManorManager(
            CastleManorProductionRepository productionRepository,
            CastleManorProcurementRepository procurementRepository,
            JdbcAggregateOperations template) {
        this.productionRepository = productionRepository;
        this.procurementRepository = procurementRepository;
        this.template = template;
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

            // One reading of the clock for the mode and its timer; a refresh that passes meanwhile is the timer's.
            final ZonedDateTime now = now();
            mode = Collections.min(
                    List.of(ManorMode.APPROVED, ManorMode.MAINTENANCE, ManorMode.MODIFIABLE),
                    Comparator.comparing(candidate -> nextMoment(endOf(candidate), now)));
            scheduleModeChange(now);
            changePeriods(lastMoment(refreshTime(), now()));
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

    /** Reads the manor of every castle once; the rows read become the first saved-rows of each manor's aggregate. */
    @StartupPass
    private void loadDb() {
        final Set<Integer> knownCropIds = getCropIds();
        final Map<Integer, List<ManorProduction>> productions = productionRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().castleId()));
        final Map<Integer, List<ManorProcurement>> procurements = procurementRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().castleId()));
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            final int castleId = castle.getResidenceId();
            final List<ManorProduction> storedProductions = productions.getOrDefault(castleId, List.of());
            final List<ManorProcurement> storedProcurements = procurements.getOrDefault(castleId, List.of());
            production.put(castleId, knownProductions(storedProductions, false));
            productionNext.put(castleId, knownProductions(storedProductions, true));
            procure.put(castleId, knownProcurements(storedProcurements, false, knownCropIds));
            procureNext.put(castleId, knownProcurements(storedProcurements, true, knownCropIds));
            WorldPartition.writeBehind()
                    .register(new CastleManorAggregate(
                            aggregateId(castleId),
                            List.of(
                                    AggregatePart.keyed(
                                            "castle_manor_productions",
                                            storedProductions,
                                            () -> productionRows(castleId),
                                            ManorProduction::id,
                                            new TemplatePartWriter<>(template),
                                            () -> productionRepository.findAllByCastleId(castleId)),
                                    AggregatePart.keyed(
                                            "castle_manor_procurements",
                                            storedProcurements,
                                            () -> procurementRows(castleId),
                                            ManorProcurement::id,
                                            new TemplatePartWriter<>(template),
                                            () -> procurementRepository.findAllByCastleId(castleId)))));
        }

        log.info("Manor data loaded.");
    }

    private static UUID aggregateId(int castleId) {
        return AggregateIds.named(CastleManorAggregate.TYPE, castleId);
    }

    private List<SeedProduction> knownProductions(List<ManorProduction> stored, boolean nextPeriod) {
        final List<SeedProduction> known = new ArrayList<>(stored.size());
        stored.stream()
                .filter(row -> row.id().nextPeriod() == nextPeriod)
                .sorted(Comparator.comparingInt(row -> row.id().seedItemTemplateId()))
                .forEach(row -> {
                    final int seedId = row.id().seedItemTemplateId();
                    if (seeds.containsKey(seedId)) {
                        known.add(new SeedProduction(seedId, row.amount(), row.price(), row.startAmount()));
                    } else {
                        log.warn("Unknown seed ID: {}", seedId);
                    }
                });
        return known;
    }

    private static List<CropProcure> knownProcurements(
            List<ManorProcurement> stored, boolean nextPeriod, Set<Integer> knownCropIds) {
        final List<CropProcure> known = new ArrayList<>(stored.size());
        stored.stream()
                .filter(row -> row.id().nextPeriod() == nextPeriod)
                .sorted(Comparator.comparingInt(row -> row.id().cropItemTemplateId()))
                .forEach(row -> {
                    final int cropId = row.id().cropItemTemplateId();
                    if (knownCropIds.contains(cropId)) {
                        known.add(new CropProcure(
                                cropId, row.amount(), row.rewardType(), row.startAmount(), row.price()));
                    } else {
                        log.warn("Unknown crop ID: {}", cropId);
                    }
                });
        return known;
    }

    private static LocalTime refreshTime() {
        return LocalTime.of(GeneralConfig.ALT_MANOR_REFRESH_TIME, GeneralConfig.ALT_MANOR_REFRESH_MIN);
    }

    private static LocalTime endOf(ManorMode mode) {
        return switch (mode) {
            case APPROVED -> refreshTime();
            case MAINTENANCE -> refreshTime().plusMinutes(GeneralConfig.ALT_MANOR_MAINTENANCE_MIN);
            case MODIFIABLE -> LocalTime.of(GeneralConfig.ALT_MANOR_APPROVE_TIME, GeneralConfig.ALT_MANOR_APPROVE_MIN);
            case DISABLED -> throw new IllegalStateException("A disabled manor changes no mode");
        };
    }

    private static ZonedDateTime now() {
        final Clock wall = ClockBridge.wallClock();
        return wall.instant().atZone(wall.getZone());
    }

    private static Instant lastMoment(LocalTime time, ZonedDateTime now) {
        final Instant today = moment(now, 0, time);
        return today.isAfter(now.toInstant()) ? moment(now, -1, time) : today;
    }

    private static Instant nextMoment(LocalTime time, ZonedDateTime now) {
        final Instant today = moment(now, 0, time);
        return today.isBefore(now.toInstant()) ? moment(now, 1, time) : today;
    }

    /** From the date and not by adding to a moment, so a time the clocks skip or repeat is one moment for everyone. */
    private static Instant moment(ZonedDateTime now, int days, LocalTime time) {
        return ZonedDateTime.of(now.toLocalDate().plusDays(days), time, now.getZone())
                .toInstant();
    }

    private void scheduleModeChange(ZonedDateTime from) {
        nextModeChange = nextMoment(endOf(mode), from);
        final long delay = Math.max(1000, now().toInstant().until(nextModeChange, ChronoUnit.MILLIS));
        WorldPartition.loop().schedule(this::changeMode, delay, TimeUnit.MILLISECONDS);
    }

    public void changeMode() {
        WorldPartition.assertOwner();
        switch (mode) {
            case APPROVED: {
                mode = ManorMode.MAINTENANCE;

                changePeriods(nextModeChange);
                break;
            }
            case MAINTENANCE: {
                for (Castle castle : CastleManager.getInstance().getCastles()) {
                    final Clan owner = castle.getOwner();
                    if (owner != null) {
                        final ClanMember clanLeader = owner.getLeader();
                        if ((clanLeader != null) && clanLeader.isOnline()) {
                            clanLeader.getPlayer().tell(MessageKey.THE_MANOR_INFORMATION_HAS_BEEN_UPDATED);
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
                                && cwh.getAllItemsByItemId(
                                                getSeedByCrop(crop.getId()).getMatureId())
                                        .isEmpty()) {
                            requiredSlots++;
                        }
                    }

                    final long funds = castle.getTreasury() + refundOf(procure.get(castleId));
                    if (((requiredSlots > 0) && !cwh.validateCapacity(requiredSlots))
                            || (funds < getManorCost(castleId, true))) {
                        clearNextPlan(castleId);
                        tellFundsAreShort(owner);
                    }
                }
                break;
            }
            case DISABLED: {
                return;
            }
        }

        // From the moment that was due: a timer fires a little late, and a mode may end at that same moment.
        scheduleModeChange(nextModeChange.atZone(now().getZone()));
    }

    private void changePeriods(Instant scheduledAt) {
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            try {
                startPeriod(castle, scheduledAt);
            } catch (RuntimeException e) {
                log.error("The manor period of castle {} did not change", castle.getResidenceId(), e);
            }
        }
    }

    private void startPeriod(Castle castle, Instant scheduledAt) {
        final Instant startedAt = castle.getManorPeriodStartedAt();
        if ((startedAt != null) && !startedAt.isBefore(scheduledAt)) {
            return;
        }

        final Clan owner = castle.getOwner();
        if ((startedAt == null) || (owner == null)) {
            castle.setManorPeriodStartedAt(scheduledAt);
            return;
        }

        WorldPartition.writeBehind().move(() -> changePeriod(castle, owner, scheduledAt));
    }

    private void changePeriod(Castle castle, Clan owner, Instant scheduledAt) {
        // The moment and the ended period go first: a change that fails halfway is not made a second time.
        castle.setManorPeriodStartedAt(scheduledAt);
        final int castleId = castle.getResidenceId();
        joinMove(castleId);
        final List<CropProcure> ended = procure.put(castleId, new ArrayList<>());
        production.put(castleId, new ArrayList<>());
        final long manorCost = getManorCost(castleId, true);
        final long treasuryBefore = castle.getTreasury();
        try {
            deliver(owner.getWarehouse(), ended);
            castle.deposit(refundOf(ended));
            if (castle.withdraw(manorCost)) {
                production.put(castleId, productionNext.get(castleId));
                procure.put(castleId, procureNext.get(castleId));
            } else {
                tellFundsAreShort(owner);
            }

            productionNext.put(castleId, fullProductions(production.get(castleId)));
            procureNext.put(castleId, fullProcurements(procure.get(castleId)));
        } catch (RuntimeException e) {
            // Not repeated, so a GM settles it by hand from these numbers.
            log.error(
                    "Castle {}, clan {}: the manor period of {} stopped halfway. Ended period: {}; its refund: {} adena;"
                            + " cost of the new period: {} adena; treasury: {} before, {} now",
                    castleId,
                    owner.getName(),
                    scheduledAt,
                    ended.stream().map(CastleManorManager::describe).toList(),
                    refundOf(ended),
                    manorCost,
                    treasuryBefore,
                    castle.getTreasury());
            throw e;
        }
    }

    private static String describe(CropProcure crop) {
        return "crop %d: %d bought of %d"
                .formatted(crop.getId(), crop.getStartAmount() - crop.getAmount(), crop.getStartAmount());
    }

    private void deliver(ItemContainer warehouse, List<CropProcure> ended) {
        for (CropProcure crop : ended) {
            if (crop.getStartAmount() > 0) {
                if (crop.getStartAmount() != crop.getAmount()) {
                    long harvestedAmount = (long) ((crop.getStartAmount() - crop.getAmount()) * 0.9);
                    if ((harvestedAmount < 1) && (ClockBridge.random().nextInt(99) < 90)) {
                        harvestedAmount = 1;
                    }

                    if (harvestedAmount > 0) {
                        ItemTransfers.give(
                                ItemProcessType.REWARD,
                                warehouse,
                                getSeedByCrop(crop.getId()).getMatureId(),
                                harvestedAmount,
                                null,
                                null);
                    }
                }
            }
        }
    }

    private static long refundOf(List<CropProcure> crops) {
        return crops.stream()
                .mapToLong(crop -> crop.getAmount() * crop.getPrice())
                .sum();
    }

    private static List<SeedProduction> fullProductions(List<SeedProduction> plan) {
        final List<SeedProduction> full = new ArrayList<>(plan.size());
        for (SeedProduction seed : plan) {
            full.add(new SeedProduction(seed.getId(), seed.getStartAmount(), seed.getPrice(), seed.getStartAmount()));
        }

        return full;
    }

    private static List<CropProcure> fullProcurements(List<CropProcure> plan) {
        final List<CropProcure> full = new ArrayList<>(plan.size());
        for (CropProcure crop : plan) {
            full.add(new CropProcure(
                    crop.getId(), crop.getStartAmount(), crop.getReward(), crop.getStartAmount(), crop.getPrice()));
        }

        return full;
    }

    private static void tellFundsAreShort(Clan owner) {
        final ClanMember clanLeader = owner.getLeader();
        if ((clanLeader != null) && clanLeader.isOnline()) {
            clanLeader
                    .getPlayer()
                    .tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_FUNDS_IN_THE_CLAN_WAREHOUSE_FOR_THE_MANOR_TO_OPERATE);
        }
    }

    public boolean setNextSeedProduction(List<SeedProduction> list, int castleId) {
        WorldPartition.assertOwner();
        if (namesAnIdTwice(list) || !list.stream().allMatch(entry -> isWithinSeedData(entry, castleId))) {
            return false;
        }

        productionNext.put(castleId, list);
        return true;
    }

    public boolean setNextCropProcure(List<CropProcure> list, int castleId) {
        WorldPartition.assertOwner();
        if (namesAnIdTwice(list) || !list.stream().allMatch(entry -> isWithinCropData(entry, castleId))) {
            return false;
        }

        procureNext.put(castleId, list);
        return true;
    }

    private static boolean namesAnIdTwice(List<? extends SeedProduction> plan) {
        return plan.stream().mapToInt(SeedProduction::getId).distinct().count() < plan.size();
    }

    private boolean isWithinSeedData(SeedProduction entry, int castleId) {
        final Seed seed = getSeed(entry.getId());
        return (seed != null)
                && (seed.getCastleId() == castleId)
                && isWithin(entry, seed.getSeedLimit(), seed.getSeedMinPrice(), seed.getSeedMaxPrice());
    }

    private boolean isWithinCropData(CropProcure entry, int castleId) {
        final Seed seed = getSeedByCrop(entry.getId(), castleId);
        return (seed != null)
                && ((entry.getReward() == 1) || (entry.getReward() == 2))
                && isWithin(entry, seed.getCropLimit(), seed.getCropMinPrice(), seed.getCropMaxPrice());
    }

    private static boolean isWithin(SeedProduction entry, int limit, int minPrice, int maxPrice) {
        return (entry.getStartAmount() > 0)
                && (entry.getStartAmount() <= limit)
                && (entry.getPrice() >= minPrice)
                && (entry.getPrice() <= maxPrice);
    }

    public void clearNextPlan(int castleId) {
        WorldPartition.assertOwner();
        productionNext.put(castleId, new ArrayList<>());
        procureNext.put(castleId, new ArrayList<>());
        joinMove(castleId);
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
        final List<CropProcure> procurements = procurements(castleId, nextPeriod);
        return procurements == null
                ? null
                : procurements.stream()
                        .filter(crop -> crop.getId() == cropId)
                        .findFirst()
                        .orElse(null);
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

    /**
     * Inside a move the castle's manor commits with the deal that changed its stock, so no crash hands out seeds, crops
     * or adena without it.
     */
    public void joinMove(int castleId) {
        WorldPartition.assertOwner();
        WorldPartition.writeBehind().join(aggregateId(castleId));
    }

    public List<ManorProduction> productionRows(int castleId) {
        WorldPartition.assertOwner();
        final List<ManorProduction> rows = new ArrayList<>();
        addProductionRows(rows, castleId, false);
        addProductionRows(rows, castleId, true);
        return rows;
    }

    private void addProductionRows(List<ManorProduction> rows, int castleId, boolean nextPeriod) {
        for (SeedProduction seed : productions(castleId, nextPeriod)) {
            rows.add(ManorProduction.builder()
                    .id(new ManorProduction.Key(castleId, seed.getId(), nextPeriod))
                    .amount(seed.getAmount())
                    .startAmount(seed.getStartAmount())
                    .price(seed.getPrice())
                    .build());
        }
    }

    public List<ManorProcurement> procurementRows(int castleId) {
        WorldPartition.assertOwner();
        final List<ManorProcurement> rows = new ArrayList<>();
        addProcurementRows(rows, castleId, false);
        addProcurementRows(rows, castleId, true);
        return rows;
    }

    private void addProcurementRows(List<ManorProcurement> rows, int castleId, boolean nextPeriod) {
        for (CropProcure crop : procurements(castleId, nextPeriod)) {
            rows.add(ManorProcurement.builder()
                    .id(new ManorProcurement.Key(castleId, crop.getId(), nextPeriod))
                    .amount(crop.getAmount())
                    .startAmount(crop.getStartAmount())
                    .price(crop.getPrice())
                    .rewardType(crop.getReward())
                    .build());
        }
    }

    public void resetManorData(int castleId) {
        WorldPartition.assertOwner();
        if (!GeneralConfig.ALLOW_MANOR) {
            return;
        }

        procure.put(castleId, new ArrayList<>());
        procureNext.put(castleId, new ArrayList<>());
        production.put(castleId, new ArrayList<>());
        productionNext.put(castleId, new ArrayList<>());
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

        return DATE_FORMAT.format(nextModeChange.atZone(ClockBridge.wallClock().getZone()));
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
