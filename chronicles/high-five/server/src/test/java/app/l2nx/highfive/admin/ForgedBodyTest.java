/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ForgedBodyTest {
    private final ForgedBody body = new ForgedBody();

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
        "c, 0xFE, fe",
        "C, -1, ff",
        "h, 0x1A2, a201",
        "d, 0xFFFFFFFF, ffffffff",
        "d, -2, feffffff",
        "q, -2, feffffffffffffff",
        "f, 1.5, 000000000000f83f",
        "s, Al, 41006c000000",
        "s, , 0000",
        "b, 0aFF, 0aff",
        "x, 0aFF, 0aff"
    })
    void put_shouldWriteTheFieldAsTheClientReadsIt(char type, String value, String bytes) {
        body.put(type, value);

        assertThat(HexFormat.of().formatHex(body.toBytes())).isEqualTo(bytes);
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"c, 256", "c, -129", "h, 65536", "d, 0x100000000", "d, many", "f, many", "b, 0", "z, 1"})
    void put_shouldRefuseWhatIsNotOfTheType(char type, String value) {
        assertThatIllegalArgumentException().isThrownBy(() -> body.put(type, value));
    }

    @Test
    void put_shouldRefuseAPacketThatIsTooLong() {
        body.put('b', "00".repeat(8_192));

        assertThatIllegalArgumentException().isThrownBy(() -> body.put('c', "0"));
    }
}
