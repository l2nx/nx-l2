/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public final class GameProtocolRegistry {
    private static final int MAX_VERSION = 0xFFFF;

    private final List<GameProtocolAdapter> adapters;

    public GameProtocolRegistry(List<GameProtocolAdapter> adapters) {
        if (adapters.isEmpty()) {
            throw new IllegalStateException("No game protocol adapter is registered");
        }
        for (int version = 0; version <= MAX_VERSION; version++) {
            final int v = version;
            final List<String> owners = adapters.stream()
                    .filter(a -> a.accepts(v))
                    .map(GameProtocolAdapter::id)
                    .toList();
            if (owners.size() > 1) {
                throw new IllegalStateException("Protocol version " + v + " is accepted by " + owners);
            }
        }
        this.adapters = List.copyOf(adapters);
        log.info(
                "Game protocol adapters: {}",
                this.adapters.stream().map(GameProtocolAdapter::id).toList());
    }

    public Optional<GameProtocolAdapter> find(int version) {
        return adapters.stream().filter(adapter -> adapter.accepts(version)).findFirst();
    }

    public List<GameProtocolAdapter> adapters() {
        return adapters;
    }
}
