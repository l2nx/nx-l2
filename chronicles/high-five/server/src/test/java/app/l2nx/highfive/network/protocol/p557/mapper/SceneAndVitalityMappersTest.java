/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.message.Gauge;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.sevensigns.SevenSignsSky;
import app.l2nx.highfive.sevensigns.view.SevenSignsSkyShown;
import app.l2nx.highfive.vitality.view.NevitBlessingShown;
import app.l2nx.highfive.vitality.view.NevitHuntShown;
import app.l2nx.highfive.vitality.view.NevitPointsShown;
import app.l2nx.highfive.vitality.view.RecommendationsShown;
import app.l2nx.highfive.vitality.view.RecommendationsShown.BonusTime;
import app.l2nx.highfive.vitality.view.VitalityShown;
import app.l2nx.protocol.game.p557.wire.SEarthquake;
import app.l2nx.protocol.game.p557.wire.SExNavitAdventEffect;
import app.l2nx.protocol.game.p557.wire.SExNavitAdventPointInfo;
import app.l2nx.protocol.game.p557.wire.SExNavitAdventTimeChange;
import app.l2nx.protocol.game.p557.wire.SExShowScreenMessage;
import app.l2nx.protocol.game.p557.wire.SExVitalityPointInfo;
import app.l2nx.protocol.game.p557.wire.SExVoteSystemInfo;
import app.l2nx.protocol.game.p557.wire.SPlaySound;
import app.l2nx.protocol.game.p557.wire.SRadarControl;
import app.l2nx.protocol.game.p557.wire.SSetupGauge;
import app.l2nx.protocol.game.p557.wire.SSocialAction;
import app.l2nx.protocol.game.p557.wire.SSpecialCamera;
import app.l2nx.protocol.game.p557.wire.SSsqInfo;
import app.l2nx.protocol.game.p557.wire.STutorialCloseHtml;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class SceneAndVitalityMappersTest {
    private static final List<ViewMapping<?>> ROWS = Stream.of(
                    new ChatMappers(null),
                    new HtmlMappers(),
                    new MessageMappers(new MessageShownMapper(null, null)),
                    new SevenSignsMappers(),
                    new VitalityMappers())
            .flatMap(table -> table.rows().stream())
            .toList();

    @ParameterizedTest
    @MethodSource("events")
    void event_shouldBeItsPacket(ViewEvent event, Object packet) {
        assertThat(Rows.packet(ROWS, event)).isEqualTo(packet);
    }

    @Test
    void voice_shouldComeFromWhereItsListenerStands() {
        final Player listener = WorldTestObjects.player(7);
        when(listener.getX()).thenReturn(8);
        when(listener.getY()).thenReturn(9);
        when(listener.getZ()).thenReturn(10);
        final GameClient viewer = mock(GameClient.class);
        when(viewer.getPlayer()).thenReturn(listener);

        assertThat(Rows.packet(ROWS, new SoundPlayed("tutorial_voice_026"), viewer))
                .isEqualTo(new SPlaySound(2, "tutorial_voice_026", 0, 8, 9, 10));
    }

    static Stream<Arguments> events() {
        return Stream.of(
                argumentSet(
                        "camera",
                        CameraMoved.builder()
                                .target(1)
                                .distance(2)
                                .yaw(3)
                                .pitch(4)
                                .travel(Duration.ofMillis(5))
                                .stay(Duration.ofMillis(6))
                                .turn(7)
                                .rise(8)
                                .wide(true)
                                .relativeAngle(9)
                                .unknown(10)
                                .build(),
                        new SSpecialCamera(1, 2, 3, 4, 5, 6, 7, 8, true, 9, 10)),
                argumentSet(
                        "earthquake",
                        EarthquakeFelt.builder()
                                .x(1)
                                .y(2)
                                .z(3)
                                .intensity(20)
                                .duration(Duration.ofSeconds(90))
                                .build(),
                        new SEarthquake(1, 2, 3, 20, 90)),
                argumentSet(
                        "gesture", GestureShown.builder().handle(7).gesture(2).build(), new SSocialAction(7, 2)),
                argumentSet("sound", new SoundPlayed("A.B"), SPlaySound.of(0, "A.B")),
                argumentSet("music", new SoundPlayed("A"), SPlaySound.of(1, "A")),
                argumentSet(
                        "sound of an object",
                        new SoundPlayedAt("A.B", 7, 8, 9, 10),
                        new SPlaySound(0, "A.B", 7, 8, 9, 10)),
                argumentSet(
                        "music of an object", new SoundPlayedAt("A", 7, 8, 9, 10), new SPlaySound(1, "A", 7, 8, 9, 10)),
                argumentSet("arrow", radar(RadarChanged.Change.ARROW_SHOWN), new SRadarControl(0, 1, 7, 8, 9)),
                argumentSet("no arrow", radar(RadarChanged.Change.ARROW_REMOVED), new SRadarControl(1, 1, 7, 8, 9)),
                argumentSet("flag", radar(RadarChanged.Change.FLAG_SHOWN), new SRadarControl(0, 2, 7, 8, 9)),
                argumentSet("no flags", radar(RadarChanged.Change.FLAGS_REMOVED), new SRadarControl(2, 2, 7, 8, 9)),
                argumentSet("ordinary sky", new SevenSignsSkyShown(SevenSignsSky.NORMAL), new SSsqInfo(0x100)),
                argumentSet("sky of the dawn", new SevenSignsSkyShown(SevenSignsSky.DAWN), new SSsqInfo(0x102)),
                argumentSet("sky of the dusk", new SevenSignsSkyShown(SevenSignsSky.DUSK), new SSsqInfo(0x101)),
                argumentSet("tutorial", TutorialClosed.INSTANCE, STutorialCloseHtml.INSTANCE),
                argumentSet("vitality", new VitalityShown(20_000), new SExVitalityPointInfo(20_000)),
                argumentSet(
                        "running bonus",
                        recommendations(BonusTime.RUNNING),
                        new SExVoteSystemInfo(20, 3, 3_600, 50, 0)),
                argumentSet(
                        "paused bonus", recommendations(BonusTime.PAUSED), new SExVoteSystemInfo(20, 3, 3_600, 50, 1)),
                argumentSet("no bonus", recommendations(BonusTime.OVER), new SExVoteSystemInfo(20, 3, 3_600, 50, 0)),
                argumentSet("paused hunt", new NevitHuntShown(60, true), new SExNavitAdventTimeChange(false, 60)),
                argumentSet("Nevit points", new NevitPointsShown(300), new SExNavitAdventPointInfo(300)),
                argumentSet("Nevit blessing", new NevitBlessingShown(180), new SExNavitAdventEffect(180)),
                argumentSet(
                        "Nevit hunt", new NevitHuntShown(20_000, false), new SExNavitAdventTimeChange(true, 14_400)));
    }

    @Test
    void screenLine_shouldBeTheStringOfTheClient_orOurTextWhenItHasAnotherOne() {
        final NpcStringId ofBoth = NpcStringId.S1_YOU_CANNOT_HOPE_TO_DEFEAT_ME_WITH_YOUR_MEAGER_STRENGTH;
        final NpcStringId otherInClient = NpcStringId.AN_OLD_BATTLEFIELD;

        assertThat(Rows.packet(ROWS, line(ofBoth, "A")))
                .isEqualTo(new SExShowScreenMessage(2, false, 4_000, false, ofBoth.getId(), List.of("A")));
        assertThat(Rows.packet(ROWS, line(otherInClient)))
                .isEqualTo(new SExShowScreenMessage(2, false, 4_000, false, -1, List.of("An old battlefield")));
        assertThat(Rows.packet(ROWS, ScreenLineShown.of("A", Duration.ofSeconds(4))))
                .isEqualTo(new SExShowScreenMessage(2, false, 4_000, false, -1, List.of("A")));
    }

    @Test
    void screenLine_shouldKeepItsPlaceAndStyle() {
        final ScreenLineShown line = ScreenLineShown.of("A", Duration.ofSeconds(4))
                .at(ScreenLineShown.Position.BOTTOM_RIGHT)
                .fading()
                .withEffect();

        assertThat(Rows.packet(ROWS, line)).isEqualTo(new SExShowScreenMessage(8, true, 4_000, true, -1, List.of("A")));
    }

    private static ScreenLineShown line(NpcStringId string, String... parameters) {
        return ScreenLineShown.of(string, Duration.ofSeconds(4), parameters);
    }

    private static RecommendationsShown recommendations(BonusTime time) {
        return RecommendationsShown.builder()
                .leftToGive(20)
                .received(3)
                .bonusSecondsLeft(3_600)
                .bonusPercent(50)
                .bonusTime(time)
                .build();
    }

    private static RadarChanged radar(RadarChanged.Change change) {
        return RadarChanged.builder().change(change).x(7).y(8).z(9).build();
    }

    @ParameterizedTest
    @CsvSource({"CAST, 0", "RELOAD, 1", "BREATH, 2", "MOUNT, 3"})
    void gauge_shouldHaveTheColourOfItsKind_andWhatIsLeft(Gauge gauge, int color) {
        final GaugeShown event = GaugeShown.builder()
                .handle(7)
                .gauge(gauge)
                .remaining(Duration.ofMillis(1_500))
                .whole(Duration.ofSeconds(2))
                .build();

        assertThat(Rows.packet(ROWS, event)).isEqualTo(new SSetupGauge(7, color, 1_500, 2_000));
    }
}
