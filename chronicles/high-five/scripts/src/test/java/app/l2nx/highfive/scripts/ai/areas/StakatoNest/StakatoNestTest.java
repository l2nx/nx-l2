/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.StakatoNest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class StakatoNestTest {
    private static final int CANNIBAL = 22_625;
    private static final int COCOON = 18_793;
    private static final int CHIEF = 25_667;
    private static final int CAPTAIN = 22_629;
    private static final int NURSE = 22_630;
    private static final int ENRAGED_NURSE = 22_631;
    private static final int BABY = 22_632;
    private static final int GROWTH_ACCELERATOR = 2_905;
    private static final int EATING_FOLLOWER = 4_484;

    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Items items = mock(Items.class);
    private final Parties parties = mock(Parties.class);
    private final Spawns spawns = mock(Spawns.class);

    @Test
    void nurse_shouldChangeOnce_whenTwoPlayersKillHerYoung() {
        try (ScriptPlay play = play()) {
            final Attackable nurse = play.npc(NURSE);
            final Attackable baby = play.npc(BABY);
            when(spawns.leaderOf(baby)).thenReturn(nurse);

            play.kill(play.player(), baby);
            play.kill(play.player(), baby);
            play.pass(Duration.ofSeconds(5));

            verify(spawns, times(1)).spawn(eq(ENRAGED_NURSE), any(), eq(0), eq(false), eq(true));
            verify(spawns, times(1)).despawn(nurse);
        }
    }

    @ParameterizedTest(name = "dead already: {0}")
    @ValueSource(booleans = {true, false})
    void cocoon_shouldHatchAChief_onlyWhileItLives(boolean dead) {
        try (ScriptPlay play = play()) {
            final Attackable cocoon = play.npc(COCOON);
            when(cocoon.isDead()).thenReturn(dead);
            final Skill accelerator = mock(Skill.class);
            when(accelerator.getId()).thenReturn(GROWTH_ACCELERATOR);

            play.cast(play.player(), cocoon, accelerator);

            verify(spawns, times(dead ? 0 : 1)).spawn(eq(CHIEF), any(), anyInt(), anyBoolean(), anyBoolean());
        }
    }

    @Test
    void cannibal_shouldHealItselfByItsFollower_andNotItsEnemy() {
        try (ScriptPlay play = play()) {
            final Player enemy = play.player();
            final Attackable cannibal = play.npc(CANNIBAL);
            when(cannibal.getMaxHp()).thenReturn(1_000);
            when(cannibal.getCurrentHp()).thenReturn(299.0);
            final Attackable follower = play.npc(BABY);
            when(follower.getMaxHp()).thenReturn(1_000);
            when(follower.getCurrentHp()).thenReturn(301.0);
            doReturn(List.of(follower)).when(spawns).minionsOf(cannibal);

            for (int blow = 0; blow < 200; blow++) {
                play.attack(enemy, cannibal, false);
            }

            verify(casting, atLeastOnce())
                    .cast(eq(cannibal), eq(cannibal), argThat(skill -> skill.getSkillId() == EATING_FOLLOWER));
            verify(casting, never()).cast(any(), eq(enemy), any());
            verify(death, atLeastOnce()).kill(follower, follower);
        }
    }

    @Test
    void chief_shouldRewardThePartyThatIsThere() {
        try (ScriptPlay play = play()) {
            final Player killer = play.player();
            final Player near = play.player();
            final Player far = play.player();
            when(far.getX()).thenReturn(100_000);
            when(parties.partyOf(killer)).thenReturn(List.of(killer, near, far));

            play.kill(killer, CHIEF);

            verify(items).give(eq(killer), anyInt(), eq(1L));
            verify(items).give(eq(near), anyInt(), eq(1L));
            verify(items, never()).give(eq(far), anyInt(), anyLong());
        }
    }

    @Test
    void nurse_shouldBeAvengedByThree_whereHerYoungStands() {
        try (ScriptPlay play = play()) {
            final Attackable nurse = play.npc(NURSE);
            final Attackable baby = play.npc(BABY);
            final Location place = new Location(1, 2, 3);
            when(baby.getLocation()).thenReturn(place);
            doReturn(List.of(baby)).when(spawns).minionsOf(nurse);

            play.kill(play.player(), nurse);

            verify(spawns, times(3)).spawn(CAPTAIN, place, 0, false, true);
        }
    }

    private ScriptPlay play() {
        return new ScriptPlay(
                new StakatoNest(casting, death, items, mock(NpcAi.class), parties, spawns, ScriptPlay.timers()));
    }
}
