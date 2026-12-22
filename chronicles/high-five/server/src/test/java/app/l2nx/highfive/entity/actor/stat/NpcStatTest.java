/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.stat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NpcStatTest {
    private static final int CROSSBOW = 280;

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @ParameterizedTest(name = "weapon {0}")
    @ValueSource(ints = {0, CROSSBOW})
    void getPhysicalAttackRange_shouldBeThatOfTheTemplate_alsoWithAWeapon(int weapon) {
        // As NPC 35012, a mercenary with a crossbow.
        final NpcTemplate template = new NpcTemplate(
                new StatSet(Map.of("id", 35_012, "baseHpMax", 1_000, "baseAtkRange", 1_100, "rhandId", weapon)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(CROSSBOW)).thenReturn(mock(Weapon.class));

        final int actual;
        try (MockedStatic<ItemData> data = mockStatic(ItemData.class)) {
            data.when(ItemData::getInstance).thenReturn(items);
            actual = WorldLoopExtension.callInPass(() -> new Npc(template) {}.getPhysicalAttackRange());
        }

        assertThat(actual).isEqualTo(1_100);
    }
}
