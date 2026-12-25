/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.BoatManager;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
import app.l2nx.highfive.vehicle.Voyages;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.springframework.test.util.ReflectionTestUtils;

/** Whole voyages of every ferry and airship, seen from the deck and from both piers. */
public final class VoyageScenes {
    private static final Duration EVERY = Duration.ofSeconds(20);
    private static final Duration BEFORE_BOARDING = Duration.ofSeconds(100);
    private static final Duration A_MOMENT = Duration.ofSeconds(1);
    private static final Duration A_MINUTE = Duration.ofMinutes(1);
    private static final Duration THREE_MINUTES_AND_MORE = Duration.ofSeconds(200);
    private static final Duration LONGEST_ROUND = Duration.ofHours(2);

    private static final int CLAN = 99;
    private static final Location SUMMONED_AT = new Location(-247702, 253631, 4359);
    private static final Location SEED_OF_DESTRUCTION = new Location(-247746, 251079, 4328);

    private static final String TAKE_THE_HELM = "56 43000000 00000000 00";
    private static final String LEAVE_THE_HELM = "56 44000000 00000000 00";
    private static final String OPEN_THE_MAP = "56 45000000 00000000 00";
    private static final String LEAVE_THE_SHIP = "56 46000000 00000000 00";

    private static final String TO_THE_VILLAGE = "7d 00000000";

    private VoyageScenes() {}

    public static Map<String, Consumer<RecordedFight>> all() {
        final Map<String, Consumer<RecordedFight>> scenes = new LinkedHashMap<>();
        final Location talking = new Location(-96622, 261660, -3610);
        final Location gludin = new Location(-95686, 150514, -3610);
        final Location giran = new Location(48950, 190613, -3610);
        final Location rune = new Location(34381, -37680, -3610);
        final Location primeval = new Location(10342, -27279, -3610);
        final Location innadril = new Location(111264, 226240, -3610);
        scenes.put(
                "ferry Talking Island Gludin",
                fight -> ferry(fight, "BoatTalkingGludin", talking, gludin, 1_074, 1_075));
        scenes.put(
                "ferry Giran Talking Island", fight -> ferry(fight, "BoatGiranTalking", giran, talking, 3_946, 3_945));
        scenes.put("ferry Gludin Rune", fight -> ferry(fight, "BoatGludinRune", gludin, rune, 7_905, 7_904));
        scenes.put("ferry Rune Primeval Isle", fight -> ferry(fight, "BoatRunePrimeval", rune, primeval, 8_925, 8_924));
        scenes.put("ferry around Innadril", fight -> ferry(fight, "BoatInnadrilTour", innadril, innadril, 0, 0));
        scenes.put("ferry waits for a busy dock", VoyageScenes::waitsForTheDock);
        scenes.put("ferry left in the middle of the sea", VoyageScenes::leavesTheGame);
        scenes.put("ferry with a dead passenger", VoyageScenes::dies);
        scenes.put("airship Gludio Gracia", VoyageScenes::airship);
        scenes.put("airship of a clan", VoyageScenes::airshipOfAClan);
        scenes.put("airship of a clan the server falls with", VoyageScenes::serverFalls);
        return scenes;
    }

    /** @param firstTicket what the ride costs, 0 for a free one */
    private static void ferry(
            RecordedFight fight, String script, Location from, Location to, int firstTicket, int secondTicket) {
        VoyageStage.sail(fight, voyages -> {
            final Quest[] route = new Quest[1];
            final Vehicle[] ship = new Vehicle[1];
            fight.act(() -> {
                route[0] = voyages.begin("vehicles." + script);
                ship[0] = voyages.shipOf(route[0], "boat");
                final Player rider = voyages.player("rider", PlayerClass.WARRIOR, beside(from, 200));
                for (int ticket : new int[] {firstTicket, secondTicket}) {
                    if (ticket != 0) {
                        fight.give(rider, ticket, 1);
                    }
                }
                voyages.player("stowaway", PlayerClass.MAGE, beside(from, 220));
                voyages.player("onlooker", PlayerClass.CLERIC, beside(from, 600));
                voyages.player("waiting", PlayerClass.ROGUE, beside(to, 700));
            });
            fight.record();
            voyages.play(ship[0], BEFORE_BOARDING, EVERY);
            board(fight, "rider");
            board(fight, "stowaway");
            fight.send("rider", "75 <ship> 40000000 20000000 14000000 64000000 00000000 14000000");
            fight.play(A_MOMENT);
            fight.send("rider", "76 <ship> 50000000 18000000 14000000 00400000");
            boolean seen = false;
            boolean under = false;
            for (long played = 0; played < LONGEST_ROUND.toMillis(); played += EVERY.toMillis()) {
                fight.play(EVERY);
                voyages.log(ship[0]);
                voyages.appear("stowaway");
                voyages.appear("rider");
                final boolean sails = is(fight, ship[0]::isMoving);
                if (sails && under && !seen) {
                    seen = true;
                    // Who comes up to a ship under way.
                    fight.act(() -> voyages.player("late", PlayerClass.WARRIOR, beside(ship[0].getLocation(), 500)));
                }
                under = sails;
                if (seen && ((int) VoyageStage.read(route[0].getClass(), route[0], "cycle") == 0)) {
                    return;
                }
            }
            throw new IllegalStateException("The ferry has not come home");
        });
    }

    /** Another ship lies there for longer than the delay is announced once. */
    private static void waitsForTheDock(RecordedFight fight) {
        final Location dock = new Location(34381, -37680, -3610);
        final Location beforeTheDock = new Location(36819, -35315, -3610);
        VoyageStage.sail(fight, voyages -> {
            final Vehicle[] ship = new Vehicle[1];
            final Vehicle[] other = new Vehicle[1];
            fight.act(() -> {
                ship[0] = voyages.shipOf(voyages.begin("vehicles.BoatRunePrimeval"), "boat");
                voyages.player("onlooker", PlayerClass.CLERIC, beside(dock, 600));
                other[0] = BoatManager.getInstance().getNewBoat(111264, 226240, -3610, 0);
                voyages.take(other[0]);
            });
            fight.playUntil(Duration.ofMinutes(10), ship[0]::isMoving);
            fight.act(() -> BoatManager.getInstance().holdDock(other[0], BoatManager.RUNE_HARBOR));
            fight.record();
            fight.playUntil(
                    Duration.ofMinutes(30),
                    () -> !ship[0].isMoving()
                            && (ship[0].getX() == beforeTheDock.getX())
                            && (ship[0].getY() == beforeTheDock.getY()));
            voyages.play(ship[0], THREE_MINUTES_AND_MORE, EVERY);
            fight.act(() -> BoatManager.getInstance().releaseDock(other[0]));
            voyages.play(ship[0], A_MINUTE, EVERY);
        });
    }

    /** At which of its points chance decides, and with it whatever the scenes before have woken. */
    private static boolean isWhereATownWakesThem(Player player) {
        final Object town = MapRegionData.getInstance().getMapRegion(player);
        @SuppressWarnings("unchecked")
        final List<Location> points = (List<Location>) ReflectionTestUtils.getField(town, "spawnLocs");
        return points.stream().anyMatch(point -> (point.getX() == player.getX()) && (point.getY() == player.getY()));
    }

    private static void leavesTheGame(RecordedFight fight) {
        final Location pier = new Location(111264, 226240, -3610);
        VoyageStage.sail(fight, voyages -> {
            final Vehicle[] ship = new Vehicle[1];
            fight.act(() -> {
                ship[0] = voyages.shipOf(voyages.begin("vehicles.BoatInnadrilTour"), "boat");
                voyages.player("rider", PlayerClass.WARRIOR, beside(pier, 200));
                voyages.player("quitter", PlayerClass.MAGE, beside(pier, 220));
            });
            fight.play(BEFORE_BOARDING);
            board(fight, "rider");
            board(fight, "quitter");
            fight.record();
            fight.playUntil(Duration.ofMinutes(10), ship[0]::isMoving);
            fight.play(A_MINUTE);
            voyages.log(ship[0]);
            fight.act(() -> {
                final Player quitter = fight.creature("quitter");
                quitter.deleteMe();
                fight.note("- quitter is found "
                        + (isWhereATownWakesThem(quitter) ? "in Heine" : "at " + quitter.getLocation()) + " next time");
            });
            fight.play(A_MOMENT);
            voyages.log(ship[0]);
        });
    }

    private static void dies(RecordedFight fight) {
        final Location pier = new Location(111264, 226240, -3610);
        VoyageStage.sail(fight, voyages -> {
            final Vehicle[] ship = new Vehicle[1];
            fight.act(() -> {
                ship[0] = voyages.shipOf(voyages.begin("vehicles.BoatInnadrilTour"), "boat");
                voyages.player("rider", PlayerClass.WARRIOR, beside(pier, 200));
                voyages.player("victim", PlayerClass.MAGE, beside(pier, 220));
            });
            fight.play(BEFORE_BOARDING);
            board(fight, "rider");
            board(fight, "victim");
            fight.record();
            fight.playUntil(Duration.ofMinutes(10), ship[0]::isMoving);
            fight.play(A_MINUTE);
            voyages.log(ship[0]);
            fight.act(() -> fight.<Player>creature("victim").doDie(null));
            fight.play(A_MINUTE);
            voyages.log(ship[0]);
            fight.act(() -> {
                final Player victim = fight.creature("victim");
                fight.note("- victim lies at %d %d %d".formatted(victim.getX(), victim.getY(), victim.getZ()));
            });
            fight.send("victim", TO_THE_VILLAGE);
            fight.play(A_MOMENT);
            voyages.appear("victim");
            fight.play(A_MINUTE);
            voyages.log(ship[0]);
        });
    }

    private static void airship(RecordedFight fight) {
        VoyageStage.sail(fight, voyages -> {
            final Quest[] route = new Quest[1];
            final Vehicle[] ship = new Vehicle[1];
            fight.act(() -> {
                route[0] = voyages.begin("ai.areas.Gracia.vehicles.AirShipGludioGracia.AirShipGludioGracia");
                ship[0] = voyages.shipOf(route[0], "ship");
                final Location gludio = new Location(-149378, 252552, 198);
                voyages.player("rider", PlayerClass.WARRIOR, beside(gludio, 200));
                voyages.player("onlooker", PlayerClass.CLERIC, beside(gludio, 600));
                voyages.player("waiting", PlayerClass.ROGUE, new Location(-186900, 244500, 2617));
            });
            fight.record();
            fight.act(() -> Passengers.board(ship[0], fight.creature("rider")));
            voyages.play(ship[0], A_MINUTE, EVERY);
            boolean gone = false;
            for (long played = 0; played < LONGEST_ROUND.toMillis(); played += EVERY.toMillis()) {
                fight.play(EVERY);
                voyages.log(ship[0]);
                voyages.appear("rider");
                final int cycle = (int) VoyageStage.read(route[0].getClass(), route[0], "cycle");
                gone |= cycle > 4;
                if (gone && (cycle == 1)) {
                    return;
                }
            }
            throw new IllegalStateException("The airship has not come home");
        });
    }

    /** A ship that teleports takes its passenger along; a passenger who is teleported away stays away. */
    public static void teleports(RecordedFight fight, VehicleKind kind) {
        VoyageStage.sail(fight, voyages -> {
            final Vehicle[] ship = new Vehicle[1];
            fight.act(() -> {
                final Location at = SUMMONED_AT;
                ship[0] = voyages.take(
                        kind == VehicleKind.BOAT
                                ? BoatManager.getInstance().getNewBoat(at.getX(), at.getY(), at.getZ(), 0)
                                : AirShipManager.getInstance().getNewAirShip(at.getX(), at.getY(), at.getZ(), 0));
                ship[0].setOnDeck(voyages.player("rider", PlayerClass.WARRIOR, at), new Location(0, 0, 0));
            });
            fight.act(() -> Voyages.follow(ship[0], new VehiclePathPoint(-186_373, 234_000, 2_500, 0, 0)));
            fight.play(A_MOMENT);
            voyages.appear("rider");
            fight.require("the ship is at its goal", () -> ship[0].getX() == -186_373);
            fight.require(
                    "with its passenger on board",
                    () -> ship[0].carries(fight.creature("rider")) && isNear(fight, ship[0]));

            // The bare one, which every other way to teleport ends in.
            fight.act(() -> {
                final Player rider = fight.creature("rider");
                rider.teleToLocation(
                        SEED_OF_DESTRUCTION.getX(),
                        SEED_OF_DESTRUCTION.getY(),
                        SEED_OF_DESTRUCTION.getZ(),
                        0,
                        rider.getInstanceId(),
                        0);
            });
            voyages.appear("rider");
            fight.play(A_MOMENT);
            fight.require("the passenger is off the ship", () -> !ship[0].carries(fight.creature("rider")));
            fight.require("and not fetched back", () -> !isNear(fight, ship[0]));
        });
    }

    private static boolean isNear(RecordedFight fight, Vehicle ship) {
        final Player rider = fight.creature("rider");
        return ship.isNear(rider.getX(), rider.getY(), rider.getZ());
    }

    private static void airshipOfAClan(RecordedFight fight) {
        try {
            VoyageStage.sail(fight, voyages -> voyageOfAClan(fight, voyages));
        } finally {
            fight.act(() -> AirShipManager.getInstance().releaseClan(CLAN));
        }
    }

    /** What is stored of a passenger in the air when the server is gone at once. */
    private static void serverFalls(RecordedFight fight) {
        try {
            VoyageStage.sail(fight, voyages -> {
                final Vehicle[] ship = new Vehicle[1];
                fight.act(() -> {
                    AirShipManager.getInstance().registerLicense(CLAN);
                    ship[0] = voyages.take(AirShipManager.getInstance()
                            .getNewAirShip(SUMMONED_AT.getX(), SUMMONED_AT.getY(), SUMMONED_AT.getZ(), 0, CLAN));
                    fight.name(ship[0].helm().handle(), "helm");
                    voyages.player("crew", PlayerClass.MAGE, beside(SEED_OF_DESTRUCTION, 150));
                });
                final Vehicle airship = ship[0];
                sailTo(fight, airship, new VehiclePathPoint(-246445, 252331, 4359, 280, 2_000));
                fight.require("it lies in the dock", airship::isInDock);
                fight.act(() -> Passengers.board(airship, fight.creature("crew")));
                fight.record();
                sailTo(fight, airship, new VehiclePathPoint(-245245, 251040, 6_000, 280, 2_000));
                fight.require("it is in the air", () -> !airship.isInDock());
                fight.require("with its crew", () -> Vehicle.isAboard(fight.creature("crew")));
                fight.act(() -> {
                    final Player crew = fight.creature("crew");
                    // Airships sail in the open world alone; the instance of the stage has a place outside of its own.
                    crew.setInstanceId(0);
                    final CharacterEntity stored = crew.characterRow();
                    fight.note("- crew is found at %d %d %d next time".formatted(stored.x(), stored.y(), stored.z()));
                });
            });
        } finally {
            fight.act(() -> AirShipManager.getInstance().releaseClan(CLAN));
        }
    }

    private static void sailTo(RecordedFight fight, Vehicle airship, VehiclePathPoint place) {
        fight.act(() -> Voyages.follow(airship, new VehiclePathPoint[] {place}));
        fight.play(Duration.ofSeconds(20));
    }

    private static void voyageOfAClan(RecordedFight fight, VoyageStage voyages) {
        final Vehicle[] ship = new Vehicle[1];
        fight.act(() -> {
            AirShipManager.getInstance().registerLicense(CLAN);
            final Vehicle summoned = AirShipManager.getInstance()
                    .getNewAirShip(SUMMONED_AT.getX(), SUMMONED_AT.getY(), SUMMONED_AT.getZ(), 0, CLAN);
            ship[0] = voyages.take(summoned);
            fight.name(summoned.helm().handle(), "helm");
            voyages.player("captain", PlayerClass.WARRIOR, beside(SEED_OF_DESTRUCTION, 100));
            voyages.player("crew", PlayerClass.MAGE, beside(SEED_OF_DESTRUCTION, 150));
            voyages.player("onlooker", PlayerClass.CLERIC, beside(SEED_OF_DESTRUCTION, 200));
        });
        final Vehicle airship = ship[0];
        fight.record();
        fight.act(() -> Voyages.follow(
                airship, new VehiclePathPoint[] {new VehiclePathPoint(-246445, 252331, 4359, 280, 2_000)}));
        voyages.play(airship, Duration.ofSeconds(20), Duration.ofSeconds(1));
        fight.require("it lies in the dock", airship::isInDock);

        fight.act(() -> {
            Passengers.board(airship, fight.creature("captain"));
            Passengers.board(airship, fight.creature("crew"));
        });
        fight.send("captain", TAKE_THE_HELM);
        fight.send("captain", "d02000 <ship> 6e010000 00000000 6b000000 00000000 00000000 00000000");
        fight.send("captain", TAKE_THE_HELM);
        fight.require("it has a captain", () -> Helm.isHeldBy(fight.creature("captain")));
        fight.send("crew", TAKE_THE_HELM);
        // Ashore and on board again, as long as it lies in the dock.
        fight.send("crew", LEAVE_THE_SHIP);
        voyages.appear("crew");
        fight.require("it has gone ashore", () -> !Vehicle.isAboard(fight.creature("crew")));
        fight.act(() -> Passengers.board(airship, fight.creature("crew")));
        fight.send("captain", OPEN_THE_MAP);
        steer(fight, voyages, airship, 4, 0, 0);
        voyages.play(airship, Duration.ofSeconds(20), Duration.ofSeconds(2));
        voyages.appear("captain");
        voyages.appear("crew");
        voyages.play(airship, Duration.ofSeconds(4), Duration.ofSeconds(1));

        steer(fight, voyages, airship, 2, 0, 0);
        steer(fight, voyages, airship, 0, -200_000, 226_000);
        steer(fight, voyages, airship, 1, 0, 0);
        steer(fight, voyages, airship, 3, 0, 0);
        fight.act(() -> airship.helm().setFuel(45));
        voyages.play(airship, Duration.ofMinutes(5), Duration.ofSeconds(20));
        fight.require("it has no fuel", () -> airship.helm().fuel() == 0);
        steer(fight, voyages, airship, 0, -200_000, 226_000);
        fight.act(() -> voyages.player("late", PlayerClass.ROGUE, beside(airship.getLocation(), 500)));
        fight.play(A_MOMENT);
        fight.send("crew", LEAVE_THE_SHIP);
        fight.require("nobody leaves it in the air", () -> Vehicle.isAboard(fight.creature("crew")));
        fight.send("captain", LEAVE_THE_HELM);
        fight.require("nobody holds the helm", () -> !Helm.isHeldBy(fight.creature("captain")));
        fight.send("captain", TAKE_THE_HELM);

        // Into the dock of Keucereus with everybody on board.
        fight.act(() -> airship.helm().setFuel(600));
        steer(fight, voyages, airship, 0, -190_000, 240_000);
        fight.playUntil(airship::isInDock);
        voyages.log(airship);
        fight.play(Duration.ofSeconds(3));
        fight.require("it is gone", () -> !airship.isSpawned());
        voyages.appear("captain");
        voyages.appear("crew");
        fight.play(A_MOMENT);
    }

    private static void steer(RecordedFight fight, VoyageStage voyages, Vehicle ship, int order, int x, int y) {
        fight.send(
                "captain",
                "d03800 " + RecordedFight.hex(order) + " " + RecordedFight.hex(x) + " " + RecordedFight.hex(y));
        voyages.play(ship, Duration.ofSeconds(4), Duration.ofSeconds(1));
    }

    private static void board(RecordedFight fight, String name) {
        fight.send(name, "75 <ship> 64000000 00000000 14000000 c8000000 00000000 00000000");
        fight.play(A_MOMENT);
        fight.send(name, "53 <ship> 64000000 00000000 14000000");
        fight.play(A_MOMENT);
    }

    private static boolean is(RecordedFight fight, BooleanSupplier question) {
        final boolean[] answer = new boolean[1];
        fight.act(() -> answer[0] = question.getAsBoolean());
        return answer[0];
    }

    private static Location beside(Location place, int away) {
        return new Location(place.getX() + away, place.getY(), place.getZ());
    }
}
