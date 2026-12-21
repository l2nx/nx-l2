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
package app.l2nx.highfive.data.sql;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.Crest;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.crest.CrestRepository;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Loads and saves crests from database.
 * @author NosBit
 */
@Slf4j
@Component
@SingleWriter
public class CrestTable {
    private static CrestTable instance;

    private final Int2ObjectMap<Crest> crests = new Int2ObjectOpenHashMap<>();

    private final CrestRepository crestRepository;
    private final BackgroundQueries queries;

    // A crest stored while a reload reads may be missing from its rows: the reload keeps it.
    private final IntSet createdDuringReload = new IntOpenHashSet();
    private int reloadsReading;

    public CrestTable(CrestRepository crestRepository, BackgroundQueries queries) {
        this.crestRepository = crestRepository;
        this.queries = queries;
        instance = this;
    }

    /** Startup pass: reads the crests on the loop. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        apply(crestRepository.findAll());
    }

    /**
     * Reads the crests off the loop and rebuilds memory from them as {@link #load} does.
     *
     * @param reloaded on the world loop, once memory follows the database
     */
    public void reload(Runnable reloaded) {
        WorldPartition.assertOwner();
        reloadsReading++;
        queries.run(
                crestRepository::findAll,
                WorldPartition::offer,
                read -> {
                    final List<Crest> rows = new ArrayList<>(read);
                    createdDuringReload.forEach(id -> {
                        final Crest created = crests.get(id);
                        if (created != null) {
                            rows.add(created);
                        }
                    });
                    readDone();
                    apply(rows);
                    reloaded.run();
                },
                failure -> {
                    log.error("Crests not reloaded", failure);
                    readDone();
                });
    }

    private void readDone() {
        if (--reloadsReading == 0) {
            createdDuringReload.clear();
        }
    }

    private void apply(List<Crest> rows) {
        crests.clear();
        final Set<Integer> crestsInUse = new HashSet<>();
        for (Clan clan : ClanTable.getInstance().getClans()) {
            if (clan.getCrestId() != 0) {
                crestsInUse.add(clan.getCrestId());
            }

            if (clan.getCrestLargeId() != 0) {
                crestsInUse.add(clan.getCrestLargeId());
            }

            if (clan.getAllyCrestId() != 0) {
                crestsInUse.add(clan.getAllyCrestId());
            }
        }

        for (Crest crest : rows) {
            if (crestsInUse.contains(crest.getId())) {
                crests.put(crest.getId(), crest);
            } else {
                removeCrest(crest.getId());
            }
        }

        log.info("Loaded {} Crests.", crests.size());

        for (Clan clan : ClanTable.getInstance().getClans()) {
            if ((clan.getCrestId() != 0) && (getCrest(clan.getCrestId()) == null)) {
                log.info(
                        "Removing non-existent crest for clan {} [{}], crestId:{}",
                        clan.getName(),
                        clan.getId(),
                        clan.getCrestId());
                clan.setCrestId(0);
                clan.changeClanCrest(0);
            }

            if ((clan.getCrestLargeId() != 0) && (getCrest(clan.getCrestLargeId()) == null)) {
                log.info(
                        "Removing non-existent large crest for clan {} [{}], crestLargeId:{}",
                        clan.getName(),
                        clan.getId(),
                        clan.getCrestLargeId());
                clan.setCrestLargeId(0);
                clan.changeLargeCrest(0);
            }

            if ((clan.getAllyCrestId() != 0) && (getCrest(clan.getAllyCrestId()) == null)) {
                log.info(
                        "Removing non-existent ally crest for clan {} [{}], allyCrestId:{}",
                        clan.getName(),
                        clan.getId(),
                        clan.getAllyCrestId());
                clan.setAllyCrestId(0);
                clan.changeAllyCrest(0, true);
            }
        }
    }

    /**
     * @param crestId The crest id
     * @return {@code Crest} if crest is found, {@code null} if crest was not found.
     */
    public Crest getCrest(int crestId) {
        WorldPartition.assertOwner();
        return crests.get(crestId);
    }

    /**
     * Stores the crest off the loop, since the database gives its id, and hands it over once stored. A failure is
     * logged and hands nothing over; a crest whose clan was dissolved meanwhile is deleted again.
     *
     * @param created on the world loop, with the clan still in the world
     */
    public void createCrest(Clan owner, byte[] data, CrestType crestType, Consumer<Crest> created) {
        WorldPartition.assertOwner();
        queries.run(() -> crestRepository.create(data, crestType), WorldPartition::offer, crest -> {
            if (ClanTable.getInstance().getClan(owner.getId()) != owner) {
                deleteRow(crest.getId());
                return;
            }
            crests.put(crest.getId(), crest);
            if (reloadsReading > 0) {
                createdDuringReload.add(crest.getId());
            }
            created.accept(crest);
        });
    }

    public void removeCrest(int crestId) {
        WorldPartition.assertOwner();
        crests.remove(crestId);
        deleteRow(crestId);
    }

    // The rows naming the crest lose it by ON DELETE SET NULL; memory already dropped it. A delete by id repeats
    // safely.
    private void deleteRow(int crestId) {
        queries.runUntilCommitted(
                "Delete of crest " + crestId,
                () -> {
                    crestRepository.delete(crestId);
                    return crestId;
                },
                WorldPartition::offer,
                deleted -> {});
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static CrestTable getInstance() {
        WorldPartition.assertOwner();
        final CrestTable current = instance;
        if (current == null) {
            throw new IllegalStateException("CrestTable is used before the Spring context created it.");
        }
        return current;
    }
}
