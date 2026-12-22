/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PlaySound;
import org.springframework.stereotype.Component;

@Component
public final class MusicPlayedMapper implements SharedMapper<MusicPlayed> {
    @Override
    public Class<MusicPlayed> eventType() {
        return MusicPlayed.class;
    }

    @Override
    public PlaySound map(MusicPlayed event) {
        return new PlaySound(1, event.file(), 0, 0, 0, 0, 0);
    }
}
