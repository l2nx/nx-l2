/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.session.Session;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameClientAdapter;
import app.l2nx.highfive.network.GameConnection;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import sun.reflect.ReflectionFactory;

/** Real objects without their constructor, which would ask for half a server: a benchmark sets only the fields its code reads. */
public final class Bare {
    private Bare() {}

    public static <T> T of(Class<T> type) {
        try {
            return type.cast(ReflectionFactory.getReflectionFactory()
                    .newConstructorForSerialization(type, Object.class.getDeclaredConstructor())
                    .newInstance());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void set(Class<?> owner, Object target, String name, Object value) {
        try {
            field(owner, name).set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static <T> T get(Class<?> owner, Object target, String name) {
        try {
            @SuppressWarnings("unchecked")
            final T value = (T) field(owner, name).get(target);
            return value;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        final Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    /** Each has all the others in view, and they know it as a viewer. */
    public static void meet(List<Player> players) {
        players.forEach(player -> set(WorldObject.class, player, "spawned", true));
        for (Player viewer : players) {
            for (Player other : players) {
                if (other != viewer) {
                    viewer.clientView().take(other);
                }
            }
        }
    }

    /** New to all of them, as somebody who has just come: whoever stays in view keeps what was made for its broadcasts. */
    public static void meetAgain(Player shown, List<Player> players) {
        for (Player viewer : players) {
            if (viewer != shown) {
                viewer.clientView().forget(shown);
            }
        }
        for (Player viewer : players) {
            if (viewer != shown) {
                viewer.clientView().take(shown);
            }
        }
    }

    /** Behind a real connection, as after the login. */
    public static GameClient client(GameConnection connection) {
        final Session session = of(Session.class);
        session.bindPort(new GameClientAdapter(connection));
        // No input comes, and nobody drains it: a release has nothing to wake.
        set(Session.class, session, "signalled", new AtomicBoolean(true));
        final GameClient client = new GameClient(connection);
        connection.bind(session, client);
        return client;
    }
}
