/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.session.SessionFactory;
import app.l2nx.highfive.GameServer;
import lombok.RequiredArgsConstructor;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Stops before the world: no client input reaches the world after its shutdown saves, while the connections stay open
 * for the shutdown's farewell.
 */
@Component
@RequiredArgsConstructor
class GamePortLifecycle implements SmartLifecycle {
    private final GameServer gameServer;
    private final SessionFactory sessions;
    private volatile boolean running;

    @Override
    public void start() {
        gameServer.openPort();
        running = true;
    }

    @Override
    public void stop() {
        try {
            gameServer.stopPort();
        } finally {
            sessions.stopInput();
            running = false;
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return DEFAULT_PHASE;
    }
}
