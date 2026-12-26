/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pet.TamedBeasts.Beast;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TamedBeastsTest {
    private static final int COUGAR = 18870;
    private static final int GOLDEN_SPICE = 15474;

    @Test
    void tame_shouldBringTheBeast_andTellOfItOnceItIsReady() {
        final Player tamer = mock(Player.class);
        final Skill focus = mock(Skill.class);
        final Skill might = mock(Skill.class);
        final Beast cougar = Beast.builder()
                .npcId(COUGAR)
                .food(GOLDEN_SPICE)
                .name("Alpine Cougar of Focus")
                .abilities(List.of(new SkillHolder(focus), new SkillHolder(might)))
                .build();
        final List<Object> madeOf = new ArrayList<>();

        try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class);
                MockedConstruction<TamedBeast> beasts =
                        mockConstruction(TamedBeast.class, (_, creation) -> madeOf.addAll(creation.arguments()))) {
            WorldLoopExtension.runInPass(() -> new TamedBeasts().tame(tamer, new Location(10, 20, -30), cougar));

            assertThat(madeOf).containsExactly(COUGAR, tamer, GOLDEN_SPICE, 10, 20, -30, true);
            assertThat(beasts.constructed()).hasSize(1);
            final TamedBeast beast = beasts.constructed().getFirst();
            final InOrder order = inOrder(beast, DomainEvents.class);
            order.verify(beast).setName("Alpine Cougar of Focus");
            order.verify(beast).broadcastInfo();
            order.verify(beast).setRunning();
            order.verify(beast).addBeastSkill(focus);
            order.verify(beast).addBeastSkill(might);
            order.verify(events, () -> DomainEvents.publish(new BeastTamed(tamer)));
            order.verifyNoMoreInteractions();
        }
    }
}
