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
package app.l2nx.highfive.scripts.ai.areas.Gracia.vehicles.ClanAirships;

import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam.ItemTemplate;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.areas.Gracia.vehicles.AirshipBoarding;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.AirshipDock;
import app.l2nx.highfive.vehicle.AirshipDock.Destination;
import app.l2nx.highfive.vehicle.Helms;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * @author DS
 */
@RequiredArgsConstructor
public final class ClanAirships implements Script {
    private static final int LICENSE = 13559;
    private static final int STARSTONE = 13277;
    private static final int STARSTONES_FOR_AN_AIRSHIP = 5;
    private static final int LOWEST_CLAN_LEVEL = 5;

    private static final int KEUCEREUS_NORTH = 32606;
    private static final int KEUCEREUS_SOUTH = 32517;
    private static final int SEED_OF_DESTRUCTION = 32605;
    private static final int SEED_OF_INFINITY = 32604;

    private static final int KEUCEREUS_MAP = 100;
    private static final int SEED_OF_INFINITY_MAP = 101;
    private static final int SEED_OF_DESTRUCTION_MAP = 102;

    private static final Location OVER_KEUCEREUS = new Location(-186373, 234000, 2500);
    private static final Location EAST_OF_KEUCEREUS = new Location(-195357, 233430, 2500);
    private static final Location OFF_THE_SEED_OF_INFINITY = new Location(-206692, 220997, 3000);
    private static final Location OFF_THE_SEED_OF_DESTRUCTION = new Location(-235693, 248843, 5100);

    private static final List<Destination> FROM_KEUCEREUS = List.of(
            new Destination(OVER_KEUCEREUS, 0),
            new Destination(OFF_THE_SEED_OF_INFINITY, 50),
            new Destination(OFF_THE_SEED_OF_DESTRUCTION, 100));

    /** By the controller who stands there. */
    static final Map<Integer, AirshipDock> DOCKS = Map.of(
            KEUCEREUS_NORTH,
            AirshipDock.builder()
                    .zoneId(50602)
                    .mapId(KEUCEREUS_MAP)
                    .summonedAt(new Location(-184145, 242373, 3000))
                    .arrival(List.of(point(-183218, 239494, 2500), point(-183218, 239494, 1336)))
                    .departure(List.of(point(-183218, 239494, 1700), point(-181974, 235358, 1700)))
                    .ashore(new Location(-183900, 239384, 1320))
                    .landing(Movie.LAND_KSERTH_B)
                    .destinations(FROM_KEUCEREUS)
                    .build(),
            KEUCEREUS_SOUTH,
            AirshipDock.builder()
                    .zoneId(50603)
                    .mapId(KEUCEREUS_MAP)
                    .summonedAt(new Location(-184527, 243611, 3000))
                    .arrival(List.of(
                            new VehiclePathPoint(-185312, 246544, 2500), new VehiclePathPoint(-185312, 246544, 1336)))
                    .departure(List.of(point(-185312, 246544, 1700), point(-186900, 251699, 1700)))
                    .ashore(new Location(-186148, 246296, 1360))
                    .landing(Movie.LAND_KSERTH_A)
                    .destinations(FROM_KEUCEREUS)
                    .build(),
            SEED_OF_DESTRUCTION,
            AirshipDock.builder()
                    .zoneId(50601)
                    .mapId(SEED_OF_DESTRUCTION_MAP)
                    .summonedAt(new Location(-247702, 253631, 4359))
                    .arrival(List.of(point(-246445, 252331, 4359)))
                    .departure(List.of(point(-245245, 251040, 4359)))
                    .ashore(new Location(-247746, 251079, 4328))
                    .landing(Movie.LAND_DISTRUCTION_A)
                    .destinations(List.of(
                            new Destination(OFF_THE_SEED_OF_DESTRUCTION, 0), new Destination(EAST_OF_KEUCEREUS, 100)))
                    .build(),
            SEED_OF_INFINITY,
            AirshipDock.builder()
                    .zoneId(50600)
                    .mapId(SEED_OF_INFINITY_MAP)
                    .summonedAt(new Location(-212719, 213348, 5000))
                    .arrival(List.of(point(-214422, 211396, 5000), point(-214422, 211396, 4422)))
                    .departure(List.of(point(-214422, 211396, 5000), point(-215877, 209709, 5000)))
                    .ashore(new Location(-213401, 210401, 4408))
                    .landing(Movie.LAND_UNDEAD_A)
                    .destinations(List.of(
                            new Destination(OFF_THE_SEED_OF_INFINITY, 0), new Destination(EAST_OF_KEUCEREUS, 50)))
                    .build());

    private final AirShipManager airships;
    private final Speech speech;
    private final Messages messages;

    private static VehiclePathPoint point(int x, int y, int z) {
        return new VehiclePathPoint(x, y, z, 280, 2000);
    }

    @Override
    public void register(ScriptRegistration on) {
        DOCKS.forEach((controller, dock) -> {
            airships.openDock(dock);
            on.npc(controller)
                    .firstTalk(controller + ".htm")
                    .link("summon", click -> summon(click, dock))
                    .link("board", click -> board(click.player(), dock));
        });
        on.npc(KEUCEREUS_NORTH, KEUCEREUS_SOUTH).link("register", this::buyLicense);
    }

    private void summon(Click click, AirshipDock dock) {
        final Player player = click.player();
        final Vehicle lying = airships.lyingIn(dock);
        if (lying != null) {
            if (Helms.isOwner(lying, player)) {
                player.tell(MessageKey.THE_CLAN_OWNED_AIRSHIP_ALREADY_EXISTS);
            }
        } else if (!airships.isFree(dock)) {
            player.tell(MessageKey.ANOTHER_AIRSHIP_HAS_ALREADY_BEEN_SUMMONED_PLEASE_TRY_AGAIN_LATER);
        } else if (!player.hasAccess(ClanAccess.ACCESS_AIRSHIP)) {
            player.tell(MessageKey.AIRSHIP_SUMMON_LICENSE_REGISTRATION_CAN_ONLY_BE_DONE_BY_THE_CLAN_LEADER);
        } else if (!airships.hasAirShipLicense(player.getClanId())) {
            player.tell(
                    MessageKey
                            .AN_AIRSHIP_CANNOT_BE_SUMMONED_BECAUSE_EITHER_YOU_HAVE_NOT_REGISTERED_YOUR_AIRSHIP_LICENSE_OR_THE_AIRSHIP_HAS_NOT_YET_BEEN_SUMMONED);
        } else if (airships.hasAirShip(player.getClanId())) {
            player.tell(MessageKey.YOUR_CLAN_S_AIRSHIP_IS_ALREADY_BEING_USED_BY_ANOTHER_CLAN_MEMBER);
        } else if (!airships.paySummon(player, item(STARSTONE, STARSTONES_FOR_AN_AIRSHIP), click.npc())) {
            tellOfTooFewStarstones(player);
        } else {
            airships.summon(dock, player.getClanId());
            speech.shout(
                    click.npc(), NpcStringId.THE_AIRSHIP_HAS_BEEN_SUMMONED_IT_WILL_AUTOMATICALLY_DEPART_IN_5_MINUTES);
        }
    }

    private void board(Player player, AirshipDock dock) {
        AirshipBoarding.refusal(player).ifPresentOrElse(player::tell, () -> {
            final Vehicle lying = airships.lyingIn(dock);
            if (lying != null) {
                Passengers.board(lying, player);
            }
        });
    }

    private void buyLicense(Click click) {
        final Player player = click.player();
        if ((player.getClan() == null) || (player.getClan().getLevel() < LOWEST_CLAN_LEVEL)) {
            player.tell(MessageKey.IN_ORDER_TO_ACQUIRE_AN_AIRSHIP_THE_CLAN_S_LEVEL_MUST_BE_LEVEL_5_OR_HIGHER);
        } else if (!player.isClanLeader()) {
            player.tell(MessageKey.AIRSHIP_SUMMON_LICENSE_REGISTRATION_CAN_ONLY_BE_DONE_BY_THE_CLAN_LEADER);
        } else if (airships.hasAirShipLicense(player.getClanId())) {
            player.tell(MessageKey.THE_AIRSHIP_SUMMON_LICENSE_HAS_ALREADY_BEEN_ACQUIRED);
        } else if (!airships.buyLicense(player, item(LICENSE, 1), click.npc())) {
            tellOfTooFewStarstones(player);
        } else {
            player.tell(MessageKey.THE_AIRSHIP_SUMMON_LICENSE_HAS_BEEN_ENTERED_YOUR_CLAN_CAN_NOW_SUMMON_THE_AIRSHIP);
        }
    }

    private void tellOfTooFewStarstones(Player player) {
        messages.show(
                player,
                MessageKey.AN_AIRSHIP_CANNOT_BE_SUMMONED_BECAUSE_YOU_DON_T_HAVE_ENOUGH_S1,
                new ItemTemplate(STARSTONE));
    }
}
