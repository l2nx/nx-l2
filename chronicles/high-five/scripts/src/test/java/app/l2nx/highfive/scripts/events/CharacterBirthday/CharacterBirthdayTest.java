/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.CharacterBirthday;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CharacterBirthdayTest {
    private static final int GATEKEEPER = 30006;
    private static final int ALEGRIA = 32600;
    private static final int EXPLORER_HAT = 10250;
    private static final int BIRTHDAY_HAT = 21594;

    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final Death death = mock(Death.class);
    private final ScriptPlay play =
            new ScriptPlay(new CharacterBirthday(bag, spawns, mock(Timers.class, RETURNS_DEEP_STUBS), death));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void alegria_shouldBeBusyForTheFourth_untilOneOfThreeIsGone() {
        final List<Npc> called = new ArrayList<>();
        when(player.getX()).thenReturn(5_000);
        when(spawns.spawn(eq(ALEGRIA), any(), anyInt(), anyBoolean(), anyBoolean()))
                .thenAnswer(_ -> {
                    called.add(play.npc(ALEGRIA));
                    return called.getLast();
                });

        for (int call = 0; call < 4; call++) {
            play.talk(player, GATEKEEPER);
        }
        verify(spawns, times(3)).spawn(eq(ALEGRIA), any(), anyInt(), anyBoolean(), anyBoolean());
        assertThat(play.pagesOf(player)).containsExactly("busy.htm");

        when(called.getFirst().isDecayed()).thenReturn(true);
        play.talk(player, GATEKEEPER);
        verify(spawns, times(4)).spawn(eq(ALEGRIA), any(), anyInt(), anyBoolean(), anyBoolean());
    }

    @Test
    void change_shouldGiveTheBirthdayHatForTheOther_andSendAlegriaAway() {
        bag.with(EXPLORER_HAT, 2);
        final Npc alegria = play.npc(ALEGRIA);

        play.click(player, alegria, "change");

        assertThat(bag.content()).isEqualTo(Map.of(EXPLORER_HAT, 1L, BIRTHDAY_HAT, 1L));
        verify(death).kill(alegria, player);
    }

    @Test
    void change_shouldKeepAlegria_whenThePlayerHasNoHat() {
        play.click(player, ALEGRIA, "change");

        assertThat(bag.content()).isEmpty();
        verify(death, never()).kill(any(), any());
    }
}
