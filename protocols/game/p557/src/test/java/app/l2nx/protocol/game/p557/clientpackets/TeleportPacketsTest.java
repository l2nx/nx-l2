/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.GoldenBytes.written;
import static app.l2nx.codec.test.WireHex.d;
import static app.l2nx.codec.test.WireHex.h;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Frames captured from an Essence 557 client. */
class TeleportPacketsTest {
    private static final String USER_BOOKMARK = "d04e00";

    @Nested
    class ExUserBookmarkCodec {
        @Test
        void requestBookMarkSlotInfo_shouldMatchTheCapturedFrame() {
            final String captured = "d04e0000000000";

            final ExUserBookmark actual = read(captured.substring(6), ExUserBookmark::decode);

            assertThat(actual).isEqualTo(RequestBookMarkSlotInfo.INSTANCE);
            assertThat(written(actual::encode)).isEqualTo(captured);
        }

        @Test
        void requestTeleportBookMark_shouldMatchTheMobiusLayout_notVerifiedAgainstACapture() {
            final String frame = USER_BOOKMARK + d(4) + d(3);

            final ExUserBookmark actual = read(frame.substring(6), ExUserBookmark::decode);

            assertThat(actual).isEqualTo(new RequestTeleportBookMark(3));
            assertThat(written(actual::encode)).isEqualTo(frame);
        }

        @Test
        void decode_shouldReturnNull_whenTheSubIdHasNoRecord() {
            final String saveFrame =
                    "d04e0001000000170435043c043b0438042000210432043504420430040000010000004b04320430043f040000";

            assertThat(read(saveFrame.substring(6), ExUserBookmark::decode)).isNull();
        }
    }

    @Nested
    class RequestTargetCanceldCodec {
        @Test
        void requestTargetCanceld_shouldMatchTheMobiusLayout_notVerifiedAgainstACapture() {
            final String frame = "48" + h(1);

            final RequestTargetCanceld actual = read(frame.substring(2), RequestTargetCanceld::decode);

            assertThat(actual).isEqualTo(new RequestTargetCanceld(true));
            assertThat(written(actual::encode)).isEqualTo(frame);
        }
    }

    @Nested
    class ValidatePositionCodec {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "during a cast,596f440000cbb70000cacfffff000000000000000000,17519,47051,-12342,0",
            "walking,5988450000ccb80000cacfffffdf0600000000000000,17800,47308,-12342,1759"
        })
        void validatePosition_shouldMatchTheCapturedFrame(
                String frame, String captured, int x, int y, int z, int heading) {
            final ValidatePosition actual = read(captured.substring(2), ValidatePosition::decode);

            assertThat(actual)
                    .isEqualTo(ValidatePosition.builder()
                            .x(x)
                            .y(y)
                            .z(z)
                            .heading(heading)
                            .vehicleId(0)
                            .build());
            assertThat(written(actual::encode)).isEqualTo(captured);
        }
    }
}
