/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Earthquake;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PlaySound;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RadarControl;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SocialAction;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SpecialCamera;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class MessageMappers implements P267Table {
    private static final int MUSIC = 1;
    private static final int ARROW = 1;
    private static final int FLAG = 2;
    private static final int SHOW = 0;
    private static final int REMOVE = 1;
    private static final int REMOVE_ALL = 2;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        CameraMoved.class,
                        event -> new SpecialCamera(
                                event.target(),
                                event.distance(),
                                event.yaw(),
                                event.pitch(),
                                Math.toIntExact(event.travel().toMillis()),
                                Math.toIntExact(event.stay().toMillis()))),
                shared(
                        EarthquakeFelt.class,
                        event -> new Earthquake(
                                event.x(),
                                event.y(),
                                event.z(),
                                event.intensity(),
                                Math.toIntExact(event.duration().toSeconds()))),
                shared(GestureShown.class, event -> new SocialAction(event.handle(), event.gesture())),
                shared(MusicPlayed.class, event -> new PlaySound(MUSIC, event.file(), 0, 0, 0, 0, 0)),
                shared(RadarChanged.class, MessageMappers::radar),
                shared(SoundPlayed.class, event -> new PlaySound(event.file())));
    }

    private static RadarControl radar(RadarChanged event) {
        return switch (event.change()) {
            case ARROW_SHOWN -> new RadarControl(SHOW, ARROW, event.x(), event.y(), event.z());
            case ARROW_REMOVED -> new RadarControl(REMOVE, ARROW, event.x(), event.y(), event.z());
            case FLAG_SHOWN -> new RadarControl(SHOW, FLAG, event.x(), event.y(), event.z());
            case FLAGS_REMOVED -> new RadarControl(REMOVE_ALL, FLAG, event.x(), event.y(), event.z());
        };
    }
}
