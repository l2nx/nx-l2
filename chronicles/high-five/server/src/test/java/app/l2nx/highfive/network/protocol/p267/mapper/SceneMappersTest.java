/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenLineShown.Position;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.message.view.VoicePlayed;
import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;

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

    @Test
    void sound_shouldHoldTheFile() {
        assertThat(wire(new SoundPlayed("A"))).isEqualTo("9e" + ints(0) + "41000000" + ints(0, 0, 0, 0, 0, 0));
    }

    @Test
    void music_shouldBeAnotherKindOfSound() {
        assertThat(wire(new MusicPlayed("A"))).isEqualTo("9e" + ints(1) + "41000000" + ints(0, 0, 0, 0, 0, 0));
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
    void soundOfAnObject_shouldHoldTheObjectAndThePlace() {
        assertThat(wire(new SoundPlayedAt(true, "A", 7, 1, 2, 3)))
                .isEqualTo("9e" + ints(1) + "41000000" + ints(1, 7, 1, 2, 3, 0));
        assertThat(wire(new SoundPlayedAt(false, "A", 7, 1, 2, 3)))
                .isEqualTo("9e" + ints(0) + "41000000" + ints(1, 7, 1, 2, 3, 0));
    }

    @Test
    void voice_shouldBeAThirdKindOfSound() {
        assertThat(wire(new VoicePlayed("A", 1, 2, 3))).isEqualTo("9e" + ints(2) + "41000000" + ints(0, 0, 1, 2, 3, 0));
    }

    private static String wire(ViewEvent event) {
        final ByteBuf frame = MAPPERS.serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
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
