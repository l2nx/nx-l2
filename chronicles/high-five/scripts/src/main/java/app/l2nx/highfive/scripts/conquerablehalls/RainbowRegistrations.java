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
package app.l2nx.highfive.scripts.conquerablehalls;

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
import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Who has registered for Rainbow Springs: the four clans with the most War Decrees take the arenas. */
public final class RainbowRegistrations implements SiegeRegistrations {
    /** The owner of the hall pays none, and has an arena before all others. */
    private static final long DECREES_OF_THE_OWNER = 10_000;

    private final SiegableHall hall;
    private final RainbowArenas arenas;
    private final PlainRegistrations clans;
    /** By the handle of the clan. */
    private final Map<Integer, Long> decrees = new LinkedHashMap<>();
    /** The place of a clan is its arena, so nothing changes here once the registration is over. */
    private final List<Integer> finalists = new ArrayList<>();

    public RainbowRegistrations(SiegableHall hall, RainbowArenas arenas) {
        this.hall = hall;
        this.arenas = arenas;
        clans = new PlainRegistrations(hall.getId());
    }

    /** @return {@code null} for a hall without one */
    public Clan owner() {
        return ClanTable.getInstance().getClan(hall.getOwnerId());
    }

    /** Before the clan joins. */
    public void paid(Clan clan, long count) {
        decrees.put(clan.getId(), count);
    }

    /** Half of what the clan has paid. */
    public long refundOf(Clan clan) {
        return clan.getId() == hall.getOwnerId() ? 0 : decrees.getOrDefault(clan.getId(), 0L) / 2;
    }

    /** @return negative for a clan that does not play */
    public int arenaOf(Clan clan) {
        return clan == null ? -1 : finalists.indexOf(clan.getId());
    }

    int arenasInUse() {
        return finalists.size();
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

    /** One a game master brings when the arenas are given already stays out: from then on nothing changes who plays. */
    @Override
    public void add(SiegeClan clan) {
        WorldPartition.assertOwner();
        if (!hall.isRegistering()) {
            return;
        }
        final int clanId = clan.getClanId();
        decrees.putIfAbsent(clanId, clanId == hall.getOwnerId() ? DECREES_OF_THE_OWNER : 0);
        clans.add(clan);
        chooseFinalists();
    }

    /** A clan that is dissolved when the arenas are given leaves its arena empty: the others have paid, and play. */
    @Override
    public void remove(int clanId) {
        WorldPartition.assertOwner();
        if (hall.isRegistering()) {
            forget(clanId);
            chooseFinalists();
        }
    }

    private void forget(int clanId) {
        decrees.remove(clanId);
        clans.remove(clanId);
    }

    private void chooseFinalists() {
        List.copyOf(decrees.keySet()).stream()
                .filter(RainbowRegistrations::isBeingDissolved)
                .forEach(this::forget);
        finalists.clear();
        decrees.entrySet().stream()
                .sorted(Map.Entry.<Integer, Long>comparingByValue().reversed())
                .limit(RainbowArenas.PLACES.size())
                .forEach(clan -> finalists.add(clan.getKey()));
    }

    private static boolean isBeingDissolved(int clanId) {
        final Clan clan = ClanTable.getInstance().getClan(clanId);
        return (clan == null) || (clan.getDissolvingExpiryTime() > 0);
    }

    /** Also when the siege is called off: who waits in an arena goes home. */
    @Override
    public void clear() {
        WorldPartition.assertOwner();
        decrees.clear();
        clans.clear();
        finalists.clear();
        arenas.sendEverybodyHome();
    }

    /** The owner is enlisted before each siege again: it has no row, and nothing to get back. */
    @Override
    public RegistrationRows rows() {
        WorldPartition.assertOwner();
        final List<RainbowSpringsAttacker> rows = new ArrayList<>(decrees.size());
        decrees.forEach((clanId, count) -> ClanTable.getInstance()
                .findPersistentId(clanId)
                .filter(_ -> clanId != hall.getOwnerId())
                .ifPresent(id -> rows.add(new RainbowSpringsAttacker(id, count))));
        return RegistrationRows.builder().rainbowSpringsAttackers(rows).build();
    }

    @Override
    public void load(RegistrationRows rows) {
        WorldPartition.assertOwner();
        for (RainbowSpringsAttacker row : rows.rainbowSpringsAttackers()) {
            final int clanId = IdManager.getInstance().handleOf(row.clanId());
            decrees.put(clanId, row.warDecreeCount());
            clans.add(new SiegeClan(clanId, SiegeClanType.ATTACKER));
        }
        chooseFinalists();
    }
}
