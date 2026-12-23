/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.skill.CastPoint;
import app.l2nx.highfive.world.view.PlaceView;
import java.time.Duration;
import lombok.Builder;

/**
 * A creature begins to cast. A skill shown without a cast is {@link SkillAnimationPlayed}.
 *
 * @param skillLevel above 100 for an enchanted skill: the route in hundreds and the enchant level
 * @param time zero for a skill that works at once
 * @param point where on the ground it is cast, {@code null} for a skill that is not
 */
@Builder(toBuilder = true)
public record CastStarted(
        int handle,
        PlaceView place,
        int targetHandle,
        PlaceView targetPlace,
        int skillId,
        int skillLevel,
        Duration time,
        Duration cooldown,
        CastPoint point)
        implements ViewEvent, CrowdEvent {
    /** @param point {@code null} for a skill that is not cast on the ground */
    public static CastStarted of(
            Creature caster, WorldObject target, Skill skill, int millis, int cooldownMillis, CastPoint point) {
        return builder()
                .handle(caster.getObjectId())
                .place(new ObjectPlace(caster))
                .targetHandle(target.getObjectId())
                .targetPlace(new ObjectPlace(target))
                .skillId(skill.getDisplayId())
                .skillLevel(skill.getDisplayLevel())
                .time(Duration.ofMillis(millis))
                .cooldown(Duration.ofMillis(cooldownMillis))
                .point(point)
                .build();
    }

    @Override
    public Kind crowdKind() {
        return Kind.CAST;
    }
}
