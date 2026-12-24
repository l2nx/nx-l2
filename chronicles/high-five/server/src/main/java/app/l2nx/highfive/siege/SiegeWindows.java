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
package app.l2nx.highfive.siege;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSpawnHolder;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.siege.view.FortressSiegeShown;
import app.l2nx.highfive.siege.view.SiegeAttackersShown;
import app.l2nx.highfive.siege.view.SiegeClanView;
import app.l2nx.highfive.siege.view.SiegeDefendersShown;
import app.l2nx.highfive.siege.view.SiegeShown;
import java.time.Instant;
import java.util.Calendar;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/** What the windows of a siege show. */
public final class SiegeWindows {
    /** A fortress with so many has a control room too. */
    private static final int COMMANDERS_OF_A_BIG_FORTRESS = 4;

    private SiegeWindows() {}

    public static SiegeShown of(Castle castle, Player viewer) {
        final boolean lord = leads(viewer, castle.getOwnerId());
        final boolean chooses = lord && !castle.isTimeRegistrationOver();
        return SiegeShown.builder()
                .residenceId(castle.getResidenceId())
                .lord(lord)
                .owner(clan(castle.getOwnerId()))
                .now(ClockBridge.wallClock().instant())
                .date(chooses ? null : castle.getSiegeDate().toInstant())
                .choices(chooses ? choices(castle) : List.of())
                .build();
    }

    public static SiegeShown of(SiegableHall hall, Player viewer) {
        return SiegeShown.builder()
                .residenceId(hall.getId())
                .lord(leads(viewer, hall.getOwnerId()))
                .owner(clan(hall.getOwnerId()))
                .now(ClockBridge.wallClock().instant())
                .date(Instant.ofEpochMilli(hall.getNextSiegeTime()))
                .choices(List.of())
                .build();
    }

    public static SiegeAttackersShown attackers(int residenceId, Collection<SiegeClan> clans) {
        return new SiegeAttackersShown(
                residenceId,
                clans.stream()
                        .map(clan -> clan(clan.getClanId()))
                        .filter(Objects::nonNull)
                        .toList());
    }

    public static SiegeDefendersShown defenders(Castle castle) {
        final Siege siege = castle.getSiege();
        return new SiegeDefendersShown(
                castle.getResidenceId(),
                Stream.concat(siege.getDefenderClans().stream(), siege.getDefenderWaitingClans().stream())
                        .map(SiegeWindows::defender)
                        .filter(Objects::nonNull)
                        .toList());
    }

    public static FortressSiegeShown of(Fort fortress) {
        final List<FortSpawnHolder> commanders =
                FortSiegeManager.getInstance().getCommanderSpawnList(fortress.getResidenceId());
        return new FortressSiegeShown(
                fortress.getResidenceId(),
                fortress.getFortSize(),
                ((commanders == null) || commanders.isEmpty())
                        ? null
                        : (barracks(commanders.size()) - fortress.getSiege().getCommanderCount()));
    }

    // TODO: the server has no control room; it is shown as taken from the beginning.
    private static int barracks(int commanders) {
        return commanders == COMMANDERS_OF_A_BIG_FORTRESS ? (commanders + 1) : commanders;
    }

    /** The times of the day of the siege that the lord may choose. */
    public static List<Instant> choices(Castle castle) {
        final Calendar time = ClockBridge.calendar();
        time.setTimeInMillis(castle.getSiegeDate().getTimeInMillis());
        time.set(Calendar.MINUTE, 0);
        time.set(Calendar.SECOND, 0);
        time.set(Calendar.MILLISECOND, 0);
        return FeatureConfig.SIEGE_HOUR_LIST.stream()
                .map(hour -> {
                    time.set(Calendar.HOUR_OF_DAY, hour);
                    return time.toInstant();
                })
                .toList();
    }

    private static boolean leads(Player viewer, int ownerId) {
        return (ownerId == viewer.getClanId()) && viewer.isClanLeader();
    }

    private static SiegeDefendersShown.Defender defender(SiegeClan clan) {
        final SiegeClanView view = clan(clan.getClanId());
        return view == null ? null : new SiegeDefendersShown.Defender(view, clan.getType());
    }

    /** @return {@code null} for no clan and for one that is dissolved */
    private static SiegeClanView clan(int clanId) {
        final Clan clan = ClanTable.getInstance().getClan(clanId);
        return clan == null ? null : SiegeClanView.of(clan);
    }
}
