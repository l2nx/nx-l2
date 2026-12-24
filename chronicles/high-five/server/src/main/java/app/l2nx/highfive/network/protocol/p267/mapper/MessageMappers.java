/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;
import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.chat.view.TimerShown;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.DayTimeShown;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.FreyaHallShown;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MapShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MovieStarted;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.message.view.RedSkyShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.message.view.SurroundingsShown;
import app.l2nx.highfive.message.view.TownMapShown;
import app.l2nx.highfive.message.view.VoicePlayed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Earthquake;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExChangeClientEffectInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExRedSky;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExSendUIEvent;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExSetCompassZoneCode;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExStartScenePlayer;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PlaySound;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RadarControl;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SetupGauge;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowMiniMap;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowTownMap;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SocialAction;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SpecialCamera;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SunRise;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SunSet;
import app.l2nx.highfive.network.protocol.text.ServerTexts;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class MessageMappers implements P267Table {
    private static final int EFFECT = 0;
    private static final int MUSIC = 1;
    private static final int VOICE = 2;
    private static final int FROM_OBJECT = 1;
    private static final int ARROW = 1;
    private static final int FLAG = 2;
    private static final int SHOW = 0;
    private static final int REMOVE = 1;
    private static final int REMOVE_ALL = 2;

    private final MessageShownMapper messages;
    private final ServerTexts texts;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        RedSkyShown.class,
                        event -> new ExRedSky((int) event.duration().toSeconds())),
                shared(DayTimeShown.class, event -> event.night() ? SunSet.STATIC_PACKET : SunRise.STATIC_PACKET),
                perViewer(ServerTextShown.class, this::text).sharedByLanguage(),
                shared(GaugeShown.class, SetupGauge::new),
                shared(CameraMoved.class, SpecialCamera::new),
                shared(MovieStarted.class, event -> new ExStartScenePlayer(event.movie())),
                shared(TimerShown.class, ExSendUIEvent::new),
                shared(FreyaHallShown.class, ExChangeClientEffectInfo::new),
                shared(
                        EarthquakeFelt.class,
                        event -> new Earthquake(
                                event.x(),
                                event.y(),
                                event.z(),
                                event.intensity(),
                                Math.toIntExact(event.duration().toSeconds()))),
                shared(GestureShown.class, event -> new SocialAction(event.handle(), event.gesture())),
                shared(MapShown.class, ShowMiniMap::new),
                shared(MusicPlayed.class, event -> new PlaySound(MUSIC, event.file(), 0, 0, 0, 0, 0)),
                shared(RadarChanged.class, MessageMappers::radar),
                shared(SurroundingsShown.class, event -> new ExSetCompassZoneCode(event.surroundings())),
                shared(TownMapShown.class, ShowTownMap::new),
                shared(SoundPlayed.class, event -> new PlaySound(event.file())),
                shared(
                        SoundPlayedAt.class,
                        event -> new PlaySound(
                                event.music() ? MUSIC : EFFECT,
                                event.file(),
                                FROM_OBJECT,
                                event.source(),
                                event.x(),
                                event.y(),
                                event.z())),
                shared(
                        VoicePlayed.class,
                        event -> new PlaySound(VOICE, event.file(), 0, 0, event.x(), event.y(), event.z())));
    }

    private Object text(ServerTextShown event, GameClient viewer) {
        final String text = texts.text(event.key(), event.params(), viewer.language());
        return messages.map(MessageShown.of(MessageKey.PLAIN_TEXT, new MessageParam.Text(text)));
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
