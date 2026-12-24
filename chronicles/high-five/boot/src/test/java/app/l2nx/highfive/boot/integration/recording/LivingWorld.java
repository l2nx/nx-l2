/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.ai.system.AttackableThinkSystem;
import app.l2nx.highfive.movement.Movement;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.taskmanagers.CreatureFollowTaskManager;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * On the loop of a scene, whoever has a goal walks to it, follows its target and thinks. The server has one of each of
 * these systems, on its own loop, which waits while a scene plays. Inside a pass only.
 */
final class LivingWorld {
    private static final Duration PLAYER_CADENCE = Duration.ofMillis(50);
    private static final Duration NPC_CADENCE = Duration.ofMillis(100);
    private static final Duration THINK_CADENCE = Duration.ofSeconds(1);

    private final MovementSystems movementOfTheServer;
    /** Whoever thinks on the server; the scene has the list for itself, and nobody of the server thinks on its loop. */
    private final List<Object> awakeOfTheServer;

    private final int nextOfTheServer;

    LivingWorld(Loop loop) {
        try {
            movementOfTheServer =
                    (MovementSystems) field(Movement.class, "systems").get(null);
            final Constructor<MovementSystems> movement = MovementSystems.class.getDeclaredConstructor();
            movement.setAccessible(true);
            final MovementSystems ofTheScene = movement.newInstance();
            method(MovementSystems.class, Loop.class, Duration.class, Duration.class)
                    .invoke(ofTheScene, loop, PLAYER_CADENCE, NPC_CADENCE);
            Movement.bind(ofTheScene);

            final AttackableThinkSystem thinking = AttackableThinkSystem.getInstance();
            awakeOfTheServer = List.copyOf(slices());
            nextOfTheServer = field(AttackableThinkSystem.class, "next").getInt(thinking);
            method(AttackableThinkSystem.class, Loop.class, Duration.class).invoke(thinking, loop, THINK_CADENCE);

            follow(loop, "CreatureFollowNormalTask", 1_000);
            follow(loop, "CreatureFollowAttackTask", 500);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The server has its own back. */
    void end() {
        try {
            Movement.bind(movementOfTheServer);
            slices().clear();
            slices().addAll(awakeOfTheServer);
            field(AttackableThinkSystem.class, "next").setInt(AttackableThinkSystem.getInstance(), nextOfTheServer);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void follow(Loop loop, String task, long millis) throws ReflectiveOperationException {
        final Constructor<?> constructor = Class.forName(CreatureFollowTaskManager.class.getName() + "$" + task)
                .getDeclaredConstructor(CreatureFollowTaskManager.class);
        constructor.setAccessible(true);
        final Runnable run = (Runnable) constructor.newInstance(CreatureFollowTaskManager.getInstance());
        loop.scheduleAtFixedRate(run, millis, millis, TimeUnit.MILLISECONDS);
    }

    @SuppressWarnings("unchecked")
    private static List<Object> slices() throws ReflectiveOperationException {
        return (List<Object>) field(AttackableThinkSystem.class, "slices").get(AttackableThinkSystem.getInstance());
    }

    private static Method method(Class<?> owner, Class<?>... parameters) throws ReflectiveOperationException {
        final Method install = owner.getDeclaredMethod("install", parameters);
        install.setAccessible(true);
        return install;
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        final Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
