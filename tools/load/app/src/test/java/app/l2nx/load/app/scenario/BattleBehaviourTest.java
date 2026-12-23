/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.bot.intent.Attack;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.LeaveWorld;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.ResurrectInPlace;
import app.l2nx.load.bot.intent.UseItem;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.CharacterTeam;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.ObjectSeen;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class BattleBehaviourTest {
    private static final Position CENTER =
            Position.builder().x(149_498).y(46_045).z(-3_400).build();
    private static final int RADIUS = 650;
    private static final CharacterKit FIGHTER = CharacterKit.of(0);
    private static final CharacterKit MAGE = CharacterKit.of(2);
    private static final int MINUTE = 120;

    private final FakeBot bot = new FakeBot(CENTER);
    private final SplittableRandom random = new SplittableRandom(1);

    @Nested
    class Rates {
        @Test
        void next_shouldKeepTheRatesOfTheBattle() {
            bot.see(enemy(1, 40));
            bot.see(enemy(2, 80));

            final List<Intent> actual = slots(behaviour(FIGHTER, BattleRates.NORMAL), 4 * MINUTE);

            assertThat(count(actual, MoveTo.class)).isBetween(50, 60);
            assertThat(actual)
                    .filteredOn(new UseSkill(FIGHTER.skillId())::equals)
                    .hasSizeBetween(50, 60);
            assertThat(actual)
                    .filteredOn(new UseSkill(FIGHTER.selfBuffSkillId())::equals)
                    .hasSizeBetween(3, 4);
            assertThat(actual)
                    .filteredOn(new UseItem(CharacterKit.LEATHER_BOOTS)::equals)
                    .hasSizeBetween(3, 4);
            assertThat(actual)
                    .filteredOn(new UseItem(CharacterKit.HASTE_POTION)::equals)
                    .hasSizeBetween(3, 4);
        }

        @Test
        void next_shouldLetAMageWalk_thoughACastTakesFourSeconds() {
            bot.see(enemy(1, 40));
            final BattleBehaviour behaviour = behaviour(MAGE, BattleRates.NORMAL);
            int walks = 0;
            int casts = 0;
            int castSlots = 0;
            for (int slot = 0; slot < 4 * MINUTE; slot++) {
                bot.casting = castSlots-- > 0;
                final Intent intent = behaviour.next(bot, random);
                if (intent instanceof MoveTo) {
                    walks++;
                } else if (intent instanceof UseSkill) {
                    casts++;
                    castSlots = 8;
                }
            }

            assertThat(walks).as("one in 5 to 6 s").isGreaterThan(38);
            assertThat(casts).isGreaterThan(38);
        }

        @Test
        void next_shouldHitAnAreaWithTwoOfFiveSkills_whenTheMageFightsAHeavyBattle() {
            bot.see(enemy(1, 40));
            bot.see(enemy(2, 80));

            final List<Intent> actual = slots(behaviour(MAGE, BattleRates.HEAVY), 4 * MINUTE);

            final int area = count(actual, new UseSkill(MAGE.areaSkillId()));
            final int single = count(actual, new UseSkill(MAGE.skillId()));
            assertThat(area).isPositive();
            assertThat((double) area / (area + single)).isBetween(0.35, 0.45);
            assertThat(count(actual, new UseSkill(MAGE.slowSkillId()))).isPositive();
        }

        @Test
        void next_shouldOnlyWalk_whenTheCrowdGathers() {
            bot.see(enemy(1, 40));

            final List<Intent> actual = slots(
                    new BattleBehaviour(CENTER, RADIUS, FIGHTER, BattleRates.WALKS_ONLY, seen -> false), 4 * MINUTE);

            assertThat(actual).hasOnlyElementsOfType(MoveTo.class).hasSizeBetween(59, 60);
        }

        @Test
        void next_shouldNotActInStep_whenTheRandomGeneratorsDiffer() {
            final Set<Integer> first = new HashSet<>();
            for (int seed = 0; seed < 20; seed++) {
                final BattleBehaviour behaviour = behaviour(FIGHTER, BattleRates.NORMAL);
                final SplittableRandom own = new SplittableRandom(seed);
                int slot = 0;
                while (!new UseItem(CharacterKit.LEATHER_BOOTS).equals(behaviour.next(bot, own))) {
                    slot++;
                }
                first.add(slot);
            }

            assertThat(first).hasSizeGreaterThan(10);
        }
    }

    @Nested
    class Fight {
        @Test
        void next_shouldWalkInsideTheRingOnly_whenTheBotStandsAtItsEdge() {
            bot.position = CENTER.toBuilder().x(CENTER.x() + RADIUS).build();

            final List<Intent> actual = slots(behaviour(FIGHTER, BattleRates.HEAVY), 4 * MINUTE);

            assertThat(actual).filteredOn(MoveTo.class::isInstance).isNotEmpty().allSatisfy(intent -> {
                final Position to = ((MoveTo) intent).destination();
                assertThat(Math.hypot(to.x() - CENTER.x(), to.y() - CENTER.y())).isLessThanOrEqualTo(RADIUS);
            });
        }

        @Test
        void next_shouldTakeAnotherTarget_whenItsTimeCame() {
            bot.see(enemy(1, 40));
            bot.see(enemy(2, 80));

            final List<Intent> actual = slots(
                    behaviour(
                            FIGHTER,
                            BattleRates.HEAVY.toBuilder()
                                    .walk(BattleRates.NEVER)
                                    .build()),
                    MINUTE);

            assertThat(actual).contains(new Attack(1), new Attack(2));
        }

        @Test
        void next_shouldWait_whileCasting() {
            bot.see(enemy(1, 40));
            bot.casting = true;

            assertThat(slots(behaviour(FIGHTER, BattleRates.HEAVY), MINUTE)).isEmpty();
        }

        @Test
        void next_shouldDrinkMana_whenTheManaIsLow() {
            bot.mp = BattleBehaviour.LOW_MP - 1;

            assertThat(slots(behaviour(MAGE, BattleRates.HEAVY), MINUTE))
                    .contains(new UseItem(CharacterKit.MANA_POTION));
        }
    }

    @Nested
    class Death {
        @Test
        void next_shouldGetUpInPlaceOnce_whenTheBotDies() {
            bot.dead = true;

            assertThat(slots(behaviour(FIGHTER, BattleRates.NORMAL), MINUTE)).containsExactly(new ResurrectInPlace());
        }

        @Test
        void next_shouldLeaveTheWorldAfterTheFight_thenGetUp_whenItsTimeCame() {
            final BattleBehaviour behaviour =
                    behaviour(FIGHTER, BattleRates.HEAVY.toBuilder().leave(1).build());
            bot.dead = true;

            assertThat(slots(behaviour, BattleBehaviour.LEAVE_WAIT)).isEmpty();
            assertThat(behaviour.next(bot, random)).isEqualTo(new LeaveWorld());
            bot.waiting.add(IntentKind.LEAVE_WORLD);
            assertThat(behaviour.next(bot, random))
                    .as("not up before it has left")
                    .isNull();
            bot.waiting.clear();
            assertThat(behaviour.next(bot, random)).as("back in the world").isEqualTo(new ResurrectInPlace());
        }
    }

    private static BattleBehaviour behaviour(CharacterKit kit, BattleRates rates) {
        return new BattleBehaviour(CENTER, RADIUS, kit, rates, seen -> seen.kind() == ObjectSeen.Kind.CHARACTER);
    }

    private List<Intent> slots(BattleBehaviour behaviour, int slots) {
        final List<Intent> intents = new ArrayList<>();
        for (int i = 0; i < slots; i++) {
            final Intent intent = behaviour.next(bot, random);
            if (intent != null) {
                intents.add(intent);
            }
        }
        return intents;
    }

    private static int count(List<Intent> intents, Class<? extends Intent> type) {
        return (int) intents.stream().filter(type::isInstance).count();
    }

    private static int count(List<Intent> intents, Intent intent) {
        return (int) intents.stream().filter(intent::equals).count();
    }

    private static ObjectSeen enemy(int objectId, int distance) {
        return ObjectSeen.builder()
                .objectId(objectId)
                .kind(ObjectSeen.Kind.CHARACTER)
                .position(CENTER.toBuilder().x(CENTER.x() + distance).build())
                .team(CharacterTeam.ofIndex(1))
                .dead(false)
                .build();
    }
}
