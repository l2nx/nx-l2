/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.identity;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.highfive.identity.repository.IdentityRepository;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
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
    @StartupPass
    IdentityRegistry identityRegistry(WireHandleAllocator wireHandleAllocator, IdentityRepository stored) {
        final int items = stored.countItems();
        // As many again may come before the next start.
        final int expected = Math.max(FEWEST_ENTITIES, 2 * items);
        log.info("Object ids have room for {} stored entities, {} items are stored", expected, items);
        return new IdentityRegistry(wireHandleAllocator, expected);
    }
}
