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
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallBattle;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.scripts.conquerablehalls.FlagRegistrations.Entrant;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;

/**
 * The fight of one war of the flags. The challengers fight each other first, the last of them meets the owner. In a hall
 * without an owner the last one gets it.
 *
 * @author LordWinter
 */
@RequiredArgsConstructor
final class FlagBattle implements HallBattle {
    private static final Duration BETWEEN_THE_PHASES = Duration.ofMinutes(5);

    private final ClanHallSiege<FlagBattle> siege;
    private final SiegableHall hall;
    private final FlagWarHall war;
    private final FlagRegistrations registrations;
    private final Spawns spawns;
    private final TimerScope timers;

    /** Of the clans that are not out, by their handle. */
    private final Map<Integer, Camp> camps = new LinkedHashMap<>();

    private boolean firstPhase;

    private static final class Camp {
        private final Entrant entrant;
        private Npc flag;
        private Npc warrior;

        private Camp(Entrant entrant) {
            this.entrant = entrant;
        }
    }

    @Override
    public void begins() {
        registrations.entrants().forEach((clanId, entrant) -> camps.put(clanId, new Camp(entrant)));
        firstPhase = camps.size() > (ownerTakesPart() ? 2 : 1);
        takeTheField();
    }

    /** The owner waits for the last of the challengers. */
    boolean isTheOwnerWaiting() {
        return firstPhase;
    }

    private void takeTheField() {
        camps.forEach((clanId, camp) -> {
            if (firstPhase && isOwner(camp)) {
                return;
            }
            camp.flag = spawns.spawn(camp.entrant.flag, placeOf(camp));
            camp.warrior =
                    spawns.spawn(camp.entrant.warrior == 0 ? war.firstWarrior() : camp.entrant.warrior, placeOf(camp));
            ((Defender) camp.warrior).serve(servedBy(clanId, camp));
        });
    }

    /** By its flag: a game master can take the hall from it before the war. */
    private boolean isOwner(Camp camp) {
        return camp.entrant.flag == war.flagOfTheOwner();
    }

    private boolean ownerTakesPart() {
        return camps.values().stream().anyMatch(this::isOwner);
    }

    private Location placeOf(Camp camp) {
        if (isOwner(camp)) {
            return war.placeOfTheOwner();
        }
        return firstPhase
                ? war.placesOfTheChallengers().get(camp.entrant.flag - war.firstFlag())
                : war.placeOfTheLast();
    }

    /** The whole clan of the owner, whose members do not register, and of a challenger those who have. */
    private Collection<Integer> servedBy(int clanId, Camp camp) {
        if (!isOwner(camp)) {
            return camp.entrant.members;
        }
        final List<Integer> clan = new ArrayList<>();
        for (ClanMember member : ClanTable.getInstance().getClan(clanId).getMembers()) {
            clan.add(member.getObjectId());
        }
        return clan;
    }

    /** By the warrior itself: two clans may have chosen the same kind. */
    void fell(Npc warrior) {
        camps.entrySet().stream()
                .filter(camp -> camp.getValue().warrior == warrior)
                .findFirst()
                .ifPresent(camp -> {
                    registrations.defeat(camp.getKey());
                    left(camp.getKey());
                });
    }

    /** A clan is out: the last one wins, and the last challenger meets the owner. */
    @Override
    public void left(int clanId) {
        final Camp camp = camps.remove(clanId);
        if (camp == null) {
            return;
        }
        sendAway(clanId, camp);
        if (camps.size() == 1) {
            siege.wonBy(
                    ClanTable.getInstance().getClan(camps.keySet().iterator().next()));
        } else if (firstPhase && (camps.size() == 2) && ownerTakesPart()) {
            letTheLastTwoMeet();
        }
    }

    private void letTheLastTwoMeet() {
        firstPhase = false;
        hall.updateSiegeZone(false);
        openGates(true);
        camps.values().forEach(this::clear);
        timers.after(BETWEEN_THE_PHASES, () -> {
            openGates(false);
            takeTheField();
            hall.updateSiegeZone(true);
        });
    }

    private void openGates(boolean open) {
        war.innerDoors().forEach(gate -> hall.openCloseDoor(gate, open));
    }

    @Override
    public void ends() {
        timers.cancelAll();
        camps.forEach((clanId, camp) -> {
            if (clanId == hall.getOwnerId()) {
                clear(camp);
            } else {
                sendAway(clanId, camp);
            }
        });
        camps.clear();
    }

    private void clear(Camp camp) {
        if (camp.flag != null) {
            spawns.despawn(camp.flag);
            spawns.despawn(camp.warrior);
            camp.flag = null;
            camp.warrior = null;
        }
    }

    /** Its flag, its warrior, and those of its members who are here. */
    private void sendAway(int clanId, Camp camp) {
        clear(camp);
        final List<Player> members = servedBy(clanId, camp).stream()
                .map(World::getPlayer)
                .filter(Objects::nonNull)
                .toList();
        Parting.sendAway(
                members, hall.getSiegeZone()::isInsideZone, player -> player.teleToLocation(TeleportWhereType.TOWN));
        // That passes over those who are still loading, and nobody would come back for them.
        members.stream()
                .filter(player -> player.isTeleporting() && hall.getSiegeZone().isInsideZone(player))
                .forEach(player ->
                        MassWork.run(Kind.CROWD, player, () -> player.teleToLocation(TeleportWhereType.TOWN)));
    }

    /** One whose clan is out has no camp any more. */
    @Override
    public Location placeOf(Player player) {
        final Camp camp = camps.get(player.getClanId());
        if (camp == null) {
            return null;
        }
        return isOwner(camp)
                ? hall.getZone().getSpawns().getFirst()
                : hall.getZone().getChallengerSpawns().get(camp.entrant.flag - war.firstFlag());
    }
}
