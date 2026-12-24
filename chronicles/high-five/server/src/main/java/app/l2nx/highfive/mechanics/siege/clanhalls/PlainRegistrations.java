/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.ClanHallSiegeAttacker;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/** Any clan may join, and nothing but that is kept of it. */
@SingleWriter
@RequiredArgsConstructor
public final class PlainRegistrations implements SiegeRegistrations {
    private final int hallId;
    private final Map<Integer, SiegeClan> attackers = new LinkedHashMap<>();

    @Override
    public Collection<SiegeClan> attackers() {
        WorldPartition.assertOwner();
        return List.copyOf(attackers.values());
    }

    @Override
    public SiegeClan attacker(int clanId) {
        WorldPartition.assertOwner();
        return attackers.get(clanId);
    }

    @Override
    public void add(SiegeClan clan) {
        WorldPartition.assertOwner();
        attackers.put(clan.getClanId(), clan);
    }

    @Override
    public void remove(int clanId) {
        WorldPartition.assertOwner();
        attackers.remove(clanId);
    }

    @Override
    public void clear() {
        WorldPartition.assertOwner();
        attackers.clear();
    }

    /** A clan no longer in the clan table has no row: its rows go with the clan's. */
    @Override
    public RegistrationRows rows() {
        WorldPartition.assertOwner();
        final List<ClanHallSiegeAttacker> rows = new ArrayList<>(attackers.size());
        attackers
                .keySet()
                .forEach(clanId -> ClanTable.getInstance()
                        .findPersistentId(clanId)
                        .ifPresent(
                                id -> rows.add(new ClanHallSiegeAttacker(new ClanHallSiegeAttacker.Key(hallId, id)))));
        return RegistrationRows.builder().attackers(rows).build();
    }

    @Override
    public void load(RegistrationRows rows) {
        WorldPartition.assertOwner();
        for (ClanHallSiegeAttacker row : rows.attackers()) {
            add(new SiegeClan(IdManager.getInstance().handleOf(row.id().clanId()), SiegeClanType.ATTACKER));
        }
    }
}
