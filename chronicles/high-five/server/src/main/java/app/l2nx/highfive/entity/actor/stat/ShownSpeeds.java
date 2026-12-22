/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.stat;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.stats.MoveType;
import app.l2nx.highfive.mechanics.stats.Stat;
import java.util.Set;

/** The speeds as a client is told them, in whole units: the order of the same modifiers changes the last digits. */
record ShownSpeeds(long run, long walk, long swim, int attack, int cast) {
    static ShownSpeeds of(Creature creature) {
        return new ShownSpeeds(
                speed(creature, MoveType.RUN),
                speed(creature, MoveType.WALK),
                speed(creature, MoveType.FAST_SWIM),
                (int) creature.getPAtkSpd(),
                creature.getMAtkSpd());
    }

    private static long speed(Creature creature, MoveType type) {
        return Math.round(creature.calcStat(Stat.MOVE_SPEED, creature.getStat().getBaseMoveSpeed(type), null, null));
    }

    /** Takes the speeds out of the changed stats that are what they were. */
    void dropUnchanged(Creature creature, Set<Stat> changed) {
        final ShownSpeeds now = of(creature);
        if (run == now.run && walk == now.walk && swim == now.swim) {
            changed.remove(Stat.MOVE_SPEED);
        }
        if (attack == now.attack) {
            changed.remove(Stat.POWER_ATTACK_SPEED);
        }
        if (cast == now.cast) {
            changed.remove(Stat.MAGIC_ATTACK_SPEED);
        }
    }
}
