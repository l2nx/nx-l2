/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;
import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.view.TimerShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.Surroundings;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.DayTimeShown;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.FreyaHallShown;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MapShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MovieStarted;
import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.message.view.RedSkyShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.message.view.SurroundingsShown;
import app.l2nx.highfive.message.view.TownMapShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.GaugeColors;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SDayTime;
import app.l2nx.protocol.game.p557.wire.SEarthquake;
import app.l2nx.protocol.game.p557.wire.SExClientEffectInfo;
import app.l2nx.protocol.game.p557.wire.SExRedSky;
import app.l2nx.protocol.game.p557.wire.SExSendUiEvent;
import app.l2nx.protocol.game.p557.wire.SExSetCompassZoneCode;
import app.l2nx.protocol.game.p557.wire.SExStartScenePlayer;
import app.l2nx.protocol.game.p557.wire.SPlaySound;
import app.l2nx.protocol.game.p557.wire.SRadarControl;
import app.l2nx.protocol.game.p557.wire.SSetupGauge;
import app.l2nx.protocol.game.p557.wire.SShowMinimap;
import app.l2nx.protocol.game.p557.wire.SShowTownmap;
import app.l2nx.protocol.game.p557.wire.SSocialAction;
import app.l2nx.protocol.game.p557.wire.SSpecialCamera;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
final class MessageMappers implements P557Table {
    private static final int STATE_OF_A_ZONE = 0;
    private static final int HALL_WHOLE = 1;
    private static final int HALL_DESTROYED = 2;

    private final MessageShownMapper messages;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        RedSkyShown.class,
                        event -> new SExRedSky((int) event.duration().toSeconds())),
                shared(DayTimeShown.class, event -> new SDayTime(event.night())),
                shared(
                        GaugeShown.class,
                        event -> SSetupGauge.builder()
                                .objectId(event.handle())
                                .color(GaugeColors.of(event.gauge()))
                                .remaining((int) event.remaining().toMillis())
                                .whole((int) event.whole().toMillis())
                                .build()),
                shared(
                        CameraMoved.class,
                        event -> SSpecialCamera.builder()
                                .objectId(event.target())
                                .distance(event.distance())
                                .yaw(event.yaw())
                                .pitch(event.pitch())
                                .travelMillis(Math.toIntExact(event.travel().toMillis()))
                                .stayMillis(Math.toIntExact(event.stay().toMillis()))
                                .turn(event.turn())
                                .rise(event.rise())
                                .wide(event.wide())
                                .relativeAngle(event.relativeAngle())
                                .unknown(event.unknown())
                                .build()),
                shared(MovieStarted.class, event -> new SExStartScenePlayer(event.movie())),
                shared(TimerShown.class, MessageMappers::timer),
                shared(
                        FreyaHallShown.class,
                        event -> new SExClientEffectInfo(
                                STATE_OF_A_ZONE, 0, event.destroyed() ? HALL_DESTROYED : HALL_WHOLE)),
                shared(
                        EarthquakeFelt.class,
                        event -> SEarthquake.builder()
                                .x(event.x())
                                .y(event.y())
                                .z(event.z())
                                .intensity(event.intensity())
                                .seconds(Math.toIntExact(event.duration().toSeconds()))
                                .build()),
                perViewer(MessageShown.class, messages::map)
                        .sharedByLanguageWhen(event -> P557Messages.isOwnText(event.key())),
                perViewer(ServerTextShown.class, messages::map).sharedByLanguage(),
                shared(GestureShown.class, event -> new SSocialAction(event.handle(), event.gesture())),
                shared(
                        MapShown.class,
                        event -> SShowMinimap.builder()
                                .mapId(event.map())
                                .sevenSignsPeriod(event.sevenSignsPeriod())
                                .build()),
                shared(RadarChanged.class, MessageMappers::radar),
                shared(SurroundingsShown.class, event -> compass(event.surroundings())),
                shared(
                        TownMapShown.class,
                        event -> SShowTownmap.builder()
                                .texture(event.texture())
                                .x(event.x())
                                .y(event.y())
                                .build()),
                perViewer(SoundPlayed.class, MessageMappers::sound)
                        .sharedUnless(event -> SoundPlayed.isVoice(event.file())),
                shared(
                        SoundPlayedAt.class,
                        event -> SPlaySound.builder()
                                .kind(kindOf(event.file()))
                                .file(event.file())
                                .objectId(event.source())
                                .x(event.x())
                                .y(event.y())
                                .z(event.z())
                                .build()));
    }

    /** A voice comes from where its listener stands. */
    private static SPlaySound sound(SoundPlayed event, GameClient viewer) {
        final String file = event.file();
        if (!SoundPlayed.isVoice(file)) {
            return SPlaySound.of(kindOf(file), file);
        }
        final Player listener = viewer.getPlayer();
        return SPlaySound.builder()
                .kind(SPlaySound.VOICE)
                .file(file)
                .x(listener.getX())
                .y(listener.getY())
                .z(listener.getZ())
                .build();
    }

    private static int kindOf(String file) {
        if (SoundPlayed.isVoice(file)) {
            return SPlaySound.VOICE;
        }
        return SoundPlayed.isMusic(file) ? SPlaySound.MUSIC : SPlaySound.EFFECT;
    }

    private static SExSendUiEvent timer(TimerShown event) {
        final SExSendUiEvent.SExSendUiEventBuilder timer = SExSendUiEvent.builder()
                .objectId(event.handle())
                .gone(event.gone())
                .countsUp(event.countsUp())
                .from(event.from())
                .to(event.to());
        return switch (event.line()) {
            case null -> ownText(timer, "");
            case NpcLine.Text(String text) -> ownText(timer, text);
            case NpcLine.Localized line
            when P557NpcStrings.has(line.string().getId()) ->
                timer.stringId(line.string().getId()).texts(line.parameters()).build();
            case NpcLine.Localized line -> ownText(timer, P557NpcStrings.english(line));
        };
    }

    private static SExSendUiEvent ownText(SExSendUiEvent.SExSendUiEventBuilder timer, String text) {
        return timer.stringId(SExSendUiEvent.NO_STRING).texts(List.of(text)).build();
    }

    private static SExSetCompassZoneCode compass(Surroundings surroundings) {
        return new SExSetCompassZoneCode(
                switch (surroundings) {
                    case ALTERED -> 0x08;
                    case SIEGE -> 0x0B;
                    case PEACE -> 0x0C;
                    case SEVEN_SIGNS -> 0x0D;
                    case PVP -> 0x0E;
                    case GENERAL -> 0x0F;
                });
    }

    private static SRadarControl radar(RadarChanged event) {
        final SRadarControl.SRadarControlBuilder radar =
                SRadarControl.builder().x(event.x()).y(event.y()).z(event.z());
        return switch (event.change()) {
            case ARROW_SHOWN ->
                radar.action(SRadarControl.SHOW).mark(SRadarControl.ARROW).build();
            case ARROW_REMOVED ->
                radar.action(SRadarControl.REMOVE).mark(SRadarControl.ARROW).build();
            case FLAG_SHOWN ->
                radar.action(SRadarControl.SHOW).mark(SRadarControl.FLAG).build();
            case FLAGS_REMOVED ->
                radar.action(SRadarControl.REMOVE_ALL).mark(SRadarControl.FLAG).build();
        };
    }
}
