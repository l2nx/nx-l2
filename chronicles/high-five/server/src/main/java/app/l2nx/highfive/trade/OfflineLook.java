/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param changesNameColor whether the name gets another color
 * @param nameColor in hexadecimal, blue first, then green and red
 * @param visualEffects one of them by chance is shown on the character, nothing for none
 */
public record OfflineLook(
        @DefaultValue("true") boolean changesNameColor,

        @DefaultValue("808080") @NotNull @Pattern(regexp = "[0-9A-Fa-f]{6}")
        String nameColor,

        @DefaultValue List<AbnormalVisualEffect> visualEffects) {
    public int nameColorCode() {
        return Integer.parseInt(nameColor, 16);
    }
}
