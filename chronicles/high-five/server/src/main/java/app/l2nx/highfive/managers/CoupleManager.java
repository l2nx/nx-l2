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

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterRowHolder;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.Couple;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.world.CoupleRepository;
import app.l2nx.highfive.repository.world.model.CoupleRow;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * @author evill33t
 */
@Slf4j
@Component
@SingleWriter
public class CoupleManager implements CharacterRowHolder {
    private static final UUID AGGREGATE_ID = AggregateIds.named(CouplesAggregate.TYPE);

    private static CoupleManager instance;

    private final List<Couple> couples = new ArrayList<>();
    // The players of an engagement whose row is being stored: neither may engage meanwhile.
    private final IntSet engaging = new IntOpenHashSet();
    private AggregatePart<Long, CoupleRow> part;

    private final CoupleRepository coupleRepository;
    private final JdbcAggregateOperations template;
    private final BackgroundQueries queries;

    public CoupleManager(
            CoupleRepository coupleRepository, JdbcAggregateOperations template, BackgroundQueries queries) {
        this.coupleRepository = coupleRepository;
        this.template = template;
        this.queries = queries;
        instance = this;
    }

    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final List<CoupleRow> stored = coupleRepository.findAll();
        stored.forEach(row -> couples.add(new Couple(row)));
        part = AggregatePart.keyed(
                "couples",
                stored,
                this::rows,
                CoupleRow::id,
                new TemplatePartWriter<>(template),
                coupleRepository::findAll);
        WorldPartition.writeBehind().register(new CouplesAggregate(AGGREGATE_ID, List.of(part)));
        log.info("Loaded {} couples(s)", couples.size());
    }

    public List<CoupleRow> rows() {
        WorldPartition.assertOwner();
        return couples.stream().map(Couple::row).toList();
    }

    public List<Couple> getCouples() {
        WorldPartition.assertOwner();
        return List.copyOf(couples);
    }

    public Couple getCouple(long coupleId) {
        WorldPartition.assertOwner();
        final int index = getCoupleIndex(coupleId);
        return index >= 0 ? couples.get(index) : null;
    }

    /**
     * The row's id comes from the database, so the couple enters memory once the row is inserted under the aggregate's
     * in-flight mark: no save runs meanwhile and the next finds the row saved.
     */
    public void createCouple(Player player1, Player player2) {
        WorldPartition.assertOwner();
        if ((player1 == null)
                || (player2 == null)
                || (player1.getPartnerId() != 0)
                || (player2.getPartnerId() != 0)
                || engaging.contains(player1.getObjectId())
                || engaging.contains(player2.getObjectId())) {
            return;
        }

        final int player1id = player1.getObjectId();
        final int player2id = player2.getObjectId();
        final CoupleRow row = CoupleRow.builder()
                .firstCharacterId(player1.getCharacterId())
                .secondCharacterId(player2.getCharacterId())
                .engagedAt(Instant.ofEpochMilli(ClockBridge.wallMillis()))
                .build();
        engaging.add(player1id);
        engaging.add(player2id);
        // A divorce leaves its row until the couples' window, and its characters' unique keys would refuse the new one.
        WorldPartition.writeBehind().save(AGGREGATE_ID, CommitMode.SYNCHRONOUS, saved -> {
            if (saved instanceof SaveOutcome.Failed failed) {
                notCreated(player1id, player2id, failed.cause());
                return;
            }
            final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
            inFlight.whenIdle(AGGREGATE_ID, () -> {
                inFlight.tryBegin(AGGREGATE_ID);
                queries.run(
                        () -> template.insert(row),
                        WorldPartition::offer,
                        stored -> {
                            part.committedElsewhere(Map.of(stored.id(), stored), List.of());
                            final Couple couple = new Couple(stored);
                            couples.add(couple);
                            // Paired before the hold ends: ending the mark runs the work queued behind it.
                            paired(World.getPlayer(player1id), player2id, couple.getId());
                            paired(World.getPlayer(player2id), player1id, couple.getId());
                            engaging.remove(player1id);
                            engaging.remove(player2id);
                            inFlight.end(AGGREGATE_ID);
                        },
                        failure -> {
                            inFlight.end(AGGREGATE_ID);
                            notCreated(player1id, player2id, failure);
                        });
            });
        });
    }

    private void notCreated(int player1id, int player2id, Throwable failure) {
        log.error("Couple of {} and {} not created", player1id, player2id, failure);
        engaging.remove(player1id);
        engaging.remove(player2id);
    }

    // A player who left meanwhile takes the couple when entering the world.
    private static void paired(Player player, int partnerId, long coupleId) {
        if (player != null) {
            player.setPartnerId(partnerId);
            player.setCoupleId(coupleId);
        }
    }

    public void deleteCouple(long coupleId) {
        WorldPartition.assertOwner();
        final int index = getCoupleIndex(coupleId);
        if (index < 0) {
            return;
        }

        final Couple couple = couples.get(index);
        final Player player1 = World.getPlayer(couple.getPlayer1Id());
        final Player player2 = World.getPlayer(couple.getPlayer2Id());
        if (player1 != null) {
            player1.setPartnerId(0);
            player1.setMarried(false);
            player1.setCoupleId(0);
            player1.setMarryRequest(false);
            player1.setMarryAccepted(false);
        }

        if (player2 != null) {
            player2.setPartnerId(0);
            player2.setMarried(false);
            player2.setCoupleId(0);
            player2.setMarryRequest(false);
            player2.setMarryAccepted(false);
        }

        couples.remove(index);
    }

    /** The character's row deletion cascades to its couple: memory follows and the partner is single again. */
    @Override
    public void forgetCharacter(int handle, UUID characterId) {
        WorldPartition.assertOwner();
        couples.stream()
                .filter(couple -> (couple.getPlayer1Id() == handle) || (couple.getPlayer2Id() == handle))
                .findFirst()
                .ifPresent(couple -> deleteCouple(couple.getId()));
    }

    public int getCoupleIndex(long coupleId) {
        WorldPartition.assertOwner();
        int i = 0;
        for (Couple temp : couples) {
            if ((temp != null) && (temp.getId() == coupleId)) {
                return i;
            }

            i++;
        }

        return -1;
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static CoupleManager getInstance() {
        WorldPartition.assertOwner();
        final CoupleManager current = instance;
        if (current == null) {
            throw new IllegalStateException("CoupleManager is used before the Spring context created it.");
        }
        return current;
    }
}
