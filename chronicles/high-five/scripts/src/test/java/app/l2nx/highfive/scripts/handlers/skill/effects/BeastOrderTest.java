/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BeastOrderTest {
    private final Player owner = player();
    private final CreatureAI mind = mock(CreatureAI.class);
    private final TamedBeast beast = beastOf(owner);

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.asPlayer()).thenReturn(player);
        return player;
    }

    private TamedBeast beastOf(Player master) {
        final TamedBeast tamed = mock(TamedBeast.class);
        when(tamed.getOwner()).thenReturn(master);
        when(tamed.getAI()).thenReturn(mind);
        when(tamed.useAbility()).thenReturn(true);
        when(tamed.deleteMe()).thenReturn(true);
        return tamed;
    }

    private void order(String order, Creature target) {
        final StatSet template = new StatSet();
        template.set("name", "BeastOrder");
        final StatSet params = new StatSet();
        params.set("order", order);
        WorldLoopExtension.runInPass(() -> new BeastOrder(null, null, template, params).onStart(owner, target, null));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"ACCOMPANY, 1, 0, 0", "USE_ABILITY, 0, 1, 0", "RELEASE, 0, 0, 1"})
    void beast_shouldDoWhatItsOwnerSays(String order, int follows, int casts, int leaves) {
        order(order, beast);

        verify(mind, times(follows)).setIntentionFollow(owner);
        verify(beast, times(casts)).useAbility();
        verify(beast, times(leaves)).deleteMe();
        verify(owner, never()).tell(any(MessageKey.class));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"ACCOMPANY", "USE_ABILITY", "RELEASE"})
    void beastOfAnother_shouldNotListen(String order) {
        final TamedBeast foreign = beastOf(player());

        order(order, foreign);

        verify(mind, never()).setIntentionFollow(any());
        verify(foreign, never()).useAbility();
        verify(foreign, never()).deleteMe();
        verify(owner).tell(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
    }

    @Test
    void owner_shouldReadThatTheTargetIsWrong_whenItIsNoBeast_orKnowsNothing() {
        when(beast.useAbility()).thenReturn(false);

        order("RELEASE", mock(Monster.class));
        order("USE_ABILITY", beast);

        verify(owner, times(2)).tell(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
    }

    /** Whatever the whip points at. */
    @Test
    void releaseAll_shouldFreeEveryBeastOfTheOwner() {
        final TamedBeast second = beastOf(owner);
        when(owner.getTrainedBeasts()).thenReturn(List.of(beast, second));

        order("RELEASE_ALL", owner);

        verify(beast).deleteMe();
        verify(second).deleteMe();
        verify(owner, never()).tell(any(MessageKey.class));
    }

    @Test
    void releaseAll_shouldDoNothing_forWhoHasNoBeast() {
        when(owner.getTrainedBeasts()).thenReturn(null);

        order("RELEASE_ALL", owner);

        verify(owner, never()).tell(any(MessageKey.class));
    }
}
