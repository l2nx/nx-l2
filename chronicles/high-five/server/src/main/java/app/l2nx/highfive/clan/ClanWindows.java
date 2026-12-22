/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clan.view.ClanChanged;
import app.l2nx.highfive.clan.view.ClanDetails;
import app.l2nx.highfive.clan.view.ClanMemberChanged;
import app.l2nx.highfive.clan.view.ClanMemberView;
import app.l2nx.highfive.clan.view.ClanShown;
import app.l2nx.highfive.clan.view.ClanSubunitView;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.Clan.SubPledge;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What the members see of their clan. Changes of one pass are told once, at its end: a siege makes them by the hundred. */
@SingleWriter
public final class ClanWindows {
    private static final Set<Clan> CHANGED = new LinkedHashSet<>();
    private static final Set<ClanMember> CHANGED_MEMBERS = new LinkedHashSet<>();

    private ClanWindows() {}

    public static void show(Player player) {
        WorldPartition.assertOwner();
        final Clan clan = player.getClan();
        if (clan == null) {
            return;
        }
        player.tell(windowOf(clan));
        // Without it the client does not take the player for the leader.
        player.updateUserInfo();
    }

    public static ClanShown windowOf(Clan clan) {
        WorldPartition.assertOwner();
        final List<ClanMember> members = new ArrayList<>();
        clan.collectMembers(members);
        return new ClanShown(
                ClanDetails.of(clan),
                clan.getAllSubPledges().stream()
                        .map(subunit -> viewOf(clan, subunit))
                        .toList(),
                members.stream().map(ClanMemberView::of).toList());
    }

    public static ClanSubunitView viewOf(Clan clan, SubPledge subunit) {
        WorldPartition.assertOwner();
        final ClanMember leader = clan.getClanMember(subunit.getLeaderId());
        return new ClanSubunitView(subunit.getId(), subunit.getName(), leader == null ? null : leader.getName());
    }

    public static void tellChanged(Clan clan) {
        WorldPartition.assertOwner();
        if (CHANGED.add(clan)) {
            tellAtTheEndOfThePass();
        }
    }

    /** Nothing happens for a player without a clan. */
    public static void tellMemberChanged(Player player) {
        WorldPartition.assertOwner();
        final ClanMember member = ClanMemberships.memberOf(player);
        if (member != null) {
            tellMemberChanged(member);
        }
    }

    public static void tellMemberChanged(ClanMember member) {
        WorldPartition.assertOwner();
        if (CHANGED_MEMBERS.add(member)) {
            tellAtTheEndOfThePass();
        }
    }

    // Later changes of the pass go with the first one.
    private static void tellAtTheEndOfThePass() {
        if ((CHANGED.size() + CHANGED_MEMBERS.size()) == 1) {
            WorldPartition.loop().defer(ClanWindows::tellChanges);
        }
    }

    private static void tellChanges() {
        final List<Clan> clans = List.copyOf(CHANGED);
        final List<ClanMember> members = List.copyOf(CHANGED_MEMBERS);
        CHANGED.clear();
        CHANGED_MEMBERS.clear();
        for (Clan clan : clans) {
            MassWork.run(Kind.CROWD, () -> clan.broadcastToOnlineMembers(new ClanChanged(ClanDetails.of(clan))));
        }
        for (ClanMember member : members) {
            MassWork.run(Kind.CROWD, () -> tellChanged(member));
        }
    }

    private static void tellChanged(ClanMember member) {
        final Clan clan = member.getClan();
        // For whoever has left since, the client would add a new line.
        if (clan.getClanMember(member.getObjectId()) == member) {
            clan.broadcastToOnlineMembers(new ClanMemberChanged(ClanMemberView.of(member)));
        }
    }
}
