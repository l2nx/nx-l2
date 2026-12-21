/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.gslink;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * {@code gsLink} in {@code /actuator/health}. Not part of readiness: players reach the game port directly, and a login
 * server restart must not take a running world out of service.
 */
// Spring Boot names the health component after the bean.
@Component("gsLinkHealthIndicator")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class GsLinkHealthIndicator implements HealthIndicator {
    private final LoginServerLink link;

    @Override
    public Health health() {
        return link.health();
    }
}
