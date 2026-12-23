/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.identity;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.identity.repository.IdentityRepository;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class IdentityConfiguration {
    /** What a new server gathers while its first players come, all in one uptime. */
    private static final int FEWEST_ENTITIES = 1_000_000;

    // The client may still address a despawned object for a while; its handle is not reused before then.
    @Bean
    WireHandleAllocator wireHandleAllocator(
            GameClock gameClock, @Value("${l2nx.game.handle-quarantine:5m}") Duration quarantine) {
        return new WireHandleAllocator(gameClock.wallClock(), quarantine);
    }

    @Bean
    IdentityRegistry identityRegistry(WireHandleAllocator wireHandleAllocator, IdentityRepository stored) {
        // As many again may come before the next start.
        return new IdentityRegistry(wireHandleAllocator, Math.max(FEWEST_ENTITIES, 2 * stored.countItems()));
    }
}
