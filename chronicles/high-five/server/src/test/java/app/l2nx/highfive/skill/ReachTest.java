/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReachTest {
    private final WorldObject centre = mock(WorldObject.class);
    private final Map<WorldObject, Double> distances = new HashMap<>();
    private final WorldObject far = at(300);
    private final WorldObject near = at(100);
    private final WorldObject between = at(200);
    private final List<WorldObject> inRange = List.of(far, near, between);

    @BeforeEach
    void measure() {
        distances.forEach(
                (object, distance) -> when(object.calculateDistance3D(centre)).thenReturn(distance));
    }

    @Test
    void fill_shouldTakeEverybody_whenThereIsNoLimit() {
        assertThat(reached(0, null, _ -> true)).containsExactly(far, near, between);
    }

    @Test
    void fill_shouldTakeTheNearest_whenThereAreMoreThanTheLimit() {
        assertThat(reached(2, null, _ -> true)).containsExactly(near, between);
    }

    @Test
    void fill_shouldTakeTheSelectedOneFirst_howeverFarItIs() {
        assertThat(reached(2, far, _ -> true)).containsExactly(far, near);
    }

    @Test
    void fill_shouldFillTheLimitWithTheNext_whenANearerOneDoesNotCount() {
        assertThat(reached(2, null, object -> object != near)).containsExactly(between, far);
    }

    @Test
    void fill_shouldAskNobodyBeyondTheLimit() {
        final List<WorldObject> asked = new ArrayList<>();

        reached(1, null, asked::add);

        assertThat(asked).containsExactly(near);
    }

    @Test
    void fill_shouldCountThoseThatAreCertainAlready() {
        final WorldObject aim = mock(WorldObject.class);
        final List<WorldObject> targets = new ArrayList<>(List.of(aim));

        Reach.fill(targets, centre, inRange, 2, null, _ -> true);
        assertThat(targets).containsExactly(aim, near);

        Reach.fill(targets, centre, inRange, 2, null, _ -> true);
        assertThat(targets).containsExactly(aim, near);
    }

    @Test
    void fillByRank_shouldTakeTheNearest_ofThoseWithTheSameRank() {
        final List<WorldObject> targets = new ArrayList<>();

        Reach.fillByRank(targets, centre, List.of(between, near, far), 2, object -> object == far ? 0 : 1, _ -> true);

        assertThat(targets).containsExactly(far, near);
    }

    private List<WorldObject> reached(int limit, WorldObject selected, Predicate<WorldObject> counts) {
        final List<WorldObject> targets = new ArrayList<>();
        Reach.fill(targets, centre, inRange, limit, selected, counts);
        return targets;
    }

    private WorldObject at(double distance) {
        final WorldObject object = mock(WorldObject.class);
        distances.put(object, distance);
        return object;
    }
}
