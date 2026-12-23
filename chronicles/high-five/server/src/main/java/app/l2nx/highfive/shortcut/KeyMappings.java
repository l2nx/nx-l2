/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.shortcut.model.StoredKeyMappings;
import app.l2nx.highfive.shortcut.repository.KeyMappingTable;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The key mappings of a character, one per client format. */
@Component
@RequiredArgsConstructor
public class KeyMappings implements PlayerLifecycle {
    /** The client chooses the bytes, so what it may store is bounded; the table has the same limit. */
    public static final int MAX_BYTES = 12 * 1024;

    private final KeyMappingTable table;

    /** @return {@code null} for none */
    public byte[] find(Player player, String clientFormat) {
        return PlayerConfig.STORE_UI_SETTINGS
                ? StoredKeyMappings.KEY.require(player).getByClientFormat().get(clientFormat)
                : null;
    }

    /** @param mapping up to {@link #MAX_BYTES} long; an empty one is stored as none */
    public void store(Player player, String clientFormat, byte[] mapping) {
        if (!PlayerConfig.STORE_UI_SETTINGS) {
            return;
        }
        final StoredKeyMappings stored = StoredKeyMappings.KEY.require(player);
        if (mapping.length == 0) {
            stored.getByClientFormat().remove(clientFormat);
        } else {
            stored.getByClientFormat().put(clientFormat, mapping);
        }
    }

    @Override
    public void loaded(Player player, SavedRows saved) {
        final StoredKeyMappings stored = new StoredKeyMappings();
        saved.of(table).forEach(row -> stored.getByClientFormat().put(row.id().clientFormat(), row.mapping()));
        StoredKeyMappings.KEY.attach(player, stored);
    }
}
