/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Cubic;
import app.l2nx.highfive.entity.actor.tasks.cubics.CubicHeal;
import app.l2nx.highfive.entity.cubic.CubicSkill;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.handlers.EffectMasterHandler;
import app.l2nx.highfive.util.DocumentSkill;
import java.io.File;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

/** What the cubics cast, as the datapack has it. */
@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class CubicSkillsTest {
    private static final int CUBIC_HATE = 5115;

    private static List<Skill> heals;
    private static Skill hate;

    private final Player owner = mock(Player.class);
    private final Cubic cubic = mock(Cubic.class);

    @BeforeAll
    static void load() {
        WorldLoopExtension.runInPass(() -> {
            EffectMasterHandler.main(new String[0]);
            heals = levelsOf(Cubic.SKILL_CUBIC_HEAL, "04000-04099.xml");
            hate = levelsOf(CUBIC_HATE, "05100-05199.xml").getFirst();
        });
    }

    private static List<Skill> levelsOf(int skillId, String file) {
        final DocumentSkill skills = new DocumentSkill(new File("data/stats/skills/" + file));
        skills.parse();
        return skills.getSkills().stream()
                .filter(skill -> skill.getId() == skillId)
                .toList();
    }

    @BeforeEach
    void call() {
        when(owner.isOnline()).thenReturn(true);
        when(owner.controller()).thenReturn(owner);
        when(owner.asPlayer()).thenReturn(owner);
        when(cubic.getOwner()).thenReturn(owner);
    }

    /** The cubic asks the skill how much it heals. */
    @Test
    void cubicHeal_shouldHaveThePowerOfItsHeal_onEveryLevel() {
        assertThat(heals)
                .hasSize(20)
                .allSatisfy(heal -> assertThat(heal.getPower())
                        .isEqualTo(ReflectionTestUtils.getField(
                                heal.getEffects(EffectScope.GENERAL).getFirst(), "power")));
    }

    /** The first level has a power of 201. */
    @ParameterizedTest(name = "{1} heals when {0} HP are missing")
    @CsvSource({"1, 0", "201, 0", "202, 1"})
    void lifeCubic_shouldKeepItsHealsForWounds(int missing, int casts) {
        final Skill heal = healOfTheCubic();
        hurt(owner, 1_000, missing);

        WorldLoopExtension.runInPass(new CubicHeal(cubic));

        verify(heal, times(casts)).activateSkill(any(Cubic.class), any());
    }

    /** With a tenth of its few HP a small one misses less than a heal, and would be the one in need for ever. */
    @Test
    void lifeCubic_shouldHealTheWounded_notTheSmallOneWithTheLeastOfItsHp() {
        final Skill heal = healOfTheCubic();
        final Player small = mock(Player.class);
        final Player tank = mock(Player.class);
        hurt(owner, 1_000, 0);
        hurt(small, 200, 180);
        hurt(tank, 12_000, 6_000);
        final Party party = mock(Party.class);
        when(owner.getParty()).thenReturn(party);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(owner, small, tank)))
                .when(party)
                .collectMembers(any());

        WorldLoopExtension.runInPass(new CubicHeal(cubic));

        verify(heal).activateSkill(cubic, List.of(tank));
    }

    private Skill healOfTheCubic() {
        final Skill heal = spy(heals.getFirst());
        doNothing().when(heal).activateSkill(any(Cubic.class), any());
        final CubicSkill healing = mock(CubicSkill.class);
        when(healing.getSkill()).thenReturn(heal);
        when(healing.validateConditions(any(), any(), any())).thenReturn(true);
        when(cubic.getCubicMaxCount()).thenReturn(-1);
        when(cubic.getCubicSkills()).thenReturn(List.of(healing));
        ReflectionTestUtils.setField(cubic, "owner", owner);
        doCallRealMethod().when(cubic).cubicTargetForHeal(any());
        when(cubic.getTarget()).thenAnswer(_ -> ReflectionTestUtils.getField(cubic, "target"));
        return heal;
    }

    private static void hurt(Player player, int maxHp, int missing) {
        when(player.getMaxHp()).thenReturn(maxHp);
        when(player.getCurrentHp()).thenReturn((double) (maxHp - missing));
    }

    @Test
    void cubicHate_shouldMakeAMonsterHateTheOwner_withoutDamage() {
        final Attackable monster = mock(Attackable.class);
        when(monster.isAttackable()).thenReturn(true);
        when(monster.asAttackable()).thenReturn(monster);

        WorldLoopExtension.runInPass(() -> hate.activateSkill(cubic, List.of(monster)));

        verify(monster).addDamageHate(owner, 0, 2_908);
    }

    @Test
    void cubicHate_shouldTurnAPlayerToTheOwner() {
        final Player enemy = mock(Player.class);
        when(enemy.isPlayable()).thenReturn(true);
        when(enemy.controller()).thenReturn(enemy);
        when(enemy.isInsideZone(ZoneId.PVP)).thenReturn(true);
        when(owner.isInsideZone(ZoneId.PVP)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> hate.activateSkill(cubic, List.of(enemy)));

        verify(enemy).setTarget(owner);
    }
}
