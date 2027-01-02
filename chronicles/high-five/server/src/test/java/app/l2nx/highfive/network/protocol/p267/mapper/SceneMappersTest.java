/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenLineShown.Position;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SceneMappersTest {
    private static final P267Mappers MAPPERS =
            new P267Mappers(List.of(), List.of(new ChatMappers(null), new MessageMappers(null, null)));

    @Test
    void camera_shouldHoldThePlaceBeforeTheTimes() {
        final CameraMoved event = CameraMoved.builder()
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
                .build();

        assertThat(wire(event)).isEqualTo("d6" + ints(1, 2, 3, 4, 5, 6, 7, 8, 1, 9, 10));
    }

    @Test
    void gesture_shouldNameTheObjectFirst() {
        assertThat(wire(GestureShown.builder().handle(7).gesture(2).build())).isEqualTo("27" + ints(7, 2));
    }

    @Test
    void earthquake_shouldLastSeconds() {
        final EarthquakeFelt event = EarthquakeFelt.builder()
                .x(1)
                .y(2)
                .z(3)
                .intensity(20)
                .duration(Duration.ofSeconds(90))
                .build();

        assertThat(wire(event)).isEqualTo("d3" + ints(1, 2, 3, 20, 90, 0));
    }

    @ParameterizedTest(name = "{0}: kind {1}")
    @CsvSource({"ItemSound.quest_accept, 0", "BS02_A, 1", "Siege_Victory, 1", "SF_P_01, 1"})
    void sound_shouldBeOfTheKindThatTheClientHasTheFileAs(String file, int kind) {
        assertThat(wire(new SoundPlayed(file))).isEqualTo("9e" + ints(kind) + text(file) + ints(0, 0, 0, 0, 0, 0));
        assertThat(wire(new SoundPlayedAt(file, 7, 1, 2, 3)))
                .isEqualTo("9e" + ints(kind) + text(file) + ints(1, 7, 1, 2, 3, 0));
    }

    @Test
    void screenLine_shouldHoldTheStringOfTheClient_andItsParameters() {
        final NpcStringId line = NpcStringId.S1_YOU_CANNOT_HOPE_TO_DEFEAT_ME_WITH_YOUR_MEAGER_STRENGTH;
        final ScreenLineShown event = ScreenLineShown.of(line, Duration.ofSeconds(4), "A");

        assertThat(wire(event))
                .isEqualTo("fe3900" + ints(2, -1, 2, 0, 0, 0, 0, 0, 4_000, 0, line.getId()) + "41000000");
    }

    @Test
    void screenLine_shouldHoldAText_whereAndHowItIsShown() {
        final ScreenLineShown event = ScreenLineShown.of("A", Duration.ofSeconds(4));

        assertThat(wire(event)).isEqualTo("fe3900" + ints(2, -1, 2, 0, 0, 0, 0, 0, 4_000, 0, -1) + "41000000");
        assertThat(wire(event.at(Position.BOTTOM_RIGHT).fading().withEffect()))
                .isEqualTo("fe3900" + ints(1, -1, 8, 0, 0, 0, 0, 1, 4_000, 1, -1) + "41000000");
    }

    @Test
    void voice_shouldBeAThirdKind_andComeFromWhereItsListenerStands() {
        final Player listener = WorldTestObjects.player(7);
        when(listener.getX()).thenReturn(1);
        when(listener.getY()).thenReturn(2);
        when(listener.getZ()).thenReturn(3);
        final GameClient viewer = mock(GameClient.class);
        when(viewer.getPlayer()).thenReturn(listener);
        final String file = "tutorial_voice_026";

        assertThat(wire(new SoundPlayed(file), viewer)).isEqualTo("9e" + ints(2) + text(file) + ints(0, 0, 1, 2, 3, 0));
    }

    @Test
    void sound_shouldBeTheSameForEveryListener_butForAVoice() {
        final GameClient viewer = mock(GameClient.class);

        assertThat(MAPPERS.frameVariant(new SoundPlayed("BS02_A"), viewer)).isNotNull();
        assertThat(MAPPERS.frameVariant(new SoundPlayed("ItemSound.quest_accept"), viewer))
                .isNotNull();
        assertThat(MAPPERS.frameVariant(new SoundPlayed("tutorial_voice_026"), viewer))
                .isNull();
    }

    private static String text(String value) {
        return HexFormat.of().formatHex((value + "\0").getBytes(StandardCharsets.UTF_16LE));
    }

    private static String wire(ViewEvent event) {
        return wire(event, mock(GameClient.class));
    }

    private static String wire(ViewEvent event, GameClient viewer) {
        final ByteBuf frame = MAPPERS.serialize(event, viewer, UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return HexFormat.of().formatHex(ByteBufUtil.getBytes(frame, 2, frame.readableBytes() - 2));
        } finally {
            frame.release();
        }
    }

    private static String ints(int... values) {
        final StringBuilder hex = new StringBuilder();
        for (int value : values) {
            hex.append(HexFormat.of().toHexDigits(Integer.reverseBytes(value)));
        }
        return hex.toString();
    }
}
