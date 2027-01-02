/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Frintezza;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.atMost;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScarletVanHalishaTest {
    private static final int FIRST_SHAPE = 29_046;
    private static final int SECOND_SHAPE = 29_047;
    private static final int CAST_RANGE = 150;
    private static final Duration BETWEEN_TWO_ACTS = Duration.ofMillis(500);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Neighbours neighbours = mock(Neighbours.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final List<Player> raid = new ArrayList<>();
    private MockedStatic<SkillData> skillData;
    private MockedStatic<World> world;
    private ScarletVanHalisha scarlet;

    @BeforeEach
    void setUp() {
        final Skill skill = mock(Skill.class);
        when(skill.getCastRange()).thenReturn(CAST_RANGE);
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenReturn(skill);
        skillData = mockStatic(SkillData.class);
        skillData.when(SkillData::getInstance).thenReturn(skills);
        world = mockStatic(World.class);
        when(neighbours.canSee(any(), any())).thenReturn(true);
        scarlet = new ScarletVanHalisha(ScriptPlay.timers(), neighbours, movements, ai, casting);
    }

    @AfterEach
    void close() {
        world.close();
        skillData.close();
    }

    private Player raiderAt(int x) {
        final Player player = mock(Player.class);
        final int handle = 100 + raid.size();
        when(player.getX()).thenReturn(x);
        when(player.getObjectId()).thenReturn(handle);
        world.when(() -> World.getPlayer(handle)).thenReturn(player);
        raid.add(player);
        return player;
    }

    private static Attackable shape(int id) {
        final Attackable her = mock(Attackable.class);
        when(her.getId()).thenReturn(id);
        WorldLoopExtension.runInPass(() -> Lives.begin(her));
        return her;
    }

    /** Act by act: one leap would run a repeated timer once. */
    private static void elapse(Duration time) {
        for (Duration left = time; left.isPositive(); left = left.minus(BETWEEN_TWO_ACTS)) {
            WorldLoopExtension.passAfter(BETWEEN_TWO_ACTS);
        }
    }

    private void fight(Npc her) {
        WorldLoopExtension.runInPass(() -> scarlet.fight(her, _ -> raid));
    }

    private Set<Integer> skillsOf(Npc her) {
        final ArgumentCaptor<SkillHolder> used = ArgumentCaptor.captor();
        verify(casting, atLeastOnce()).cast(eq(her), any(), used.capture());
        return used.getAllValues().stream().map(SkillHolder::getSkillId).collect(Collectors.toSet());
    }

    @Test
    void firstShape_shouldStrikeChargeAndHold() {
        raiderAt(0);
        final Attackable her = shape(FIRST_SHAPE);

        fight(her);
        elapse(Duration.ofMinutes(10));

        assertThat(skillsOf(her)).containsExactlyInAnyOrder(5_014, 5_015, 5_016);
    }

    @Test
    void secondShape_shouldAlsoStrikeTheWholeField_onceAMinute() {
        raiderAt(0);
        final Attackable her = shape(SECOND_SHAPE);

        fight(her);
        elapse(Duration.ofMinutes(10));

        assertThat(skillsOf(her)).containsExactlyInAnyOrder(5_014, 5_015, 5_016, 5_018, 5_019);
        verify(casting, atMost(11)).cast(eq(her), any(), argThat(skill -> skill.getSkillId() >= 5_018));
    }

    @Test
    void scarlet_shouldRunAtWhoIsNearButOutOfReach() {
        final Player player = raiderAt(300);
        final Attackable her = shape(FIRST_SHAPE);

        fight(her);
        elapse(Duration.ofMinutes(1));

        verify(ai, atLeastOnce()).attack(eq(her), eq(player), anyInt());
        verify(casting, never()).cast(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"dead", "hidden", "behind a wall", "far"})
    void scarlet_shouldLeaveAlone(String who) {
        final Player player = raiderAt(who.equals("far") ? 5_000 : 0);
        when(player.isDead()).thenReturn(who.equals("dead"));
        when(player.isInvisible()).thenReturn(who.equals("hidden"));
        when(neighbours.canSee(any(), any())).thenReturn(!who.equals("behind a wall"));

        fight(shape(FIRST_SHAPE));
        elapse(Duration.ofMinutes(1));

        verifyNoInteractions(casting, ai, movements);
    }

    @Test
    void scarlet_shouldTurnToAnother_whenSheLeavesAloneWhomSheIsAfter() {
        final Player arrived = raiderAt(300);
        final Attackable her = shape(FIRST_SHAPE);
        fight(her);
        elapse(Duration.ofSeconds(5));
        when(arrived.getX()).thenReturn(0);
        when(her.isLeavingAlone(arrived)).thenReturn(true);
        final Player raider = raiderAt(0);

        elapse(Duration.ofMinutes(1));

        verify(casting, never()).cast(any(), eq(arrived), any());
        verify(casting, atLeastOnce()).cast(eq(her), eq(raider), any());
    }

    /** Each hit begins the fight, and only the first one counts. */
    @Test
    void scarlet_shouldActTwiceASecond_howeverOftenSheIsHit() {
        raiderAt(0);
        final Attackable her = shape(FIRST_SHAPE);

        fight(her);
        fight(her);
        elapse(Duration.ofSeconds(10));

        verify(casting, times(20)).cast(eq(her), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"nothing can hurt her", "she is casting", "she is muted"})
    void scarlet_shouldDoNothing_while(String what) {
        raiderAt(0);
        final Attackable her = shape(FIRST_SHAPE);
        when(her.isInvul()).thenReturn(what.equals("nothing can hurt her"));
        when(her.isCastingNow()).thenReturn(what.equals("she is casting"));
        when(her.isPhysicalMuted()).thenReturn(what.equals("she is muted"));

        fight(her);
        elapse(Duration.ofMinutes(1));

        verifyNoInteractions(casting);
    }
}
