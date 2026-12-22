/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import java.util.ArrayList;
import java.util.List;

/** The wars between clans: each keeps those it has declared and knows who has declared one against it. */
@SingleWriter
public final class ClanWars {
    private ClanWars() {}

    public static void declare(Clan clan, Clan enemy) {
        WorldPartition.assertOwner();
        clan.setEnemyClan(enemy);
        enemy.setAttackerClan(clan);
        tellChanged(clan, enemy);
        clan.broadcastToOnlineMembers(MessageShown.builder(
                        MessageKey
                                .A_CLAN_WAR_HAS_BEEN_DECLARED_AGAINST_THE_CLAN_S1_IF_YOU_ARE_KILLED_DURING_THE_CLAN_WAR_BY_MEMBERS_OF_THE_OPPOSING_CLAN_YOU_WILL_ONLY_LOSE_A_QUARTER_OF_THE_NORMAL_EXPERIENCE_FROM_DEATH)
                .text(enemy.getName())
                .build());
        enemy.broadcastToOnlineMembers(MessageShown.builder(MessageKey.S1_HAS_DECLARED_A_CLAN_WAR)
                .text(clan.getName())
                .build());
    }

    /** Ends it on both sides, also when both have declared it, and both are stored without it in one commit. */
    public static void end(Clan clan, Clan enemy) {
        WorldPartition.assertOwner();
        WorldPartition.writeBehind().move(() -> {
            clan.deleteEnemyClan(enemy);
            enemy.deleteAttackerClan(clan);
            enemy.deleteEnemyClan(clan);
            clan.deleteAttackerClan(enemy);
            WorldPartition.writeBehind().join(clan.getPersistentId());
            WorldPartition.writeBehind().join(enemy.getPersistentId());
        });
        tellChanged(clan, enemy);
        clan.broadcastToOnlineMembers(MessageShown.builder(MessageKey.THE_WAR_AGAINST_S1_CLAN_HAS_BEEN_STOPPED)
                .text(enemy.getName())
                .build());
        enemy.broadcastToOnlineMembers(MessageShown.builder(MessageKey.THE_CLAN_S1_HAS_DECIDED_TO_STOP_THE_WAR)
                .text(clan.getName())
                .build());
    }

    private static void tellChanged(Clan clan, Clan enemy) {
        ClanWindows.tellChanged(clan);
        ClanWindows.tellChanged(enemy);
        final List<Player> members = new ArrayList<>(clan.getOnlineMembers(0));
        members.addAll(enemy.getOnlineMembers(0));
        RelationUpdates.changedFor(members);
    }
}
