/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill.targets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AffectLimitTest {
    private final Location centre = new Location(0, 0, 0);
    private final Creature selected = at(500);
    private final Creature far = at(300);
    private final Creature near = at(100);
    private final Creature middle = at(200);
    private final List<Creature> asked = new ArrayList<>();

    private Creature at(double distance) {
        final Creature creature = mock(Creature.class);
        when(creature.calculateDistance3D(centre)).thenReturn(distance);
        return creature;
    }

    private List<WorldObject> fill(int limit, Creature hidden) {
        final List<WorldObject> targets = new ArrayList<>(List.of(selected));
        AffectLimit.fill(targets, new ArrayList<>(List.of(far, near, middle)), limit, centre, candidate -> {
            asked.add(candidate);
            return candidate != hidden;
        });
        return targets;
    }

    @Test
    void fill_shouldTakeEverybodyInSight_withoutALimitOrWithinIt() {
        assertThat(fill(0, null)).containsExactly(selected, far, near, middle);
        assertThat(fill(4, near)).containsExactly(selected, far, middle);
    }

    @Test
    void fill_shouldKeepTheSelectedAndTakeTheNearest_whenThereAreMoreThanTheLimit() {
        assertThat(fill(3, null)).containsExactly(selected, near, middle);
    }

    @Test
    void fill_shouldCountOnlyThoseInSight() {
        assertThat(fill(3, near)).containsExactly(selected, middle, far);
    }

    @Test
    void fill_shouldAskForTheSightOfNoMoreThanItTakes() {
        fill(2, null);

        assertThat(asked).containsExactly(near);
    }
}
