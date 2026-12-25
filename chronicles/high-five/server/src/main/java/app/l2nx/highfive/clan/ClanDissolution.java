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
import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.siege.FortSiegeManager;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vitality.Nevit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOffExecution;

/** Dissolves clans: at the wish of their leader after some days, or at once for a game master. */
@Component
@SingleWriter
public class ClanDissolution {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static ClanDissolution instance;

    private final Set<Integer> underWay = new HashSet<>();

    private final ClanRepository clanRepository;
    private final BackgroundQueries queries;

    public ClanDissolution(ClanRepository clanRepository, BackgroundQueries queries) {
        this.clanRepository = clanRepository;
        this.queries = queries;
        instance = this;
    }

    /** For callers that are no beans. */
    public static ClanDissolution getInstance() {
        WorldPartition.assertOwner();
        return instance;
    }

    /** The leader may take it back until the time is over. */
    public void request(Player player) {
        WorldPartition.assertOwner();
        final MessageKey refusal = refusal(player);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        final Clan clan = player.getClan();
        final ClanSettings settings = GameSettings.CLAN.get();
        final long now = ClockBridge.wallMillis();
        clan.setDissolvingExpiryTime(now + settings.dissolvedAfter().toMillis());
        clan.banDissolutionUntil(now + settings.dissolutionAgainAfter().toMillis());
        // The clan leader should take the XP penalty of a full death.
        if (!Nevit.isBlessed(player)) {
            LostExp.take(player, null, false);
        }
        schedule(clan);
    }

    private static MessageKey refusal(Player player) {
        if (!player.isClanLeader()) {
            return MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT;
        }
        final Clan clan = player.getClan();
        if (clan.getAllyId() != 0) {
            return MessageKey.YOU_CANNOT_DISPERSE_THE_CLANS_IN_YOUR_ALLIANCE;
        }
        if (clan.isAtWar()) {
            return MessageKey.YOU_CANNOT_DISSOLVE_A_CLAN_WHILE_ENGAGED_IN_A_WAR;
        }
        if ((clan.getCastleId() != 0) || (clan.getHideoutId() != 0) || (clan.getFortId() != 0)) {
            return MessageKey.YOU_CANNOT_DISSOLVE_A_CLAN_WHILE_OWNING_A_CLAN_HALL_OR_CASTLE;
        }
        if (isInASiege(clan) || player.isInsideZone(ZoneId.SIEGE)) {
            return MessageKey.YOU_CANNOT_DISSOLVE_A_CLAN_DURING_A_SIEGE_OR_WHILE_PROTECTING_A_CASTLE;
        }
        if (clan.getDissolvingExpiryTime() != 0) {
            return MessageKey.YOU_HAVE_ALREADY_REQUESTED_THE_DISSOLUTION_OF_YOUR_CLAN;
        }
        return clan.isBannedFromDissolution()
                ? MessageKey
                        .YOU_CANNOT_APPLY_FOR_DISSOLUTION_AGAIN_WITHIN_SEVEN_DAYS_AFTER_A_PREVIOUS_APPLICATION_FOR_DISSOLUTION
                : null;
    }

    private static boolean isInASiege(Clan clan) {
        return CastleManager.getInstance().getCastles().stream()
                        .anyMatch(castle -> SiegeManager.getInstance().checkIsRegistered(clan, castle.getResidenceId()))
                || FortManager.getInstance().getForts().stream()
                        .anyMatch(
                                fort -> FortSiegeManager.getInstance().checkIsRegistered(clan, fort.getResidenceId()));
    }

    public void takeBack(Player player) {
        WorldPartition.assertOwner();
        if (!player.isClanLeader()) {
            player.tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            return;
        }
        final Clan clan = player.getClan();
        // Too late: it is being dissolved.
        if (clan.getDissolvingExpiryTime() > ClockBridge.wallMillis()) {
            clan.setDissolvingExpiryTime(0);
        }
    }

    /** A clan whose time ran out while the server was down goes with the first pass after the start. */
    public void schedule(Clan clan) {
        WorldPartition.assertOwner();
        final long wait = clan.getDissolvingExpiryTime() - ClockBridge.wallMillis();
        WorldPartition.loop().schedule(() -> dissolveIfDue(clan), Math.max(wait, 0), TimeUnit.MILLISECONDS);
    }

    private void dissolveIfDue(Clan clan) {
        if (clan.getDissolvingExpiryTime() == 0) {
            return;
        }
        // Taken back and asked for again meanwhile.
        if (clan.getDissolvingExpiryTime() > ClockBridge.wallMillis()) {
            schedule(clan);
            return;
        }
        dissolve(clan);
    }

    /**
     * The clan has no members any more in one moment, so nobody can begin anything in its name. What each of them loses with
     * it is a piece of the mass work of the world. After the last one the clan gives back what it owns, and its row goes. A
     * second call meanwhile does nothing.
     */
    public void dissolve(Clan clan) {
        WorldPartition.assertOwner();
        if ((ClanTable.getInstance().getClan(clan.getId()) != clan) || !underWay.add(clan.getId())) {
            return;
        }

        // Stored before the first member leaves: a server that dies in between goes on after its start.
        clan.setDissolvingExpiryTime(ClockBridge.wallMillis());
        whenSaved(clan, ScheduledRetry.pauses(), () -> removeMembers(clan));
    }

    private static void whenSaved(Clan clan, BackOffExecution pauses, Runnable next) {
        WorldPartition.writeBehind().save(clan.getPersistentId(), CommitMode.SYNCHRONOUS, outcome -> {
            if (outcome instanceof SaveOutcome.Committed) {
                next.run();
                return;
            }
            WorldPartition.loop()
                    .schedule(() -> whenSaved(clan, pauses, next), pauses.nextBackOff(), TimeUnit.MILLISECONDS);
        });
    }

    private void removeMembers(Clan clan) {
        clan.broadcastToOnlineMembers(MessageShown.of(MessageKey.CLAN_HAS_DISPERSED));
        final ClanHallAuction auction = ClanHallAuctionManager.getInstance().getAuction(clan.getAuctionBiddedAt());
        if (auction != null) {
            auction.cancelBid(clan.getId());
        }

        final List<ClanMember> members = List.copyOf(clan.getMembers());
        members.forEach(clan::forgetMember);
        members.forEach(member -> MassWork.run(Kind.CROWD, () -> clan.takeFrom(member, 0)));
        MassWork.run(Kind.CROWD, () -> dissolved(clan));
    }

    private void dissolved(Clan clan) {
        final int clanId = clan.getId();
        underWay.remove(clanId);
        // Only a game master dissolves a clan that leads an alliance.
        if (clan.getAllyId() == clanId) {
            Alliances.end(clan);
        }
        // One commit, and the row goes after it: nothing is left without its clan, and no hall sale refers to the row.
        WorldPartition.writeBehind().move(() -> {
            clan.getWarehouse().destroyAllItems(ItemProcessType.DESTROY, null, null);
            releaseResidences(clan);
            WorldPartition.writeBehind().join(clan.getPersistentId());
            // With the penalty for founding: no clan is left after this that would set it again.
            final Player leader = clan.getLeaderPlayer();
            if (leader != null) {
                WorldPartition.writeBehind().join(leader.getCharacterId());
            }
        });
        // After the release: releasing a castle mid-siege runs midVictory, which ends the siege on a lone attacker with
        // no defender, so the owner's entry must still be present.
        for (Siege siege : SiegeManager.getInstance().getSieges()) {
            siege.removeDissolvedClan(clanId);
        }

        for (FortSiege siege : FortSiegeManager.getInstance().getSieges()) {
            siege.removeAttacker(clan);
        }

        for (SiegableHall hall :
                CHSiegeManager.getInstance().getConquerableHalls().values()) {
            hall.removeAttacker(clan);
        }

        ClanTable.getInstance().remove(clan);
        AirShipManager.getInstance().releaseClan(clanId);
        // The war rows of the clan go with its row; the clans it fought forget the wars too.
        for (Clan other : ClanTable.getInstance().getClans()) {
            other.deleteAttackerClan(clanId);
            final boolean atWar = other.isAtWarWith(clanId);
            // A truce with it goes too: another clan may get its handle.
            other.deleteEnemyClan(clanId);
            if (atWar) {
                // Its window marks a clan at war.
                ClanWindows.tellChanged(other);
            }
        }

        whenSaved(clan, ScheduledRetry.pauses(), () -> deleteRow(clan));
    }

    /**
     * The clan leaves the write-behind once no save of it is in flight, and its row is deleted with its notice,
     * privileges, skills, sub-units and wars as a write of the clan: a save begun meanwhile would race the delete.
     */
    private void deleteRow(Clan clan) {
        final UUID id = clan.getPersistentId();
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        inFlight.whenIdle(id, () -> {
            WorldPartition.writeBehind().unregister(id);
            inFlight.tryBegin(id);
            queries.runUntilCommitted(
                    "Row of dissolved clan " + id,
                    () -> {
                        clanRepository.deleteById(id);
                        return id;
                    },
                    WorldPartition::offer,
                    deleted -> {
                        inFlight.end(id);
                        removeCrests(clan);
                        IdManager.getInstance().releaseId(clan.getId());
                    },
                    refusal -> inFlight.end(id));
        });
    }

    /** After the row that names them: a server that dies in between deletes at its start the crests nobody uses. */
    private static void removeCrests(Clan clan) {
        IntStream.of(clan.getCrestId(), clan.getCrestLargeId())
                .filter(crestId -> crestId != 0)
                .forEach(CrestTable.getInstance()::removeCrest);
    }

    /**
     * Frees every residence the clan owns, which has no members any more: from each of them the residence would take its
     * skills. Must run while the clan is still in the table, where the release looks up the owner.
     */
    private static void releaseResidences(Clan clan) {
        final Castle castle = CastleManager.getInstance().getCastleByOwner(clan);
        if (castle != null) {
            castle.removeOwner(clan);
            castle.setTaxPercent(0);
        }

        final Fort fort = FortManager.getInstance().getFortByOwner(clan);
        if (fort != null) {
            fort.removeOwner();
        }

        final AuctionableHall bought = ClanHallTable.getInstance().getClanHallByOwner(clan);
        if (bought != null) {
            ClanHallTable.getInstance().setFree(bought.getId());
            ClanHallAuctionManager.getInstance().initNPC(bought.getId());
        }

        CHSiegeManager.getInstance().getConquerableHalls().values().stream()
                .filter(won -> won.getOwnerId() == clan.getId())
                .forEach(ClanHall::free);
    }
}
