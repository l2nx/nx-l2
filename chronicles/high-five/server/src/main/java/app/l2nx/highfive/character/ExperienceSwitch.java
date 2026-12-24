/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** A player may refuse the experience they earn, to stay at a level. The refusal is kept until the player takes it back. */
public final class ExperienceSwitch {
    private static final ComponentKey<ExperienceRefused> EXPERIENCE_REFUSED = ComponentKey.of(ExperienceRefused.class);

    private ExperienceSwitch() {}

    public static boolean isOff(Player player) {
        return EXPERIENCE_REFUSED.get(player) != null;
    }

    public static void turnOff(Player player) {
        EXPERIENCE_REFUSED.attach(player, new ExperienceRefused());
    }

    public static void turnOn(Player player) {
        EXPERIENCE_REFUSED.detach(player);
    }

    private record ExperienceRefused() {}
}
