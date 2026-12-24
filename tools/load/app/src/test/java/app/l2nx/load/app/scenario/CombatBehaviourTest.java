/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.bot.intent.Attack;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.ResurrectInPlace;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.ObjectSeen;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.Predicate;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CombatBehaviourTest {
    private static final int SKILL = 190;
    private static final Position HOME = Position.builder().x(0).y(0).z(-100).build();
    private static final Predicate<ObjectSeen> MONSTERS = seen -> seen.kind() == ObjectSeen.Kind.MONSTER;

    private final FakeBot bot = new FakeBot(HOME);
    private final SplittableRandom random = new SplittableRandom(1);

    @Nested
    class Fight {
        @Test
        void next_shouldAttackTheNearestLiveEnemy_whenThereIsNoTarget() {
            bot.see(monster(1, 400));
            bot.see(monster(2, 100));
            bot.see(monster(3, 50).toBuilder().dead(true).build());
            bot.see(npc(4, 10));

            assertThat(behaviour().next(bot, random)).isEqualTo(new Attack(2));
        }

        @Test
        void next_shouldNotAttackAgain_whileTheTargetLives() {
            bot.see(monster(1, 100));
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);

            final List<Intent> actual = slots(behaviour, CombatBehaviour.SKILL_SLOTS * 2);

            assertThat(actual).noneMatch(Attack.class::isInstance);
        }

        @Test
        void next_shouldCastOncePerSkillSlots() {
            bot.see(monster(1, 100));
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);

            final List<Intent> actual = slots(behaviour, CombatBehaviour.SKILL_SLOTS * 2);

            assertThat(actual).filteredOn(UseSkill.class::isInstance).hasSize(2).allMatch(new UseSkill(SKILL)::equals);
        }

        @Test
        void next_shouldNotCast_whenTheManaIsTooLow() {
            bot.see(monster(1, 100));
            bot.mp = CombatBehaviour.MIN_MP - 1;
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);

            assertThat(slots(behaviour, CombatBehaviour.SKILL_SLOTS * 2)).noneMatch(UseSkill.class::isInstance);
        }

        @Test
        void next_shouldTakeTheNextEnemy_whenTheTargetDies() {
            bot.see(monster(1, 100));
            bot.see(monster(2, 200));
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);

            bot.see(monster(1, 100).toBuilder().dead(true).build());

            assertThat(behaviour.next(bot, random)).isEqualTo(new Attack(2));
        }

        @Test
        void next_shouldLeaveTheTarget_whenTheAttackOnItFailed() {
            bot.see(monster(1, 100));
            bot.see(monster(2, 200));
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);

            bot.failed.put(IntentKind.ATTACK, 1L);
            bot.lastFailedTarget = 1;

            assertThat(behaviour.next(bot, random))
                    .as("a corpse that came into view looks alive")
                    .isEqualTo(new Attack(2));
        }

        @Test
        void next_shouldLeaveTheTarget_whenACastOnItFailed() {
            bot.see(monster(1, 100));
            bot.see(monster(2, 200));
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);

            bot.failed.put(IntentKind.USE_SKILL, 1L);
            bot.lastFailedTarget = 1;

            assertThat(behaviour.next(bot, random))
                    .as("the server refuses without saying why")
                    .isEqualTo(new Attack(2));
        }

        /** A cast at the first one fails only after its time is up, when the bot is already at the second. */
        @Test
        void next_shouldStayAtItsTarget_whenACastOnTheOneBeforeFailed() {
            bot.see(monster(1, 100));
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);
            bot.visible.clear();
            bot.see(monster(2, 200));
            assertThat(behaviour.next(bot, random)).isEqualTo(new Attack(2));

            bot.failed.put(IntentKind.USE_SKILL, 1L);
            bot.lastFailedTarget = 1;
            bot.see(monster(3, 250));

            assertThat(behaviour.next(bot, random)).isNotInstanceOf(Attack.class);
        }

        @Test
        void next_shouldWalkUpFirst_whenTheEnemyIsOutOfRange() {
            bot.see(monster(1, CombatBehaviour.ENGAGE_RANGE + 100));

            final Intent actual = behaviour().next(bot, random);

            assertThat(actual).isInstanceOf(MoveTo.class);
        }

        @Test
        void next_shouldWalkUpFirst_whenTheEnemyIsFarBelow() {
            final ObjectSeen below = monster(1, 100);
            bot.see(below.toBuilder()
                    .position(below.position().toBuilder()
                            .z(HOME.z() - CombatBehaviour.ENGAGE_RANGE)
                            .build())
                    .build());

            assertThat(behaviour().next(bot, random)).isInstanceOf(MoveTo.class);
        }

        @Test
        void next_shouldNotCast_whileTheFirstHitIsOnItsWay() {
            bot.see(monster(1, 100));
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);
            bot.waiting.add(IntentKind.ATTACK);

            final List<Intent> before = slots(behaviour, CombatBehaviour.SKILL_SLOTS);
            bot.waiting.clear();

            assertThat(before).noneMatch(UseSkill.class::isInstance);
            assertThat(behaviour.next(bot, random)).isEqualTo(new UseSkill(SKILL));
        }

        @Test
        void next_shouldLeaveTheEnemy_whenTheWalkUpToItWasRefused() {
            bot.see(monster(1, CombatBehaviour.ENGAGE_RANGE + 100));
            bot.see(monster(2, -CombatBehaviour.ENGAGE_RANGE - 200));
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);

            bot.failed.put(IntentKind.MOVE_TO, 1L);
            final Intent actual = slots(behaviour, 10).stream()
                    .filter(MoveTo.class::isInstance)
                    .findFirst()
                    .orElse(null);

            assertThat(actual)
                    .isEqualTo(new MoveTo(
                            monster(2, -CombatBehaviour.ENGAGE_RANGE - 200).position()));
        }

        @ParameterizedTest(name = "run speed {0}")
        @ValueSource(doubles = {0, -120})
        void next_shouldNotWalk_untilTheRunSpeedIsPositive(double runSpeed) {
            bot.runSpeed = runSpeed;
            bot.see(monster(1, CombatBehaviour.ENGAGE_RANGE + 100));
            final CombatBehaviour behaviour = behaviour();

            assertThat(behaviour.next(bot, random)).isNull();
            bot.runSpeed = 120;

            assertThat(behaviour.next(bot, random))
                    .as("no walk was waited out at the unknown speed")
                    .isInstanceOf(MoveTo.class);
        }
    }

    @Nested
    class NoEnemy {
        @Test
        void next_shouldNotWalkToWhereItStands() {
            final Position other = HOME.toBuilder().x(300).build();
            final CombatBehaviour behaviour = new CombatBehaviour(SKILL, MONSTERS, List.of(HOME, other));

            assertThat(behaviour.next(bot, random)).isEqualTo(new MoveTo(other));
        }

        @Test
        void next_shouldWaitOutTheWalkAtItsOwnSpeed() {
            bot.runSpeed = 115;
            final Position walk = HOME.toBuilder().x(1_200).build();
            final CombatBehaviour behaviour = new CombatBehaviour(SKILL, MONSTERS, List.of(walk));
            behaviour.next(bot, random);

            assertThat(slots(behaviour, 11)).containsOnlyNulls();
            assertThat(behaviour.next(bot, random)).isEqualTo(new MoveTo(walk));
        }

        @Test
        void next_shouldWait_whenTheBehaviourDoesNotWander() {
            assertThat(behaviour().next(bot, random)).isNull();
        }

        @Test
        void next_shouldWalkToOneOfItsPoints_whenTheBehaviourHasSome() {
            final Position walk = HOME.toBuilder().x(300).z(-40).build();
            final CombatBehaviour behaviour = new CombatBehaviour(SKILL, MONSTERS, List.of(walk));

            assertThat(behaviour.next(bot, random)).isEqualTo(new MoveTo(walk));
        }
    }

    @Nested
    class Death {
        @Test
        void next_shouldFightWhereItFell_afterTheRevival() {
            bot.dead = true;
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);
            bot.dead = false;
            bot.position = HOME.toBuilder().x(1_200).build();
            bot.see(monster(1, 1_250));

            assertThat(behaviour.next(bot, random)).isEqualTo(new Attack(1));
        }

        @Test
        void next_shouldReviveOnce_whenDead() {
            bot.dead = true;
            final CombatBehaviour behaviour = behaviour();

            assertThat(behaviour.next(bot, random)).isEqualTo(new ResurrectInPlace());
            assertThat(behaviour.next(bot, random)).isNull();
        }

        @Test
        void next_shouldAskAgain_whenTheRevivalFailed() {
            bot.dead = true;
            final CombatBehaviour behaviour = behaviour();
            behaviour.next(bot, random);

            bot.failed.put(IntentKind.RESURRECT_IN_PLACE, 1L);

            assertThat(behaviour.next(bot, random)).isEqualTo(new ResurrectInPlace());
        }

        @Test
        void next_shouldWait_whileACastRuns() {
            bot.casting = true;
            bot.see(monster(1, 100));

            assertThat(behaviour().next(bot, random)).isNull();
        }
    }

    private CombatBehaviour behaviour() {
        return new CombatBehaviour(SKILL, MONSTERS, List.of());
    }

    private List<Intent> slots(CombatBehaviour behaviour, int count) {
        final List<Intent> intents = new ArrayList<>();
        for (int slot = 0; slot < count; slot++) {
            intents.add(behaviour.next(bot, random));
        }
        return intents;
    }

    private static ObjectSeen monster(int objectId, int x) {
        return ObjectSeen.builder()
                .objectId(objectId)
                .kind(ObjectSeen.Kind.MONSTER)
                .position(HOME.toBuilder().x(x).build())
                .build();
    }

    private static ObjectSeen npc(int objectId, int x) {
        return monster(objectId, x).toBuilder().kind(ObjectSeen.Kind.NPC).build();
    }
}
