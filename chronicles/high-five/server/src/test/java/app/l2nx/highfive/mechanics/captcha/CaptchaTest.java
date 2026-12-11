/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.captcha;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CaptchaTest {
    @Nested
    class CreateImageList {
        @Test
        void createImageList_shouldGiveEveryImageItsOwnTextAndId_whenBuiltOffTheLoop() {
            final Map<Integer, ImageData> actual = Captcha.getInstance().createImageList();

            final List<ImageData> images = List.copyOf(actual.values());
            assertThat(actual.keySet()).hasSize(1000).allMatch(index -> (index >= 0) && (index < 1000));
            assertThat(images).extracting(image -> image.captchaText).doesNotHaveDuplicates();
            assertThat(images).extracting(image -> image.captchaID).doesNotHaveDuplicates();
            assertThat(images).allMatch(image -> image.image != null);
        }
    }
}
