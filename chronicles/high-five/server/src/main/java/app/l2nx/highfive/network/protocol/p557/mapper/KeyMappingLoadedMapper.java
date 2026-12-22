/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.shortcut.view.KeyMappingLoaded;
import app.l2nx.protocol.game.p557.wire.SExUiSetting;
import org.springframework.stereotype.Component;

@Component
public final class KeyMappingLoadedMapper implements OutboundMapper<KeyMappingLoaded> {
    private static final byte[] NONE = new byte[0];

    @Override
    public Class<KeyMappingLoaded> eventType() {
        return KeyMappingLoaded.class;
    }

    @Override
    public Object map(KeyMappingLoaded event) {
        return new SExUiSetting((event.mapping() == null) ? NONE : event.mapping());
    }
}
