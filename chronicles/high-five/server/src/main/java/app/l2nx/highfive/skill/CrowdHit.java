/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * A skill that reaches a crowd. Whom it hits is decided at once, but thousands who die in one pass would stop the world, so each has a turn of
 * its own, the nearest first. The hit has landed: whoever walks away is hit all the same, and also when the caster has died since.
 */
final class CrowdHit {
    /** So many who die at once take a small part of a pass; most area skills have a lower limit. */
    static final int AT_ONCE = 20;

    /** Further than a jump of a skill; whoever got there faster than it runs was teleported. */
    private static final int JUMP = 1_000;

    private final Creature caster;
    private final Skill skill;
    private final Set<ShotType> shots = EnumSet.noneOf(ShotType.class);

    private CrowdHit(Creature caster, Skill skill) {
        this.caster = caster;
        this.skill = skill;
        for (ShotType shot : ShotType.values()) {
            if (caster.isChargedShot(shot)) {
                shots.add(shot);
            }
        }
    }

    static void land(Creature caster, Skill skill, List<WorldObject> targets) {
        for (WorldObject target : targets) {
            if (target.isCreature() && Hits.isCursed(caster, skill, target.asCreature())) {
                return;
            }
        }
        final CrowdHit hit = new CrowdHit(caster, skill);
        // By now, or its next blow would be charged or not as the turns fall.
        skill.spendShots(caster);
        MassWork.begin(Kind.HIT, () -> {
            // All are noted before the first turn, which may kill or move the next one.
            for (Target target : hit.nearestFirst(targets)) {
                MassWork.run(Kind.HIT, target.struck.controller(), () -> hit.reach(target));
            }
            MassWork.run(Kind.HIT, () -> hit.end(targets));
        });
    }

    private List<Target> nearestFirst(List<WorldObject> targets) {
        return targets.stream()
                .filter(Damageable.class::isInstance)
                .map(target -> new Target((Damageable) target, caster.calculateDistance2D(target)))
                .sorted(Comparator.comparingDouble(target -> target.distance))
                .toList();
    }

    private void reach(Target target) {
        if (hasLeft() || target.isLost(caster, skill)) {
            return;
        }
        final Damageable struck = target.struck;
        Hits.beginAt(caster, skill, struck);
        withItsShots(() -> skill.activateAt(caster, struck, true));
        Hits.answer(caster, skill, struck);
        Hits.provoke(caster, skill, struck);
    }

    private void end(List<WorldObject> targets) {
        if (hasLeft()) {
            return;
        }
        if (!caster.isDead()) {
            skill.activateAtSelf(caster);
            skill.endWithSuicide(caster);
        }
        Hits.flagAgainstRaid(caster, skill, targets);
        Hits.showToNpcs(caster, skill, targets);
    }

    /** A player on its way to a village is out of the world for a moment, but not out of the game. */
    private boolean hasLeft() {
        return caster instanceof Player player ? !player.isOnline() : !caster.isSpawned();
    }

    private void withItsShots(Runnable work) {
        final Set<ShotType> now = EnumSet.noneOf(ShotType.class);
        for (ShotType shot : ShotType.values()) {
            if (caster.isChargedShot(shot)) {
                now.add(shot);
            }
            caster.setChargedShot(shot, shots.contains(shot));
        }
        try {
            work.run();
        } finally {
            for (ShotType shot : ShotType.values()) {
                caster.setChargedShot(shot, now.contains(shot));
            }
        }
    }

    /** As the hit found it. */
    private static final class Target {
        private final Damageable struck;
        // From the caster. Kept, for a crowd of thousands is compared tens of thousands of times.
        private final double distance;
        private final int instance;
        private final int x;
        private final int y;
        private final boolean dead;
        private final boolean atPeace;
        private final long hitAt = ClockBridge.gameMillis();

        private Target(Damageable struck, double distance) {
            this.struck = struck;
            this.distance = distance;
            instance = struck.getInstanceId();
            x = struck.getX();
            y = struck.getY();
            dead = struck.isDead();
            atPeace = struck.isInsideZone(ZoneId.PEACE);
        }

        private boolean wasTeleported() {
            if (!(struck instanceof Creature creature)) {
                return false;
            }
            final double seconds = (ClockBridge.gameMillis() - hitAt) / 1_000.0;
            return struck.calculateDistance2D(x, y, 0)
                    > (JUMP + (seconds * creature.getStat().getRunSpeed()));
        }

        private boolean isLost(Creature caster, Skill skill) {
            return !struck.isSpawned()
                    || (struck.getInstanceId() != instance)
                    || (struck.isDead() != dead)
                    // Its death by another begins with the pieces that wait for it: the kill is not ours.
                    || (!dead && (struck.getCurrentHp() < 0.5))
                    || wasTeleported()
                    || (skill.hasNegativeEffect()
                            && caster.isPlayable()
                            && !atPeace
                            && struck.isInsideZone(ZoneId.PEACE));
        }
    }
}
