/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.config.GrandBossConfig;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.config.PvpConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

/** What a skill that lands begins between its caster and those around: flags, hate, the curse of a raid. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GrandBossConfig")
@ResourceLock("NpcConfig")
@ResourceLock("PvpConfig")
class HitsOnOthersTest {
    private static final int BOSS_LEVEL = 71;
    private static final int LURE = 51;
    private static final int STRIKE = -100;
    private static final int HEAL = 100;

    private final boolean healOfABossBarred = GrandBossConfig.DISABLE_RAIDBOSS_HEAL_FROM_PLAYERS;
    private final boolean curseOff = NpcConfig.RAID_DISABLE_CURSE;
    private final boolean flagAtRaid = PvpConfig.FLAG_PLAYER_ON_RAID_ATTACK;
    private final boolean flagAtChampion = PvpConfig.FLAG_PLAYER_ON_CHAMPION_ATTACK;
    private final boolean flagForSummon = PvpConfig.FLAG_PLAYER_ON_SUMMON_PET_RAID_CHAMPION_ATTACK;

    private final Player caster = player(1);
    private final Servitor servitor = creature(mock(Servitor.class));
    private final Player other = player(2);
    private final Monster monster = attackable(mock(Monster.class));
    private final RaidBoss boss = attackable(mock(RaidBoss.class));
    private final Skill curseOfMagic = mock(Skill.class);
    private final Skill curseOfBlows = mock(Skill.class);
    private final List<Npc> around = new ArrayList<>();
    private Object curseOfMagicBefore;
    private Object curseOfBlowsBefore;
    private MockedStatic<World> world;

    @BeforeEach
    void setUp() {
        NpcConfig.RAID_DISABLE_CURSE = false;
        PvpConfig.FLAG_PLAYER_ON_RAID_ATTACK = false;
        PvpConfig.FLAG_PLAYER_ON_CHAMPION_ATTACK = false;
        PvpConfig.FLAG_PLAYER_ON_SUMMON_PET_RAID_CHAMPION_ATTACK = false;
        when(servitor.isSummon()).thenReturn(true);
        when(servitor.isPlayable()).thenReturn(true);
        when(servitor.asSummon()).thenReturn(servitor);
        when(servitor.getOwner()).thenReturn(caster);
        when(servitor.controller()).thenReturn(caster);
        when(boss.isRaid()).thenReturn(true);
        when(boss.giveRaidCurse()).thenReturn(true);
        when(boss.getLevel()).thenReturn(BOSS_LEVEL);
        curseOfMagicBefore = exchange(CommonSkill.RAID_CURSE, curseOfMagic);
        curseOfBlowsBefore = exchange(CommonSkill.RAID_CURSE2, curseOfBlows);
        world = mockStatic(World.class);
        world.when(() -> World.forEachVisibleObjectInRange(any(), eq(Npc.class), anyInt(), any()))
                .thenAnswer(call -> {
                    around.forEach(call.<Consumer<Npc>>getArgument(3));
                    return null;
                });
    }

    @AfterEach
    void restore() {
        world.close();
        exchange(CommonSkill.RAID_CURSE, curseOfMagicBefore);
        exchange(CommonSkill.RAID_CURSE2, curseOfBlowsBefore);
        GrandBossConfig.DISABLE_RAIDBOSS_HEAL_FROM_PLAYERS = healOfABossBarred;
        NpcConfig.RAID_DISABLE_CURSE = curseOff;
        PvpConfig.FLAG_PLAYER_ON_RAID_ATTACK = flagAtRaid;
        PvpConfig.FLAG_PLAYER_ON_CHAMPION_ATTACK = flagAtChampion;
        PvpConfig.FLAG_PLAYER_ON_SUMMON_PET_RAID_CHAMPION_ATTACK = flagForSummon;
    }

    @Nested
    class TheCurseOfARaid {
        @ParameterizedTest(name = "{0} levels above, magic {1}: {2}")
        @CsvSource({"9, true, true", "9, false, true", "8, true, false"})
        void hit_shouldCurseTheCasterInsteadOfWorking_whenTheBossIsFarBelow(int above, boolean magic, boolean cursed) {
            when(caster.getLevel()).thenReturn(BOSS_LEVEL + above);
            final Skill strike = strike();
            when(strike.isMagic()).thenReturn(magic);

            hit(caster, strike, boss);

            verify(magic ? curseOfMagic : curseOfBlows, times(cursed ? 1 : 0)).applyEffects(boss, caster);
            verify(strike, times(cursed ? 0 : 1)).activateSkill(eq(caster), any());
        }

        @Test
        void hit_shouldWork_whenTheServerHasNoCurse() {
            NpcConfig.RAID_DISABLE_CURSE = true;
            when(caster.getLevel()).thenReturn(BOSS_LEVEL + 9);
            final Skill strike = strike();

            hit(caster, strike, boss);

            verify(strike).activateSkill(eq(caster), any());
        }

        @ParameterizedTest(name = "helped by a skill that does harm: {0}, who fights the boss: {1}")
        @CsvSource({"false, true, true", "false, false, false", "true, true, false"})
        void hit_shouldCurseWhoHelpsAFighterOfTheBoss(boolean harmful, boolean fighting, boolean cursed) {
            when(caster.getLevel()).thenReturn(BOSS_LEVEL + 9);
            when(other.getAI().getAttackTarget()).thenReturn(boss);
            when(boss.isAttackedBy(other)).thenReturn(fighting);
            final Skill skill = harmful ? strike() : heal();

            hit(caster, skill, other);

            verify(curseOfBlows, times(cursed ? 1 : 0)).applyEffects(other, caster);
            verify(skill, times(cursed ? 0 : 1)).activateSkill(eq(caster), any());
        }

        @Test
        void hit_shouldCurseWhoHelpsACasterAtTheBoss() {
            when(caster.getLevel()).thenReturn(BOSS_LEVEL + 9);
            when(other.getAI().getCastTarget()).thenReturn(boss);
            when(boss.isAttackedBy(other)).thenReturn(true);

            hit(caster, heal(), other);

            verify(curseOfBlows).applyEffects(other, caster);
        }

        /** A skill of an item is spared. */
        @ParameterizedTest(name = "{0} levels above, the boss fights {1}, a skill of an item {2}: {3}")
        @CsvSource({"9, true, false, true", "8, true, false, false", "9, false, false, false", "9, true, true, false"})
        void hit_shouldCurseWhoCastsBesideABossThatFights(int above, boolean fights, boolean ofAnItem, boolean cursed) {
            around.add(boss);
            when(boss.isInCombat()).thenReturn(fights);
            when(caster.getLevel()).thenReturn(BOSS_LEVEL + above);
            final Skill heal = heal();
            when(heal.isStatic()).thenReturn(ofAnItem);

            hit(caster, heal, other);

            verify(heal).activateSkill(eq(caster), any());
            verify(curseOfMagic, times(cursed ? 1 : 0)).applyEffects(boss, caster);
        }
    }

    @Nested
    class ABossThatMayNotBeHealed {
        @BeforeEach
        void bar() {
            GrandBossConfig.DISABLE_RAIDBOSS_HEAL_FROM_PLAYERS = true;
        }

        @ParameterizedTest(name = "by the servitor: {0}")
        @ValueSource(booleans = {true, false})
        void hit_shouldLeaveOnlyTheBossOut(boolean byTheServitor) {
            final Skill heal = heal();
            final Creature healer = byTheServitor ? servitor : caster;

            hit(healer, heal, boss, other);

            verify(heal).activateSkill(healer, List.of(other));
        }

        @Test
        void hit_shouldLetAMonsterHealItsBoss() {
            final Skill heal = heal();

            hit(monster, heal, boss);

            verify(heal).activateSkill(monster, List.of(boss));
        }

        @Test
        void hit_shouldLetAPlayerStrikeIt() {
            final Skill strike = strike();

            hit(caster, strike, boss);

            verify(strike).activateSkill(caster, List.of(boss));
        }
    }

    @Nested
    class TheFlagOfTheCaster {
        private int flag() {
            return WorldLoopExtension.callInPass(() -> (int) PvpFlag.of(caster));
        }

        @AfterEach
        void theHitCameToItsEnd() {
            verifyTheHitCameToItsEnd();
        }

        @ParameterizedTest(name = "by the servitor: {0}")
        @ValueSource(booleans = {true, false})
        void hit_shouldFlagTheOneBehindTheStrikeAtAPlayer(boolean byTheServitor) {
            hit(byTheServitor ? servitor : caster, strike(), other);

            assertThat(flag()).isOne();
            verify(other.getAI()).clientStartAutoAttack();
        }

        @Test
        void hit_shouldNotFlag_whenTheStrikeIsAtTheCasterItself() {
            hit(caster, strike(), caster);

            assertThat(flag()).isZero();
        }

        @Test
        void hit_shouldNotFlag_whenTheStrikeIsAtItsOwnServitor() {
            when(caster.getSummon()).thenReturn(servitor);

            hit(caster, strike(), servitor);

            assertThat(flag()).isZero();
        }

        @Test
        void hit_shouldNotFlagTheOwnerOfATrap() {
            final Trap trap = creature(mock(Trap.class));
            when(trap.isTrap()).thenReturn(true);
            when(trap.controller()).thenReturn(caster);

            hit(trap, strike(), other);

            assertThat(flag()).isZero();
        }

        @ParameterizedTest(name = "helped, flagged {0}, karma {1}: {2}")
        @CsvSource({"1, 0, 1", "0, 100, 1", "0, 0, 0"})
        void hit_shouldFlagWhoHelpsAPlayerThatIsFlaggedOrAMurderer(int flagOfTheOther, int karma, int times) {
            WorldLoopExtension.runInPass(() -> PvpFlag.set(other, flagOfTheOther));
            WorldLoopExtension.runInPass(() -> Karma.set(other, karma));

            hit(caster, heal(), other);

            assertThat(flag()).isEqualTo(times);
        }

        @Test
        void hit_shouldFlagWhoHelpsAMonster() {
            hit(caster, heal(), monster);

            assertThat(flag()).isOne();
        }

        @ParameterizedTest(name = "a raid {0}, the setting for raids {1}, for champions {2}: {3}")
        @CsvSource({"true, true, false, 1", "true, false, true, 0", "false, false, true, 1", "false, true, false, 0"})
        void hit_shouldFlagAtARaidOrAChampion_whenTheServerSaysSo(
                boolean raid, boolean raids, boolean champions, int times) {
            PvpConfig.FLAG_PLAYER_ON_RAID_ATTACK = raids;
            PvpConfig.FLAG_PLAYER_ON_CHAMPION_ATTACK = champions;
            when(monster.isChampion()).thenReturn(true);

            hit(caster, strike(), raid ? boss : monster);

            assertThat(flag()).isEqualTo(times);
        }

        @ParameterizedTest(name = "the setting for servitors: {0}")
        @ValueSource(booleans = {true, false})
        void hit_shouldFlagTheOwnerOfAServitorAtARaid_onlyWhenTheServerSaysSo(boolean set) {
            PvpConfig.FLAG_PLAYER_ON_RAID_ATTACK = true;
            PvpConfig.FLAG_PLAYER_ON_SUMMON_PET_RAID_CHAMPION_ATTACK = set;

            hit(servitor, strike(), boss);

            assertThat(flag()).isEqualTo(set ? 1 : 0);
        }
    }

    @Nested
    class TheMonsters {
        @AfterEach
        void theHitCameToItsEnd() {
            verifyTheHitCameToItsEnd();
        }

        @ParameterizedTest(name = "skill {0}: {1}")
        @CsvSource({"1, 1", LURE + ", 0"})
        void hit_shouldMakeTheMonsterRememberItsAttacker_exceptAfterALure(int skillId, int times) {
            final Skill strike = strike();
            when(strike.getId()).thenReturn(skillId);

            hit(caster, strike, monster);

            verify(monster, times(times)).addAttackerToAttackByList(caster);
        }

        @ParameterizedTest(name = "a skill that sets hate by itself: {0}")
        @ValueSource(booleans = {true, false})
        void hit_shouldRouseTheMonster_unlessTheSkillSetsItsHate(boolean hate) {
            final Skill strike = strike();
            when(strike.hasEffectType(EffectType.HATE)).thenReturn(hate);

            hit(caster, strike, monster);

            verify(monster.getAI(), hate ? never() : atLeastOnce()).notifyActionAttacked(caster);
        }

        /** 100 points of a heal at level 43: 100 * 150 / 50. */
        @ParameterizedTest(name = "the monster fights {0}, whoever is healed is its target {1}: {2}")
        @CsvSource({"ATTACK, true, 1", "ATTACK, false, 0", "ACTIVE, true, 0"})
        void hit_shouldTurnTheMonsterAgainstTheHealerOfItsTarget(Intention intention, boolean itsTarget, int times) {
            around.add(monster);
            when(monster.getLevel()).thenReturn(43);
            when(monster.getHateRatio(caster)).thenReturn(1.0);
            when(monster.getAI().getIntention()).thenReturn(intention);
            when(monster.getTarget()).thenReturn(itsTarget ? other : caster);

            hit(caster, heal(), other);

            verify(monster, times(times)).addDamageHate(caster, 0, 300L);
        }

        @Test
        void hit_shouldNotTurnTheMonster_whenAPlayerHealsItsOwnServitor() {
            around.add(monster);
            when(caster.hasSummon()).thenReturn(true);
            when(caster.getSummon()).thenReturn(servitor);
            when(monster.getAI().getIntention()).thenReturn(Intention.ATTACK);
            when(monster.getTarget()).thenReturn(servitor);

            hit(caster, heal(), servitor);

            verify(monster, never()).addDamageHate(any(), anyInt(), anyLong());
        }
    }

    @Test
    void hit_shouldLetTheWeaponAnswer_onlyAtTheLiving() {
        final Weapon weapon = mock(Weapon.class);
        when(caster.getActiveWeaponItem()).thenReturn(weapon);
        when(other.isDead()).thenReturn(true);
        final Skill strike = strike();

        hit(caster, strike, monster, other);

        verify(weapon).castOnMagicSkill(caster, monster, strike);
        verify(weapon, never()).castOnMagicSkill(caster, other, strike);
    }

    @Test
    void hit_shouldNotWorkAgain_whenTheToggleIsAlreadyOn() {
        final Skill toggle = heal();
        when(toggle.isToggle()).thenReturn(true);
        when(toggle.getId()).thenReturn(7);
        when(caster.isAffectedBySkill(7)).thenReturn(true);

        hit(caster, toggle, caster);

        verify(toggle, never()).activateSkill(any(Creature.class), any());
    }

    /** A hit that fails is only logged: what it did not do would prove nothing. */
    private void verifyTheHitCameToItsEnd() {
        world.verify(() -> World.forEachVisibleObjectInRange(eq(caster), eq(Npc.class), anyInt(), any()));
    }

    /** A common skill is looked up once for the whole run of the tests. */
    private static Object exchange(CommonSkill common, Object skill) {
        final Object holder = ReflectionTestUtils.getField(common, "holder");
        final Object before = ReflectionTestUtils.getField(holder, "skill");
        ReflectionTestUtils.setField(holder, "skill", skill);
        return before;
    }

    private static void hit(Creature caster, Skill skill, WorldObject... targets) {
        WorldLoopExtension.runInPass(() -> Hits.hit(caster, skill, new ArrayList<>(List.of(targets))));
    }

    private static Skill strike() {
        final Skill skill = skill(STRIKE);
        when(skill.hasNegativeEffect()).thenReturn(true);
        return skill;
    }

    private static Skill heal() {
        final Skill skill = skill(HEAL);
        when(skill.hasEffectType(
                        EffectType.HEAL,
                        EffectType.CPHEAL,
                        EffectType.MANAHEAL_BY_LEVEL,
                        EffectType.MANAHEAL_PERCENT,
                        EffectType.REBALANCE_HP))
                .thenReturn(true);
        return skill;
    }

    private static Skill skill(int effectPoint) {
        final Skill skill = mock(Skill.class);
        when(skill.getTargetType()).thenReturn(TargetType.ONE);
        when(skill.getEffectPoint()).thenReturn(effectPoint);
        return skill;
    }

    private static Player player(int objectId) {
        final Player player = WorldTestObjects.player(objectId);
        when(player.isCreature()).thenReturn(true);
        when(player.asCreature()).thenReturn(player);
        final PlayerAI mind = mock(PlayerAI.class);
        when(player.hasAI()).thenReturn(true);
        when(player.getAI()).thenReturn(mind);
        return player;
    }

    private static <T extends Attackable> T attackable(T monster) {
        creature(monster);
        when(monster.isAttackable()).thenReturn(true);
        when(monster.asAttackable()).thenReturn(monster);
        return monster;
    }

    private static <T extends Creature> T creature(T creature) {
        when(creature.isCreature()).thenReturn(true);
        when(creature.asCreature()).thenReturn(creature);
        final CreatureAI mind = mock(CreatureAI.class);
        when(creature.hasAI()).thenReturn(true);
        when(creature.getAI()).thenReturn(mind);
        return creature;
    }
}
