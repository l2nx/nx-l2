/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneTestObjects;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EffectZoneTest {
    private static EffectZone zone() {
        return WorldLoopExtension.callInPass(() -> new EffectZone(70_401));
    }

    @Nested
    class GetSkillLevel {
        @Test
        void getSkillLevel_shouldBeZero_whenTheZoneHasNoSkills() {
            final EffectZone zone = zone();

            final int actual = WorldLoopExtension.callInPass(() -> zone.getSkillLevel(4515));

            assertThat(actual).isZero();
        }

        @ParameterizedTest(name = "skill {0} -> level {1}")
        @CsvSource({"4515, 3", "4516, 1", "4517, 0"})
        void getSkillLevel_shouldAnswerTheParsedLevel(int skillId, int expected) {
            final EffectZone zone = zone();

            final int actual = WorldLoopExtension.callInPass(() -> {
                zone.setParameter("skillIdLvl", "4515-3;4516-1");
                return zone.getSkillLevel(skillId);
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class AddSkill {
        @Test
        void addSkill_shouldRemoveTheSkill_whenTheLevelIsBelowOne() {
            final EffectZone zone = zone();

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                zone.addSkill(4515, 2);
                final int added = zone.getSkillLevel(4515);
                zone.addSkill(4515, 0);
                return List.of(added, zone.getSkillLevel(4515));
            });

            assertThat(actual).containsExactly(2, 0);
        }

        @Test
        void clearSkills_shouldDropEverySkill() {
            final EffectZone zone = zone();

            final int actual = WorldLoopExtension.callInPass(() -> {
                zone.addSkill(4515, 2);
                zone.addSkill(4516, 1);
                zone.clearSkills();
                return zone.getSkillLevel(4515) + zone.getSkillLevel(4516);
            });

            assertThat(actual).isZero();
        }
    }

    @Nested
    class Act {
        private static final int SKILL = 4644;
        private static final Duration TICK = Duration.ofSeconds(6);

        private final Skill skill = mock(Skill.class);
        private final WorldRegion region = mock(WorldRegion.class);
        private final Player player = ZoneTestObjects.player(268_300_101);
        private final Creature npc = ZoneTestObjects.creature(268_300_102);
        private MockedStatic<SkillData> skills;

        @BeforeEach
        void setUp() {
            when(skill.getId()).thenReturn(SKILL);
            when(skill.checkCondition(any(), any(), anyBoolean())).thenReturn(true);
            final SkillData data = mock(SkillData.class);
            when(data.getSkill(SKILL, 2)).thenReturn(skill);
            skills = mockStatic(SkillData.class);
            skills.when(SkillData::getInstance).thenReturn(data);
            when(player.getPort()).thenReturn(ClientPort.DETACHED);
            for (InstanceType type : List.of(InstanceType.Playable, InstanceType.Creature)) {
                when(player.isInstanceTypes(type)).thenReturn(true);
            }
            for (InstanceType type : List.of(InstanceType.Npc, InstanceType.Creature)) {
                when(npc.isInstanceTypes(type)).thenReturn(true);
            }
            when(npc.getWorldRegion()).thenReturn(region);
            when(region.isActive()).thenReturn(true);
        }

        @AfterEach
        void close() {
            skills.close();
        }

        /** Both stand in it. */
        private EffectZone zoneFor(String targetClass, boolean enabled) {
            return WorldLoopExtension.callInPass(() -> {
                final EffectZone zone = new EffectZone(70_402);
                zone.setZone(ZoneTestObjects.boxAroundOrigin());
                if (targetClass != null) {
                    zone.setParameter("targetClass", targetClass);
                }
                zone.setParameter("skillIdLvl", SKILL + "-2");
                zone.setParameter("reuse", Long.toString(TICK.toMillis()));
                zone.setParameter("default_enabled", Boolean.toString(enabled));
                zone.revalidateInZone(player);
                zone.revalidateInZone(npc);
                return zone;
            });
        }

        private void verifyActedOn(Creature creature, boolean expected) {
            verify(skill, expected ? atLeastOnce() : never()).applyEffects(creature, creature);
        }

        @ParameterizedTest(name = "{0}: players {1}, NPCs {2}")
        @CsvSource(
                nullValues = "none",
                value = {"none, true, false", "Creature, true, false", "Playable, true, false", "Npc, false, true"})
        void zone_shouldActOnNpcs_onlyWhenItIsForThem(String targetClass, boolean onPlayers, boolean onNpcs) {
            zoneFor(targetClass, true);

            WorldLoopExtension.passAfter(TICK);

            verifyActedOn(player, onPlayers);
            verifyActedOn(npc, onNpcs);
        }

        @Test
        void zone_shouldLeaveAnNpcAlone_whereNoPlayerIsNear() {
            when(region.isActive()).thenReturn(false);
            zoneFor("Npc", true);

            WorldLoopExtension.passAfter(TICK);

            verifyActedOn(npc, false);
        }

        @Test
        void setEnabled_shouldActOnWhoeverStandsInsideAlready() {
            final EffectZone forNpcs = zoneFor("Npc", false);
            final EffectZone forPlayers = zoneFor(null, false);
            WorldLoopExtension.passAfter(TICK);
            verifyActedOn(player, false);
            verifyActedOn(npc, false);

            WorldLoopExtension.runInPass(() -> List.of(forNpcs, forPlayers).forEach(zone -> zone.setEnabled(true)));
            WorldLoopExtension.passAfter(TICK);

            verifyActedOn(player, true);
            verifyActedOn(npc, true);
        }

        @Test
        void setEnabled_shouldTakeTheEffectsFromNpcs_whenItIsSwitchedOff() {
            when(npc.isAffectedBySkill(SKILL)).thenReturn(true);
            when(player.isAffectedBySkill(SKILL)).thenReturn(true);
            final EffectZone forNpcs = zoneFor("Npc", true);
            final EffectZone forPlayers = zoneFor(null, true);

            WorldLoopExtension.runInPass(() -> List.of(forNpcs, forPlayers).forEach(zone -> zone.setEnabled(false)));

            verify(npc).stopSkillEffects(SkillFinishType.REMOVED, SKILL);
            verify(player, never()).stopSkillEffects(any(), anyInt());
        }

        @Test
        void zone_shouldMarkAPlayer_onlyWhileItIsOn() {
            final EffectZone zone = zoneFor(null, false);
            verify(player, never()).setInsideZone(any(), anyBoolean());

            WorldLoopExtension.runInPass(() -> zone.setEnabled(true));
            verify(player).setInsideZone(ZoneId.ALTERED, true);
            WorldLoopExtension.runInPass(() -> {
                zone.setEnabled(false);
                zone.removeCharacter(player);
            });
            verify(player).setInsideZone(ZoneId.ALTERED, false);
        }
    }
}
