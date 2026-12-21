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
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.data.holders.FortTemplate;
import app.l2nx.highfive.data.xml.FortData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortAggregate;
import app.l2nx.highfive.mechanics.siege.StoredFort;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.FortDoorUpgradeRepository;
import app.l2nx.highfive.repository.residence.FortFunctionRepository;
import app.l2nx.highfive.repository.residence.FortStateRepository;
import app.l2nx.highfive.repository.residence.model.FortDoorUpgrade;
import app.l2nx.highfive.repository.residence.model.FortFunctionRow;
import app.l2nx.highfive.repository.residence.model.FortState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class FortManager {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static FortManager instance;

    private List<Fort> forts = List.of();

    private final FortStateRepository stateRepository;
    private final FortFunctionRepository functionRepository;
    private final FortDoorUpgradeRepository doorUpgradeRepository;
    private final JdbcAggregateOperations template;

    public FortManager(
            FortStateRepository stateRepository,
            FortFunctionRepository functionRepository,
            FortDoorUpgradeRepository doorUpgradeRepository,
            JdbcAggregateOperations template) {
        this.stateRepository = stateRepository;
        this.functionRepository = functionRepository;
        this.doorUpgradeRepository = doorUpgradeRepository;
        this.template = template;
        instance = this;
    }

    public int findNearestFortIndex(WorldObject obj) {
        WorldPartition.assertOwner();
        return findNearestFortIndex(obj, Long.MAX_VALUE);
    }

    public int findNearestFortIndex(WorldObject obj, long maxDistanceValue) {
        WorldPartition.assertOwner();
        int index = getFortIndex(obj);
        if (index < 0) {
            Fort fort;
            double distance;
            long maxDistance = maxDistanceValue;
            for (int i = 0; i < forts.size(); i++) {
                fort = forts.get(i);
                if (fort == null) {
                    continue;
                }

                distance = fort.getDistance(obj);
                if (maxDistance > distance) {
                    maxDistance = (long) distance;
                    index = i;
                }
            }
        }

        return index;
    }

    public Fort getFortById(int fortId) {
        WorldPartition.assertOwner();
        for (Fort fort : forts) {
            if (fort.getResidenceId() == fortId) {
                return fort;
            }
        }

        return null;
    }

    public Fort getFortByOwner(Clan clan) {
        WorldPartition.assertOwner();
        if (clan == null) {
            return null;
        }

        for (Fort fort : forts) {
            if (fort.getOwnerClan() == clan) {
                return fort;
            }
        }

        return null;
    }

    public Fort getFort(String name) {
        WorldPartition.assertOwner();
        for (Fort fort : forts) {
            if (fort.getName().equalsIgnoreCase(name.trim())) {
                return fort;
            }
        }

        return null;
    }

    public Fort getFort(int x, int y, int z) {
        WorldPartition.assertOwner();
        for (Fort fort : forts) {
            if (fort.checkIfInZone(x, y, z)) {
                return fort;
            }
        }

        return null;
    }

    public Fort getFort(WorldObject activeObject) {
        WorldPartition.assertOwner();
        return getFort(activeObject.getX(), activeObject.getY(), activeObject.getZ());
    }

    public int getFortIndex(int fortId) {
        WorldPartition.assertOwner();
        Fort fort;
        for (int i = 0; i < forts.size(); i++) {
            fort = forts.get(i);
            if ((fort != null) && (fort.getResidenceId() == fortId)) {
                return i;
            }
        }

        return -1;
    }

    public int getFortIndex(WorldObject activeObject) {
        WorldPartition.assertOwner();
        return getFortIndex(activeObject.getX(), activeObject.getY(), activeObject.getZ());
    }

    public int getFortIndex(int x, int y, int z) {
        WorldPartition.assertOwner();
        Fort fort;
        for (int i = 0; i < forts.size(); i++) {
            fort = forts.get(i);
            if ((fort != null) && fort.checkIfInZone(x, y, z)) {
                return i;
            }
        }

        return -1;
    }

    public List<Fort> getForts() {
        WorldPartition.assertOwner();
        return forts;
    }

    /** Reads every fort table once; the rows read become the first saved-rows of each fort's aggregate. */
    @StartupPass
    public void loadInstances() {
        WorldPartition.assertOwner();
        final Map<Integer, FortState> states =
                stateRepository.findAll().stream().collect(Collectors.toMap(FortState::fortId, Function.identity()));
        final Map<Integer, List<FortFunctionRow>> functions = functionRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().fortId()));
        final Map<Integer, List<FortDoorUpgrade>> doorUpgrades =
                doorUpgradeRepository.findAll().stream().collect(Collectors.groupingBy(FortDoorUpgrade::fortId));
        final List<Fort> loaded = new ArrayList<>();
        for (FortTemplate fortTemplate : FortData.getInstance().getForts()) {
            final int fortId = fortTemplate.id();
            final StoredFort stored = StoredFort.builder()
                    .state(states.get(fortId))
                    .functions(functions.getOrDefault(fortId, List.of()))
                    .doorUpgrades(doorUpgrades.getOrDefault(fortId, List.of()))
                    .build();
            final Fort fort = new Fort(fortId, stored);
            loaded.add(fort);
            WorldPartition.writeBehind().register(aggregate(fort, stored));
            // Published per fort: the NPCs a fort spawns may look up the forts built before it.
            forts = List.copyOf(loaded);
        }

        log.info("Loaded {} fortress", forts.size());
    }

    private FortAggregate aggregate(Fort fort, StoredFort stored) {
        final int fortId = fort.getResidenceId();
        return new FortAggregate(
                fort.getPersistentId(),
                List.of(
                        part(
                                "fort_states",
                                stored.state() == null ? List.of() : List.of(stored.state()),
                                fort::stateRows,
                                FortState::fortId,
                                () -> stateRepository.findById(fortId).stream().toList()),
                        part(
                                "fort_functions",
                                stored.functions(),
                                fort::functionRows,
                                FortFunctionRow::id,
                                () -> functionRepository.findAllByFortId(fortId)),
                        part(
                                "fort_door_upgrades",
                                stored.doorUpgrades(),
                                fort::doorUpgradeRows,
                                FortDoorUpgrade::doorId,
                                () -> doorUpgradeRepository.findAllByFortId(fortId))));
    }

    private <K, R> AggregatePart<K, R> part(
            String table, List<R> loaded, Supplier<List<R>> current, Function<R, K> key, Supplier<List<R>> stored) {
        return AggregatePart.keyed(table, loaded, current, key, new TemplatePartWriter<>(template), stored);
    }

    /**
     * Loads the fort doors and starts the fort sieges; the siege settings of {@link FortSiegeManager} must be loaded.
     */
    public void activateInstances() {
        WorldPartition.assertOwner();
        for (Fort fort : forts) {
            fort.activateInstance();
        }

        for (Fort fort : forts) {
            fort.getSiege().getSiegeGuardManager().loadSiegeGuard();
        }
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static FortManager getInstance() {
        WorldPartition.assertOwner();
        final FortManager current = instance;
        if (current == null) {
            throw new IllegalStateException("FortManager is used before the Spring context created it.");
        }
        return current;
    }
}
