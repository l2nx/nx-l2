/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.component.fixture.duel.model;

import app.l2nx.highfive.boot.architecture.component.fixture.duel.system.Owner;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.BackgroundTasks;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.TimeUnit;
import org.springframework.data.repository.CrudRepository;

public final class Components {
    private Components() {}

    public interface WinsView {
        int wins();
    }

    public static final class Sound implements WinsView {
        static final ComponentKey<Sound> KEY = ComponentKey.of(Sound.class);

        private int wins;

        @Override
        public int wins() {
            return wins;
        }

        public void win() {
            wins++;
        }
    }

    public static class NotFinal {
        static final ComponentKey<NotFinal> KEY = ComponentKey.of(NotFinal.class);
    }

    public static final class KnowsPlayer {
        static final ComponentKey<KnowsPlayer> KEY = ComponentKey.of(KnowsPlayer.class);

        Player opponent;
    }

    public static final class KnowsScript {
        static final ComponentKey<KnowsScript> KEY = ComponentKey.of(KnowsScript.class);

        Quest script;
    }

    public static final class StartsTimer {
        static final ComponentKey<StartsTimer> KEY = ComponentKey.of(StartsTimer.class);

        void start() {
            WorldPartition.loop().schedule(() -> {}, 1, TimeUnit.SECONDS);
        }
    }

    public static final class KnowsPacket {
        static final ComponentKey<KnowsPacket> KEY = ComponentKey.of(KnowsPacket.class);

        GameClient client;
    }

    public static final class KnowsRepository {
        static final ComponentKey<KnowsRepository> KEY = ComponentKey.of(KnowsRepository.class);

        CrudRepository<String, String> rows;
    }

    public static final class KnowsSystem {
        static final ComponentKey<KnowsSystem> KEY = ComponentKey.of(KnowsSystem.class);

        Owner system;
    }

    public static final class StartsBackgroundTimer {
        static final ComponentKey<StartsBackgroundTimer> KEY = ComponentKey.of(StartsBackgroundTimer.class);

        void start() {
            BackgroundTasks.execute(() -> {});
        }
    }
}
