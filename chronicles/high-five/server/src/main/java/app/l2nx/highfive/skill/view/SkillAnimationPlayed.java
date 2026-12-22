/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.world.view.PlaceView;
import java.time.Duration;
import lombok.Builder;

/**
 * The picture of a skill without a cast: a potion, a soulshot, a cubic, a scene.
 *
 * @param time how long the creature makes the gesture, zero for the flash alone
 */
@Builder(toBuilder = true)
public record SkillAnimationPlayed(
        int handle,
        PlaceView place,
        int targetHandle,
        PlaceView targetPlace,
        int skillId,
        int skillLevel,
        Duration time)
        implements ViewEvent, CrowdEvent {
    /** The flash alone, on the creature itself. */
    public static SkillAnimationPlayed of(Creature creature, int skillId, int skillLevel) {
        return of(creature, skillId, skillLevel, 0);
    }

    /** On the creature itself. */
    public static SkillAnimationPlayed of(Creature creature, int skillId, int skillLevel, int millis) {
        return of(creature, creature, skillId, skillLevel, millis);
    }

    public static SkillAnimationPlayed of(
            Creature creature, WorldObject target, int skillId, int skillLevel, int millis) {
        return new SkillAnimationPlayed(
                creature.getObjectId(),
                new ObjectPlace(creature),
                target.getObjectId(),
                new ObjectPlace(target),
                skillId,
                skillLevel,
                Duration.ofMillis(millis));
    }

    @Override
    public Kind crowdKind() {
        return Kind.ANIMATION;
    }
}
