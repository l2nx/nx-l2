/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.skill.Skill;
import java.util.Objects;
import java.util.stream.Stream;

/** The two casts a player can have under way at once. */
public final class Casts {
    private Casts() {}

    public static boolean areUsingUp(Player player, Item item) {
        return of(player).anyMatch(skill -> skill.getItemConsumeId() == item.getId());
    }

    public static Stream<Skill> of(Player player) {
        final Skill cast = player.isCastingNow() && (player.getCurrentSkill() != null)
                ? player.getCurrentSkill().getSkill()
                : null;
        final Skill simultaneous = player.isCastingSimultaneouslyNow() ? player.getLastSimultaneousSkillCast() : null;
        return Stream.of(cast, simultaneous).filter(Objects::nonNull);
    }
}
