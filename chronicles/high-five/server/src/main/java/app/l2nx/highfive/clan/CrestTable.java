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
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clan.CrestPicture;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.Crest;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.crest.CrestRepository;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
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

    public CrestTable(CrestRepository crestRepository, BackgroundQueries queries) {
        this.crestRepository = crestRepository;
        this.queries = queries;
        instance = this;
    }

    /** Startup pass: reads the crests on the loop. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        for (Clan clan : ClanTable.getInstance().getClans()) {
            final Clan leading = ClanTable.getInstance().getClan(clan.getAllyId());
            // A clan that was leaving the alliance when the server died may have kept an older crest, or none.
            if ((leading != null) && (leading.getAllyCrestId() != clan.getAllyCrestId())) {
                clan.setAllyCrestId(leading.getAllyCrestId());
            }
        }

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

        for (Crest crest : crestRepository.findAll()) {
            final byte[] picture = CrestPicture.of(crest.getType(), crest.getData());
            if (crestsInUse.contains(crest.getId()) && (picture != null)) {
                crests.put(crest.getId(), new Crest(crest.getId(), picture, crest.getType()));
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
     * @return {@code false} when the data is no picture of a crest, and nothing is stored
     */
    public boolean createCrest(Clan owner, byte[] data, CrestType crestType, Consumer<Crest> created) {
        WorldPartition.assertOwner();
        final byte[] picture = CrestPicture.of(crestType, data);
        if (picture == null) {
            return false;
        }
        queries.run(() -> crestRepository.create(picture, crestType), WorldPartition::offer, crest -> {
            if (ClanTable.getInstance().getClan(owner.getId()) != owner) {
                deleteRow(crest.getId());
                return;
            }
            crests.put(crest.getId(), crest);
            created.accept(crest);
        });
        return true;
    }

    /**
     * The row goes once the clans that had the crest are stored without it, all in one commit: a crash before that leaves
     * them the old crest, not none. When they cannot be stored, the next start finds the row unused.
     *
     * @param crestId 0 when there was none
     */
    public void forget(int crestId, List<Clan> clans) {
        WorldPartition.assertOwner();
        if (crests.remove(crestId) == null) {
            return;
        }
        final WriteBehind writeBehind = WorldPartition.writeBehind();
        writeBehind.move(() -> clans.forEach(clan -> writeBehind.join(clan.getPersistentId())));
        writeBehind.save(clans.getFirst().getPersistentId(), CommitMode.SYNCHRONOUS, outcome -> {
            if (outcome instanceof SaveOutcome.Committed) {
                deleteRow(crestId);
            }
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
