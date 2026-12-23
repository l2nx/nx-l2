/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class IdentityRegistryTest {
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));

    /** A resize copies the whole map in the thread that adds an entry, the world loop. */
    @Nested
    class Construct {
        @Test
        void constructor_shouldGiveBothMapsRoomForTheExpectedEntities_soThatTheyNeverGrow() throws Exception {
            final int expected = 50_000;
            final IdentityRegistry sized =
                    new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)), expected);
            sized.handleOf(EntityIds.next());
            final int handles = tableLength(sized, "handles");
            final int ids = tableLength(sized, "ids");

            for (int i = 1; i < expected; i++) {
                sized.handleOf(EntityIds.next());
            }

            assertThat(tableLength(sized, "handles")).isEqualTo(handles);
            assertThat(tableLength(sized, "ids")).isEqualTo(ids);
        }

        private int tableLength(IdentityRegistry registry, String name) throws ReflectiveOperationException {
            final Field map = IdentityRegistry.class.getDeclaredField(name);
            map.setAccessible(true);
            final Field table = ConcurrentHashMap.class.getDeclaredField("table");
            table.setAccessible(true);
            return ((Object[]) table.get(map.get(registry))).length;
        }
    }

    @Nested
    class HandleOf {
        @Test
        void handleOf_shouldReturnSameHandle_forSameId() {
            final UUID id = EntityIds.next();

            assertThat(registry.handleOf(id)).isEqualTo(registry.handleOf(id));
        }

        @Test
        void handleOf_shouldReturnDifferentHandles_forDifferentIds() {
            assertThat(registry.handleOf(EntityIds.next())).isNotEqualTo(registry.handleOf(EntityIds.next()));
        }
    }

    @Nested
    class IdOf {
        @Test
        void idOf_shouldReturnLoadedId() {
            final UUID id = EntityIds.next();
            final int handle = registry.handleOf(id);

            assertThat(registry.assignId(handle)).isEqualTo(id);
        }

        @Test
        void idOf_shouldAssignStableId_toNewEntity() {
            final int handle = registry.allocateTransient();

            final UUID id = registry.assignId(handle);

            assertThat(registry.assignId(handle)).isEqualTo(id);
            assertThat(registry.handleOf(id)).isEqualTo(handle);
        }
    }

    @Nested
    class FindHandle {
        @Test
        void findHandle_shouldReturnHandle_whenEntityLoaded() {
            final UUID id = EntityIds.next();
            final int handle = registry.handleOf(id);

            assertThat(registry.findHandle(id)).hasValue(handle);
        }

        @Test
        void findHandle_shouldBeEmpty_whenEntityNeverLoaded() {
            assertThat(registry.findHandle(EntityIds.next())).isEmpty();
        }
    }

    /** Two objects of one entity for a while: the newer handle outlives the release of the older one. */
    @Nested
    class RenewHandle {
        private final UUID id = EntityIds.next();
        private final int first = registry.handleOf(id);
        private final int second = registry.renewHandle(id);

        @Test
        void renewHandle_shouldResolveBothHandlesToTheId() {
            assertThat(second).isNotEqualTo(first);
            assertThat(registry.assignId(first)).isEqualTo(id);
            assertThat(registry.assignId(second)).isEqualTo(id);
            assertThat(registry.handleOf(id)).isEqualTo(second);
        }

        @Test
        void release_shouldKeepTheNewHandle_whenTheOldOneIsReleased() {
            registry.release(first);

            assertThat(registry.findId(first)).isEmpty();
            assertThat(registry.assignId(second)).isEqualTo(id);
            assertThat(registry.handleOf(id)).isEqualTo(second);
        }

        @Test
        void release_shouldForgetTheId_whenBothHandlesAreReleased() {
            registry.release(second);
            registry.release(first);

            assertThat(registry.findHandle(id)).isEmpty();
            assertThat(registry.findId(first)).isEmpty();
            assertThat(registry.findId(second)).isEmpty();
        }
    }

    @Nested
    class Release {
        @Test
        void release_shouldForgetMapping() {
            final UUID id = EntityIds.next();
            final int handle = registry.handleOf(id);

            registry.release(handle);

            assertThat(registry.findId(handle)).isEmpty();
            assertThat(registry.findHandle(id)).isEmpty();
            assertThat(registry.handleOf(id)).isNotEqualTo(handle);
        }
    }
}
