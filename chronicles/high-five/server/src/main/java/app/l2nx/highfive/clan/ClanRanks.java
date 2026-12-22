/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
