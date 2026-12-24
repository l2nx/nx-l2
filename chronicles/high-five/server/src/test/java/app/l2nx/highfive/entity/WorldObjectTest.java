/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WorldObjectTest {

    static WorldObject objectWithId(int objectId) {
        return new WorldObject(objectId) {
            @Override
            public void sendInfo(Player player) {}
        };
    }

    @Nested
    class IsInWorldWith {
        @ParameterizedTest(name = "spawned {0} and {1}, instances 0 and {2}: {3}")
        @CsvSource({"true, true, 0, true", "false, true, 0, false", "true, false, 0, false", "true, true, 1, false"})
        void isInWorldWith_shouldAskForBothAndForTheInstance(
                boolean spawned, boolean otherSpawned, int otherInstance, boolean expected) {
            final WorldObject object = objectWithId(1);
            final WorldObject other = new WorldObject(2) {
                @Override
                public void sendInfo(Player player) {}

                @Override
                public int getInstanceId() {
                    return otherInstance;
                }
            };

            assertThat(WorldLoopExtension.callInPass(() -> {
                        object.setSpawned(spawned);
                        other.setSpawned(otherSpawned);
                        return object.isInWorldWith(other);
                    }))
                    .isEqualTo(expected);
        }
    }

    @Nested
    class HashCodeContract {

        @Test
        void hashCode_shouldMatch_whenObjectIdsEqual() {
            WorldObject first = objectWithId(268_435_456);
            WorldObject second = objectWithId(268_435_456);

            assertThat(first).isEqualTo(second);
            assertThat(first.hashCode()).isEqualTo(second.hashCode());
        }

        @Test
        void contains_shouldFindEqualInstance_whenHashSetHoldsOther() {
            Set<WorldObject> objects = new HashSet<>();
            objects.add(objectWithId(268_435_457));

            assertThat(objects.contains(objectWithId(268_435_457))).isTrue();
        }

        @Test
        void equals_shouldBeFalse_whenObjectIdsDiffer() {
            assertThat(objectWithId(1)).isNotEqualTo(objectWithId(2));
        }
    }

    @Nested
    class OwnershipCheck {
        @Test
        void toString_shouldNameTheObject_whenCalledOffTheLoop() {
            final WorldObject object = objectWithId(268_435_459);

            assertThat(object.toString()).contains("268435459");
        }
    }

    @Nested
    class Scripts {
        @Test
        void getScript_shouldReturnTheAddedScript_whenCalledOnTheLoop() {
            final WorldObject object = objectWithId(268_435_460);
            final String expected = "script";

            final String actual = WorldLoopExtension.callInPass(() -> {
                object.addScript(expected);
                return object.getScript(String.class);
            });

            assertThat(actual).isSameAs(expected);
        }

        @Test
        void getScript_shouldBeNull_whenNoScriptWasAdded() {
            final WorldObject object = objectWithId(268_435_461);

            final Object actual = WorldLoopExtension.callInPass(() -> object.getScript(String.class));

            assertThat(actual).isNull();
        }

        @Test
        void removeScript_shouldDropTheScript_whenCalledOnTheLoop() {
            final WorldObject object = objectWithId(268_435_462);

            final Object actual = WorldLoopExtension.callInPass(() -> {
                object.addScript("script");
                object.removeScript(String.class);
                return object.getScript(String.class);
            });

            assertThat(actual).isNull();
        }
    }
}
