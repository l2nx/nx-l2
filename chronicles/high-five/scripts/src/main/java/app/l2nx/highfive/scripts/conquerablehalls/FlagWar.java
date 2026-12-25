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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.Gathering;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSiegeKind;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.mechanics.siege.clanhalls.OwnerInSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.conquerablehalls.FlagRegistrations.Entrant;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The siege of a clan hall in which every clan has a flag and a warrior beside it, and is out when its warrior dies. Two
 * halls are fought for in this way.
 *
 * @author LordWinter
 */
@Component
@RequiredArgsConstructor
public class FlagWar {
    private static final int FEE = 200_000;
    private static final Duration GATHERING = Duration.ofMinutes(5);

    /** Two times to gather, the war of the challengers and that with the owner. */
    private static final Duration LEAST_TIME_TO_GO_ON = Duration.ofMinutes(20);

    private final HallSieges sieges;
    private final Spawns spawns;
    private final Movements movements;
    private final Timers timers;

    public void register(ScriptRegistration on, FlagWarHall places) {
        new War(places).register(on);
    }

    /** Of one hall. */
    private final class War {
        private final FlagWarHall war;
        private final SiegableHall hall;
        private final FlagRegistrations registrations;
        private final ClanHallSiege<FlagBattle> siege;

        private War(FlagWarHall war) {
            this.war = war;
            hall = sieges.hall(war.hallId());
            registrations = new FlagRegistrations(hall, war);
            siege = sieges.of(
                    war.hallId(),
                    HallSiegeKind.builder()
                            .owner(OwnerInSiege.KEEPS_THE_HALL)
                            .leastClans(2)
                            .leastTimeToGoOn(LEAST_TIME_TO_GO_ON)
                            .readyAfterRestart(Duration.ZERO)
                            .gatesCanBeAttacked(false)
                            .gathering(new Gathering(GATHERING, this::gather, () -> openGates(false)))
                            .build(),
                    registrations,
                    this::newBattle);
        }

        private void register(ScriptRegistration on) {
            final NpcHooks messenger = on.npc(war.messenger())
                    .firstTalk(this::welcome)
                    .link("Register wFee", click -> register(click, false))
                    .link("Register wQuest", click -> register(click, true))
                    .link("RegisterMember", this::registerMember)
                    .link("View", this::showWarrior)
                    .link("Attackers", this::showChallengers)
                    .link("CheckQuest", this::examine)
                    .pages(page("21"));
            for (int i = 0; i < FlagRegistrations.MOST_CHALLENGERS; i++) {
                final int warrior = war.firstWarrior() + i;
                messenger
                        .pages(page(16 + i + "b"))
                        .link("Select_NPC " + warrior, click -> chooseWarrior(click, warrior));
            }
            on.npc(IntStream.rangeClosed(0, FlagRegistrations.MOST_CHALLENGERS)
                            .map(camp -> war.firstTeleporter() + camp)
                            .toArray())
                    .firstTalk(this::leaveTheCamp);
            on.npc(IntStream.range(0, FlagRegistrations.MOST_CHALLENGERS)
                            .map(kind -> war.firstWarrior() + kind)
                            .toArray())
                    .spawn(warrior -> movements.moveTo(warrior, war.center()))
                    .kill(kill -> siege.battle().ifPresent(battle -> battle.fell(kill.npc())));
            on.whenLoaded(siege::load);
        }

        private FlagBattle newBattle() {
            return new FlagBattle(siege, hall, war, registrations, spawns, timers.with(Lives.begin()));
        }

        private void gather() {
            openGates(true);
            final Clan owner = ClanTable.getInstance().getClan(hall.getOwnerId());
            if (owner != null) {
                final Location inside = hall.getZone().getSpawns().getFirst();
                // Also those who are still loading: nobody would come back for them.
                owner.getOnlineMembers(0)
                        .forEach(member -> MassWork.run(Kind.CROWD, member, () -> {
                            if (member.getClan() == owner) {
                                member.teleToLocation(inside, false);
                            }
                        }));
            }
        }

        private void openGates(boolean open) {
            war.outerDoors().forEach(gate -> hall.openCloseDoor(gate, open));
        }

        private void welcome(Talk talk) {
            if (siege.checkIsAttacker(talk.player().getClan())) {
                talk.open(page("01"));
                return;
            }
            final Clan owner = ClanTable.getInstance().getClan(hall.getOwnerId());
            talk.open(page("00"), Map.of("clanName", owner == null ? "no owner" : owner.getName()));
        }

        private void register(Click click, boolean withCertificate) {
            final Player player = click.player();
            final Clan clan = player.getClan();
            if (!hall.isRegistering()) {
                if (hall.isInSiege()) {
                    click.open(page("02"));
                } else {
                    showDateOfTheNextSiege(click);
                }
            } else if ((clan == null) || !player.isClanLeader()) {
                click.open(page("03"));
            } else if (clan.getDissolvingExpiryTime() > ClockBridge.wallMillis()) {
                player.tell(
                        MessageKey
                                .YOUR_CLAN_MAY_NOT_REGISTER_TO_PARTICIPATE_IN_A_SIEGE_WHILE_UNDER_A_GRACE_PERIOD_OF_THE_CLAN_S_DISSOLUTION);
            } else if (hall.getOwnerId() == clan.getId()) {
                click.open(page("06"));
            } else if (siege.checkIsAttacker(clan)) {
                click.open(page("05"));
            } else if (clan.getLevel() < GameSettings.CLAN_HALL_SIEGE.get().minClanLevel()) {
                click.open(page("23"));
            } else if (ownsAResidence(clan)) {
                click.open(page("25"));
            } else if (siege.getAttackerCount() >= FlagRegistrations.MOST_CHALLENGERS) {
                click.open(page("04"));
            } else if (siege.joinFor(clan, () -> pay(player, withCertificate))) {
                click.open(page(String.valueOf(16 + registrations.entrant(clan.getId()).flag - war.firstFlag())));
            } else {
                click.open(page(withCertificate ? "07" : "08"));
            }
        }

        private boolean pay(Player leader, boolean withCertificate) {
            return withCertificate
                    ? Items.charge(ItemProcessType.QUEST, leader, war.certificate(), 1, leader)
                    : Items.charge(ItemProcessType.FEE, leader, Inventory.ADENA_ID, FEE, leader);
        }

        private void registerMember(Click click) {
            final Player player = click.player();
            final Entrant entrant = entrantOf(player);
            if (player.getClan() == null) {
                click.open(page("10"));
            } else if (!hall.isRegistering()) {
                click.open(page("02"));
            } else if (entrant == null) {
                click.open(page("03"));
            } else if (!entrant.members.contains(player.getObjectId())
                    && (entrant.members.size() >= FlagRegistrations.MOST_MEMBERS)) {
                click.open(page("12"));
            } else {
                entrant.members.add(player.getObjectId());
                click.open(page(entrant.warrior == 0 ? "11" : "13"));
            }
        }

        private void chooseWarrior(Click click, int warrior) {
            final Entrant entrant = entrantOf(click.player());
            if ((click.player().getClan() == null) || !click.player().isClanLeader()) {
                click.open(page("09"));
            } else if (entrant == null) {
                click.open(page("10"));
            } else {
                entrant.warrior = warrior;
                click.open(pageOf(warrior));
            }
        }

        private void showWarrior(Click click) {
            final Entrant entrant = entrantOf(click.player());
            if (click.player().getClan() == null) {
                click.open(page("10"));
            } else if (entrant == null) {
                click.open(page("03"));
            } else {
                click.open(entrant.warrior == 0 ? page("11") : pageOf(entrant.warrior));
            }
        }

        /** @return {@code null} without a clan, or for one that has not registered */
        private Entrant entrantOf(Player player) {
            return player.getClan() == null
                    ? null
                    : registrations.entrant(player.getClan().getId());
        }

        private void showChallengers(Click click) {
            if (hall.isRegistering()) {
                showDateOfTheNextSiege(click);
                return;
            }
            final Map<String, String> values = new HashMap<>();
            final List<Integer> clanIds = List.copyOf(registrations.entrants().keySet());
            for (int i = 0; i < FlagRegistrations.MOST_CHALLENGERS; i++) {
                final Clan clan = i < clanIds.size() ? ClanTable.getInstance().getClan(clanIds.get(i)) : null;
                values.put("clan" + (i + 1), clan == null ? "Empty pos." : clan.getName());
                values.put(
                        "clanMem" + (i + 1),
                        clan == null
                                ? "0"
                                : String.valueOf(registrations
                                        .entrant(clan.getId())
                                        .members
                                        .size()));
            }
            click.open(page("14"), values);
        }

        /** Whether the clan may have the certificate that registers instead of the fee. */
        private void examine(Click click) {
            final Player player = click.player();
            final Clan clan = player.getClan();
            if ((clan == null)
                    || (clan.getLevel() < GameSettings.CLAN_HALL_SIEGE.get().minClanLevel())) {
                click.open(page("23"));
            } else if (!player.isClanLeader()) {
                click.open(page("24"));
            } else if (ownsAResidence(clan)) {
                click.open(page("25"));
            } else if (!hall.isWaitingBattle()) {
                showDateOfTheNextSiege(click);
            } else if (player.getInventory().getItemByItemId(war.certificate()) != null) {
                click.open(page("26"));
            } else {
                click.open(page(
                        player.getInventory().getInventoryItemCount(war.proof(), -1) >= war.proofsNeeded()
                                ? "22a"
                                : "22"));
            }
        }

        private void showDateOfTheNextSiege(Click click) {
            click.open(
                    page("15"),
                    Map.of("nextSiege", hall.getSiegeDate().getTime().toString()));
        }

        /** The owner stays in its camp until the last of the challengers comes. */
        private void leaveTheCamp(Talk talk) {
            final int camp = talk.npc().getId() - war.firstTeleporter();
            if ((camp == 0) && siege.battle().map(FlagBattle::isTheOwnerWaiting).orElse(false)) {
                talk.open(war.firstTeleporter() + "-00.htm");
                return;
            }
            hall.openTeleport(camp);
            talk.open(war.firstTeleporter() + "-01.htm");
        }

        private String page(String number) {
            return war.messenger() + "-" + number + ".htm";
        }

        private String pageOf(int warrior) {
            return page(16 + warrior - war.firstWarrior() + "a");
        }
    }

    private static boolean ownsAResidence(Clan clan) {
        return (clan.getHideoutId() > 0) || (clan.getFortId() > 0) || (clan.getCastleId() > 0);
    }
}
