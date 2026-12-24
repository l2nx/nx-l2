/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.clan;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.clan.model.SubPledgeRow;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The subunits a clan has founded, one of each type. */
@SingleWriter
public final class ClanSubunits {
    private final Int2ObjectLinkedOpenHashMap<ClanSubunit> byType = new Int2ObjectLinkedOpenHashMap<>();

    public void restore(List<SubPledgeRow> stored) {
        WorldPartition.assertOwner();
        for (SubPledgeRow row : stored) {
            final UUID leaderId = row.leaderCharacterId();
            final ClanSubunit subunit = new ClanSubunit(
                    row.id().pledgeType(),
                    row.name(),
                    leaderId == null ? 0 : IdManager.getInstance().handleOf(leaderId));
            if (row.reinforced()) {
                subunit.reinforce();
            }
            add(subunit);
        }
    }

    public void add(ClanSubunit subunit) {
        WorldPartition.assertOwner();
        byType.put(subunit.getType(), subunit);
    }

    /** @return {@code null} when the clan has not founded it, and for the main unit */
    public ClanSubunit get(int type) {
        WorldPartition.assertOwner();
        return byType.get(type);
    }

    /** @return {@code null} for none; the case of the letters does not matter */
    public ClanSubunit findByName(String name) {
        WorldPartition.assertOwner();
        return byType.values().stream()
                .filter(subunit -> subunit.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    /** A read-only snapshot in the order they were founded. */
    public List<ClanSubunit> getAll() {
        WorldPartition.assertOwner();
        return List.copyOf(byType.values());
    }

    /** @return the type of the subunit this member leads, 0 for none */
    public int getLedBy(int memberId) {
        WorldPartition.assertOwner();
        for (ClanSubunit subunit : byType.values()) {
            if (subunit.getLeaderId() == memberId) {
                return subunit.getType();
            }
        }
        return 0;
    }

    /**
     * @param type the first of its kind
     * @return this type or the next of the kind the clan has not founded, 0 when it has them all
     */
    public int getFree(int type) {
        WorldPartition.assertOwner();
        int free = type;
        while (byType.containsKey(free)) {
            free = switch (free) {
                case Clan.SUBUNIT_ROYAL1 -> Clan.SUBUNIT_ROYAL2;
                case Clan.SUBUNIT_KNIGHT1 -> Clan.SUBUNIT_KNIGHT2;
                case Clan.SUBUNIT_KNIGHT2 -> Clan.SUBUNIT_KNIGHT3;
                case Clan.SUBUNIT_KNIGHT3 -> Clan.SUBUNIT_KNIGHT4;
                default -> 0;
            };
        }
        return free;
    }

    public List<SubPledgeRow> getRows(UUID clanId) {
        WorldPartition.assertOwner();
        final List<SubPledgeRow> rows = new ArrayList<>(byType.size());
        byType.forEach((type, subunit) -> rows.add(SubPledgeRow.builder()
                .id(new SubPledgeRow.Key(clanId, type))
                .name(subunit.getName())
                .leaderCharacterId(
                        IdManager.getInstance().findId(subunit.getLeaderId()).orElse(null))
                .reinforced(subunit.isReinforced())
                .build()));
        return rows;
    }
}
