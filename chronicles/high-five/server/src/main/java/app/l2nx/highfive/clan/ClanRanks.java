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
import app.l2nx.highfive.entity.clan.ClanPrivileges;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.clan.model.RankPrivilege;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The rights each rank of a clan has, as its leader has set them. */
@SingleWriter
public final class ClanRanks {
    public static final int FIRST = 1;
    /** The rank of the academy. */
    public static final int LAST = 9;

    private final Int2ObjectLinkedOpenHashMap<ClanPrivileges> rights = new Int2ObjectLinkedOpenHashMap<>();

    /** A member stored with any other rank can no longer be saved. */
    public static boolean isRank(int rank) {
        WorldPartition.assertOwner();
        return (rank >= FIRST) && (rank <= LAST);
    }

    public void restore(List<RankPrivilege> stored) {
        WorldPartition.assertOwner();
        stored.forEach(row -> setRights(row.id().powerGrade(), row.privilegeMask()));
    }

    public ClanPrivileges getRights(int rank) {
        WorldPartition.assertOwner();
        return rights.getOrDefault(rank, ClanPrivileges.NONE);
    }

    /** @param rank one there is: the caller asks {@link #isRank} for whatever a client has sent */
    public void setRights(int rank, int mask) {
        WorldPartition.assertOwner();
        if (mask == 0) {
            rights.remove(rank);
        } else {
            rights.put(rank, new ClanPrivileges(mask));
        }
    }

    /** A rank without rights has no row: the load reads it as none. */
    public List<RankPrivilege> getRows(UUID clanId) {
        WorldPartition.assertOwner();
        final List<RankPrivilege> rows = new ArrayList<>(rights.size());
        rights.forEach((rank, privileges) -> rows.add(RankPrivilege.builder()
                .id(new RankPrivilege.Key(clanId, rank))
                .privilegeMask(privileges.mask())
                .build()));
        return rows;
    }
}
