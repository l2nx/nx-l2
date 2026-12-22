/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import org.junit.jupiter.api.Test;

class P557EffectsTest {
    @Test
    void ids_shouldNumberTheBitsOfEachMaskInItsRange() {
        final int common = AbnormalVisualEffect.DOT_BLEEDING.getMask()
                | AbnormalVisualEffect.STEALTH.getMask()
                | AbnormalVisualEffect.TURN_FLEE.getMask();
        final int special = AbnormalVisualEffect.INVINCIBILITY.getMask() | AbnormalVisualEffect.NAVIT_ADVENT.getMask();

        assertThat(P557Effects.ids(common, special, 0)).containsExactly(1, 21, 32, 33, 52);
    }

    @Test
    void ids_shouldLeaveOutTheEventEffectsTheClientHasUnderNoKnownId() {
        final int event = AbnormalVisualEffect.BR_AFRO_NORMAL.getMask()
                | AbnormalVisualEffect.BR_HEADPHONE.getMask()
                | AbnormalVisualEffect.BR_SOUL_AVATAR.getMask();

        assertThat(P557Effects.ids(0, 0, event)).containsExactly(37, 64);
    }
}
