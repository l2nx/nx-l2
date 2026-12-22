/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PlaySound;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import org.springframework.stereotype.Component;

@Component
public final class SoundPlayedMapper implements SharedMapper<SoundPlayed> {
    @Override
    public Class<SoundPlayed> eventType() {
        return SoundPlayed.class;
    }

    @Override
    public ServerPacket map(SoundPlayed event) {
        return new PlaySound(event.file());
    }
}
