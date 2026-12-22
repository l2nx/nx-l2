/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.clan.enums.CrestType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class CrestPictureTest {
    private static byte[] uploaded(CrestType type) {
        final byte[] picture = CrestPictures.of(type);
        Arrays.fill(picture, 128, picture.length, (byte) 0xA5);
        return picture;
    }

    @ParameterizedTest
    @CsvSource({"PLEDGE, 256", "ALLY, 192", "PLEDGE_LARGE, 2176"})
    void picture_shouldBeTakenAsItIs(CrestType type, int bytes) {
        final byte[] uploaded = uploaded(type);

        assertThat(uploaded).hasSize(bytes);
        assertThat(CrestPicture.of(type, uploaded)).isEqualTo(uploaded);
    }

    @Test
    void header_shouldBeThatOfTheServer() {
        final byte[] expected = uploaded(CrestType.PLEDGE);
        final byte[] uploaded = expected.clone();
        Arrays.fill(uploaded, 20, 84, (byte) 1);
        Arrays.fill(uploaded, 88, 128, (byte) 1);

        assertThat(CrestPicture.of(CrestType.PLEDGE, uploaded)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "signature at 0, height at 12, width at 16, compression at 84: {0}")
    @ValueSource(ints = {0, 12, 16, 84})
    void upload_shouldBeNoPicture_whenItIsOfAnotherKind(int at) {
        final byte[] uploaded = uploaded(CrestType.PLEDGE);
        write(uploaded, at, 32);

        assertThat(CrestPicture.of(CrestType.PLEDGE, uploaded)).isNull();
    }

    @ParameterizedTest
    @EnumSource
    void upload_shouldBeNoPicture_whenItsLengthIsAnother(CrestType type) {
        final byte[] picture = uploaded(type);

        assertThat(Stream.of(0, 1, 127, 128, picture.length - 1, picture.length + 1)
                        .map(length -> CrestPicture.of(type, Arrays.copyOf(picture, length))))
                .containsOnlyNulls();
    }

    private static void write(byte[] into, int at, int value) {
        ByteBuffer.wrap(into).order(ByteOrder.LITTLE_ENDIAN).putInt(at, value);
    }
}
