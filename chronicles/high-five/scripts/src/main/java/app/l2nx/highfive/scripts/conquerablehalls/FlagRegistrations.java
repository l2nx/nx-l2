/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.conquerablehalls;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.clanhalls.PlainRegistrations;
import app.l2nx.highfive.mechanics.siege.clanhalls.RegistrationRows;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeRegistrations;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

/** Each clan of a war of the flags has a flag, and the warrior its leader has chosen for it serves its members. */
@Slf4j
@SingleWriter
final class FlagRegistrations implements SiegeRegistrations {
    static final int MOST_CHALLENGERS = 5;
    static final int MOST_MEMBERS = 18;

    private final SiegableHall hall;
    private final FlagWarHall war;
    private final PlainRegistrations clans;
    /** By the handle of the clan, only of those that are not out of the war. */
    private final Map<Integer, Entrant> entrants = new LinkedHashMap<>();

    static final class Entrant {
        final int flag;
        final Set<Integer> members = new LinkedHashSet<>();
        /** The kind its leader has chosen, 0 before that. */
        int warrior;

        private Entrant(int flag) {
            this.flag = flag;
        }
    }

    FlagRegistrations(SiegableHall hall, FlagWarHall war) {
        this.hall = hall;
        this.war = war;
        clans = new PlainRegistrations(war.hallId());
    }

    /** Read-only, in the order the clans have registered. */
    Map<Integer, Entrant> entrants() {
        return Collections.unmodifiableMap(entrants);
    }

    /** @return {@code null} for a clan that has not registered or is out of the war */
    Entrant entrant(int clanId) {
        return entrants.get(clanId);
    }

    /** Its warrior is dead: it does not come back after a restart, but counts as an attacker until the siege has ended. */
    void defeat(int clanId) {
        entrants.remove(clanId);
    }

    @Override
    public Collection<SiegeClan> attackers() {
        WorldPartition.assertOwner();
        return clans.attackers();
    }

    @Override
    public SiegeClan attacker(int clanId) {
        WorldPartition.assertOwner();
        return clans.attacker(clanId);
    }

    /** A sixth challenger, whom only a game master can bring, has no flag to fight under and stays out. */
    @Override
    public void add(SiegeClan clan) {
        WorldPartition.assertOwner();
        final int clanId = clan.getClanId();
        if (!entrants.containsKey(clanId)) {
            final boolean owner = clanId == hall.getOwnerId();
            final int flag = owner ? war.flagOfTheOwner() : freeFlag();
            if (!owner && (flag >= (war.firstFlag() + MOST_CHALLENGERS))) {
                return;
            }
            final Entrant entrant = new Entrant(flag);
            final Clan joining = ClanTable.getInstance().getClan(clanId);
            if (joining != null) {
                entrant.members.add(joining.getLeaderId());
            }
            entrants.put(clanId, entrant);
        }
        clans.add(clan);
    }

    /** Not by the number of clans: one that was dissolved leaves a gap, and two clans cannot share a flag. */
    private int freeFlag() {
        final Set<Integer> taken =
                entrants.values().stream().map(entrant -> entrant.flag).collect(Collectors.toSet());
        int flag = war.firstFlag();
        while (taken.contains(flag)) {
            flag++;
        }
        return flag;
    }

    @Override
    public void remove(int clanId) {
        WorldPartition.assertOwner();
        clans.remove(clanId);
        entrants.remove(clanId);
    }

    @Override
    public void clear() {
        WorldPartition.assertOwner();
        clans.clear();
        entrants.clear();
    }

    @Override
    public RegistrationRows rows() {
        WorldPartition.assertOwner();
        final List<FlagWarAttacker> flags = new ArrayList<>(entrants.size());
        final List<FlagWarAttackerMember> members = new ArrayList<>();
        entrants.forEach((clanId, entrant) -> ClanTable.getInstance()
                .findPersistentId(clanId)
                .ifPresent(id -> {
                    flags.add(FlagWarAttacker.builder()
                            .id(new FlagWarAttacker.Key(war.hallId(), id))
                            .flagNpcId(entrant.flag)
                            .allyNpcId(entrant.warrior == 0 ? null : entrant.warrior)
                            .build());
                    entrant.members.forEach(member -> IdManager.getInstance()
                            .findId(member)
                            .ifPresent(characterId -> members.add(new FlagWarAttackerMember(
                                    new FlagWarAttackerMember.Key(war.hallId(), id, characterId)))));
                }));
        return clans.rows().toBuilder()
                .flagWarAttackers(flags)
                .flagWarMembers(members)
                .build();
    }

    @Override
    public void load(RegistrationRows rows) {
        WorldPartition.assertOwner();
        final Map<UUID, List<FlagWarAttackerMember>> members = rows.flagWarMembers().stream()
                .collect(Collectors.groupingBy(row -> row.id().clanId()));
        for (FlagWarAttacker row : rows.flagWarAttackers()) {
            final UUID id = row.id().clanId();
            final int clanId = IdManager.getInstance().handleOf(id);
            // It is enlisted again when the registration ends.
            if (clanId == hall.getOwnerId()) {
                continue;
            }
            if (ClanTable.getInstance().getClan(clanId) == null) {
                log.warn("Clan {} attacks {} and does not exist", clanId, hall.getName());
                continue;
            }

            final Entrant entrant = new Entrant(row.flagNpcId());
            entrant.warrior = row.allyNpcId() == null ? 0 : row.allyNpcId();
            members.getOrDefault(id, List.of())
                    .forEach(member -> entrant.members.add(
                            IdManager.getInstance().handleOf(member.id().characterId())));
            entrants.put(clanId, entrant);
            clans.add(new SiegeClan(clanId, SiegeClanType.ATTACKER));
        }
    }
}
