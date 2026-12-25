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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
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
        final long truceEndsAt = ClockBridge.wallMillis()
                + GameSettings.CLAN.get().warAgainAfter().toMillis();
        WorldPartition.writeBehind().move(() -> {
            clan.endWarWith(enemy, truceEndsAt);
            enemy.deleteAttackerClan(clan);
            enemy.endWarWith(clan, truceEndsAt);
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

    /** Whichever of the two had declared the war that is over. */
    public static boolean isTruceBetween(Clan clan, Clan enemy) {
        WorldPartition.assertOwner();
        return clan.hasTruceWith(enemy) || enemy.hasTruceWith(clan);
    }

    private static void tellChanged(Clan clan, Clan enemy) {
        ClanWindows.tellChanged(clan);
        ClanWindows.tellChanged(enemy);
        final List<Player> members = new ArrayList<>(clan.getOnlineMembers(0));
        members.addAll(enemy.getOnlineMembers(0));
        RelationUpdates.changedFor(members);
    }
}
