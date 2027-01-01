/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.PrimevalIsle;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.variables.NpcVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** A dinosaur that turns away from its enemies hates nobody and still knows who has wounded it. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PrimevalIsleTest {
    private static final int VELOCIRAPTOR = 22_196;
    private static final int ORNITHOMIMUS = 22_742;
    private static final int TYRANNOSAURUS = 22_215;

    // The constructor registers the script with the engine; the mock runs the real handlers without it.
    private final PrimevalIsle isle = mock(PrimevalIsle.class, CALLS_REAL_METHODS);
    private final Attackable dinosaur = mock(Attackable.class);
    private final CreatureAI ai = mock(CreatureAI.class);
    private final Player player = mock(Player.class);

    @BeforeEach
    void setUp() {
        final StatSet parameters = new StatSet();
        for (String skill : new String[] {"SelfRangeBuff1", "PhysicalSpecial1", "PhysicalSpecial2"}) {
            parameters.set(skill, mock(SkillHolder.class));
        }
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.getParameters()).thenReturn(parameters);
        when(dinosaur.getTemplate()).thenReturn(template);
        when(dinosaur.asAttackable()).thenReturn(dinosaur);
        when(dinosaur.getAI()).thenReturn(ai);
        when(dinosaur.getVariables()).thenReturn(new NpcVariables());
        when(dinosaur.isScriptValue(0)).thenReturn(true);
        when(player.isPlayer()).thenReturn(true);
        doNothing().when(isle).startQuestTimer(anyString(), anyLong(), any(), any());
    }

    @Test
    void onAttack_shouldEndTheHateAlone_whenAWoundedDinosaurStrengthensItself() {
        final Creature enemy = mock(Creature.class);
        when(dinosaur.getId()).thenReturn(VELOCIRAPTOR);
        when(dinosaur.getCurrentHp()).thenReturn(30.);
        when(dinosaur.getMaxHp()).thenReturn(100);
        when(dinosaur.getMostHated()).thenReturn(enemy);

        WorldLoopExtension.runInPass(() -> isle.onAttack(dinosaur, player, 1, false));

        verifyTheWoundsAreRemembered();
        verify(ai).setIntentionAttack(enemy);
    }

    @Test
    void onCreatureSee_shouldEndTheHateAlone_whenAnOrnithomimusRunsAway() {
        final Location away = new Location(1, 2, 3);
        when(dinosaur.getId()).thenReturn(ORNITHOMIMUS);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
                geo.when(() -> Geo.reachable(eq(dinosaur), anyInt(), anyInt(), anyInt()))
                        .thenReturn(away);
                isle.onCreatureSee(dinosaur, player);
            }
        });

        verifyTheWoundsAreRemembered();
        verify(ai).setIntentionMoveTo(away);
    }

    @Test
    void onAggroRangeEnter_shouldEndTheHateAlone_whenATyrannosaurusNoticesSomebody() {
        when(dinosaur.getId()).thenReturn(TYRANNOSAURUS);

        WorldLoopExtension.runInPass(() -> isle.onAggroRangeEnter(dinosaur, player, false));

        verifyTheWoundsAreRemembered();
    }

    @ParameterizedTest(name = "{0} % HP, Berserk of level {1}: {2}")
    @CsvSource({"50, 1, 3", "20, 1, 1", "20, 2, 5"})
    void onSpellFinished_shouldMakeATyrannosaurusAngrierTheWeakerItIs(double hp, int level, int anger) {
        final Skill berserk = mock(Skill.class);
        when(berserk.getId()).thenReturn(5087);
        when(berserk.getLevel()).thenReturn(level);
        when(dinosaur.isInCombat()).thenReturn(true);
        when(dinosaur.getCurrentHp()).thenReturn(hp);
        when(dinosaur.getMaxHp()).thenReturn(100);

        WorldLoopExtension.runInPass(() -> isle.onSpellFinished(dinosaur, null, berserk));

        verify(dinosaur).setScriptValue(anger);
    }

    private void verifyTheWoundsAreRemembered() {
        verify(dinosaur).stopHatingEverybody();
        verify(dinosaur, never()).clearAggroList();
    }
}
