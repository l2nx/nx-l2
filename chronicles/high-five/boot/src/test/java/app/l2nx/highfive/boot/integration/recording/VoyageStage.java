/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.movement.Movement;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.teleport.TeleportSettings;
import app.l2nx.highfive.vehicle.BoatManager;
import app.l2nx.highfive.vehicle.FerryDock;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.Voyages;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Ships of a scene. They sail in an instance of their own, or the scene would meet the ships of the server on the same
 * routes, and the monsters along them.
 */
final class VoyageStage {
    private static final String APPEARS = "3a";
    private static final Duration PLAYER_CADENCE = Duration.ofMillis(50);
    private static final Duration NPC_CADENCE = Duration.ofMillis(100);

    private final RecordedFight fight;
    private final int instance;
    private final List<Player> travellers = new ArrayList<>();
    private final List<Vehicle> ships = new ArrayList<>();

    private VoyageStage(RecordedFight fight, int instance) {
        this.fight = fight;
        this.instance = instance;
    }

    static void sail(RecordedFight fight, Consumer<VoyageStage> scene) {
        final MovementSystems ofTheServer = (MovementSystems) read(Movement.class, null, "systems");
        @SuppressWarnings("unchecked")
        final Int2ObjectMap<FerryDock> docks =
                (Int2ObjectMap<FerryDock>) read(BoatManager.class, manager(fight), "heldDocks");
        final Int2ObjectMap<FerryDock> heldByTheServer = new Int2ObjectOpenHashMap<>(docks);
        final int[] instance = new int[1];
        final ChangedSetting<TeleportSettings> offset = ChangedSetting.of(GameSettings.TELEPORT, "spread=0");
        fight.act(() -> {
            Movement.bind(ofTheScene());
            docks.clear();
            // How many random numbers were drawn before depends on what else the server does.
            instance[0] = InstanceManager.getInstance().createDynamicInstance(0).getId();
        });
        final VoyageStage voyages = new VoyageStage(fight, instance[0]);
        try {
            scene.accept(voyages);
        } finally {
            fight.act(() -> {
                voyages.end();
                docks.clear();
                docks.putAll(heldByTheServer);
                offset.close();
                Movement.bind(ofTheServer);
            });
        }
    }

    private static BoatManager manager(RecordedFight fight) {
        final BoatManager[] manager = new BoatManager[1];
        fight.act(() -> manager[0] = BoatManager.getInstance());
        return manager[0];
    }

    private static MovementSystems ofTheScene() {
        try {
            final Constructor<MovementSystems> constructor = MovementSystems.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            final MovementSystems systems = constructor.newInstance();
            final Method install =
                    MovementSystems.class.getDeclaredMethod("install", Loop.class, Duration.class, Duration.class);
            install.setAccessible(true);
            install.invoke(systems, WorldPartition.loop(), PLAYER_CADENCE, NPC_CADENCE);
            return systems;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void end() {
        for (Player traveller : travellers) {
            if (Vehicle.isAboard(traveller)) {
                Passengers.takeOff(traveller);
            }
            traveller.setInstanceId(0);
        }
        final Int2ObjectMap<?> boats = (Int2ObjectMap<?>) read(BoatManager.class, BoatManager.getInstance(), "boats");
        for (Vehicle ship : ships) {
            boats.remove(ship.getObjectId());
            if (ship.isSpawned()) {
                Voyages.end(ship, () -> {});
            }
        }
        InstanceManager.getInstance().destroyInstance(instance);
    }

    Player player(String name, PlayerClass playerClass, Location at) {
        final Player player = fight.player(name, playerClass, at, instance);
        // Or each of them would tell its viewers every three seconds how it recovers.
        Health.setCp(player, player.getMaxCp());
        travellers.add(player);
        return player;
    }

    /**
     * A ferry of its own: the one of the server is somewhere on its way. Inside a pass.
     *
     * @param line the method of the script that sends it out
     */
    Vehicle ferry(String line) {
        try {
            final Object ferries = Class.forName("app.l2nx.highfive.scripts.vehicles.Ferries")
                    .getConstructor(BoatManager.class)
                    .newInstance(BoatManager.getInstance());
            return take(ReflectionTestUtils.invokeMethod(ferries, line));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** At the beginning of its timetable, as after the last step of a round. */
    static boolean beginsItsRound(Vehicle ferry) {
        final Object voyage = ReflectionTestUtils.invokeMethod(ferry, "voyage");
        final Object timetable = ReflectionTestUtils.invokeMethod(voyage, "timetable");
        return (int) ReflectionTestUtils.getField(timetable, "next") == 0;
    }

    /** The script of a route, begun anew: the one of the server is somewhere on its way. Inside a pass. */
    Quest begin(String script) {
        final Quest route = construct("app.l2nx.highfive.scripts." + script);
        route.onActivate();
        return route;
    }

    /** @param field where the script keeps its ship */
    Vehicle shipOf(Quest route, String field) {
        return take((Vehicle) read(route.getClass(), route, field));
    }

    Vehicle take(Vehicle ship) {
        ships.add(ship);
        fight.name(ship.getObjectId(), "ship");
        ship.setInstanceId(instance);
        return ship;
    }

    /** As the client of the player does after a teleport, which has taken it to where the ships of the server are. */
    void appear(String name) {
        final boolean[] teleported = new boolean[1];
        fight.act(() -> {
            final Player player = fight.creature(name);
            teleported[0] = player.isTeleporting();
            if (teleported[0]) {
                player.setInstanceId(instance);
            }
        });
        if (teleported[0]) {
            fight.send(name, APPEARS);
        }
    }

    /** Where the ship is, among the packets. */
    void log(Vehicle ship) {
        fight.act(() -> fight.note("- ship at %d %d %d heading %d%s%s"
                .formatted(
                        ship.getX(),
                        ship.getY(),
                        ship.getZ(),
                        ship.getHeading(),
                        ship.isMoving() ? " under way" : "",
                        ship.isInDock() ? " in dock" : "")));
    }

    void play(Vehicle ship, Duration time, Duration every) {
        for (long left = time.toMillis(); left > 0; left -= every.toMillis()) {
            fight.play(every);
            log(ship);
        }
    }

    static Object read(Class<?> type, Object holder, String name) {
        try {
            final Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(holder);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // Only a load of the scripts may construct one.
    private static Quest construct(String type) {
        try {
            final Class<?> staged = Class.forName(ScriptManager.class.getName() + "$Staged");
            final Constructor<?> load = staged.getDeclaredConstructor(Map.class, Map.class, List.class, List.class);
            load.setAccessible(true);
            final Field loading = ScriptManager.class.getDeclaredField("staged");
            loading.setAccessible(true);
            final ScriptManager scripts = ScriptManager.getInstance();
            loading.set(
                    scripts,
                    load.newInstance(
                            new LinkedHashMap<>(), new LinkedHashMap<>(), new ArrayList<>(), new ArrayList<>()));
            try {
                return (Quest) Class.forName(type).getDeclaredConstructor().newInstance();
            } finally {
                loading.set(scripts, null);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
