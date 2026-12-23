/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class TargetHandlerTest {
    private final TargetHandler handlers = new TargetHandler();

    @Test
    void requireEveryType_shouldNameTheTypesWithoutAHandler() {
        final Set<TargetType> all = EnumSet.allOf(TargetType.class);
        all.remove(TargetType.GROUND);

        WorldLoopExtension.runInPass(() -> {
            all.forEach(this::register);

            assertThatIllegalStateException()
                    .isThrownBy(handlers::requireEveryType)
                    .withMessageContaining("[GROUND]");

            register(TargetType.GROUND);
            assertThatNoException().isThrownBy(handlers::requireEveryType);
        });
    }

    private void register(TargetType type) {
        final ITargetTypeHandler handler = mock(ITargetTypeHandler.class);
        when(handler.getTargetType()).thenAnswer(_ -> type);
        try (MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class)) {
            scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
            handlers.registerHandler(handler);
        }
    }
}
