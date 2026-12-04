/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

@Execution(ExecutionMode.SAME_THREAD)
class GeneralConfigTest {
    private static final int GIFT = 22187;

    private int previousGift;

    @BeforeEach
    void setGift() {
        previousGift = GeneralConfig.ALT_BIRTHDAY_GIFT;
        GeneralConfig.ALT_BIRTHDAY_GIFT = GIFT;
    }

    @AfterEach
    void restoreGift() {
        GeneralConfig.ALT_BIRTHDAY_GIFT = previousGift;
    }

    @Nested
    class CheckBirthdayGift {
        @Test
        void checkBirthdayGift_shouldPass_whenTheTemplateExists() {
            assertThatCode(() -> GeneralConfig.checkBirthdayGift(itemTemplateId -> itemTemplateId == GIFT))
                    .doesNotThrowAnyException();
        }
    }
}
