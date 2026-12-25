/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.app.seed.model.SiegeArmy;
import app.l2nx.load.app.seed.place.SiegePlaces;
import app.l2nx.load.bot.intent.AdminCommand;
import app.l2nx.load.bot.intent.Attack;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.InviteToParty;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.DoorSeen;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.scenario.LoadBehaviour;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SiegeLoadScenarioTest {
    private static final int BOTS = 1_000;
    private static final int DEFENDER = 1;
    private static final int DEAD_DEFENDER = 3;
    private static final int ATTACKER = 121;
    private static final int STEPS = 1_000;
    private static final int GATE = 77;
    private static final Duration GATES_STAND = Duration.ofSeconds(30);

    private final SiegeArmy army = new SiegeArmy("giran", 5, 10, false, BOTS);
    private final SiegePlaces places = army.places();

    @Nested
    class Behaviour {
        @Test
        void marshal_shouldBeginTheSiege_andOpenTheGates_whenNobodyBreaksThem() {
            final SiegeLoadScenario scenario = new SiegeLoadScenario(army, 100, 0, GATES_STAND, null, "bot");

            final List<Intent> actual = play(scenario, SiegeArmy.MARSHAL, 40);

            assertThat(play(scenario, SiegeArmy.MARSHAL, 30)).containsExactly(new AdminCommand("startsiege giran"));
            assertThat(actual)
                    .containsExactly(
                            new AdminCommand("startsiege giran"),
                            new AdminCommand("open 23220001"),
                            new AdminCommand("open 23220002"),
                            new AdminCommand("open 23220005"),
                            new AdminCommand("open 23220006"));
        }

        @Test
        void marshal_shouldOpenTheOtherGates_onceTheOuterOneHasFallen() {
            final SiegeLoadScenario scenario = new SiegeLoadScenario(army, 100, 0, GATES_STAND, null, "bot");
            final FakeBot striker = new FakeBot(army.position(ATTACKER));
            striker.index = ATTACKER;
            places.outerGate().forEach(door -> striker.doors.put(door, new DoorSeen(door, GATE, true)));
            final LoadBehaviour behaviour = scenario.behaviour(striker);
            assertThat(play(behaviour, striker, STEPS)).contains(new Attack(GATE));
            places.outerGate().forEach(door -> striker.doors.put(door, new DoorSeen(door, GATE, false)));
            play(behaviour, striker, 1);

            assertThat(play(scenario, SiegeArmy.MARSHAL, 15)).contains(new AdminCommand("open 23220006"));
        }

        @Test
        void attacker_shouldWaitBeforeTheWall_untilTheGatesAreOpen() {
            final SiegeLoadScenario scenario = new SiegeLoadScenario(army, 0, 100, GATES_STAND, null, "bot");

            assertThat(goals(play(scenario, ATTACKER, STEPS)))
                    .isNotEmpty()
                    .doesNotContainAnyElementsOf(places.inside());
            play(scenario, SiegeArmy.MARSHAL, 40);
            assertThat(goals(play(scenario, ATTACKER, STEPS))).containsAnyElementsOf(places.inside());
        }

        @Test
        void defender_shouldStayBetweenTheWalls() {
            final SiegeLoadScenario scenario = new SiegeLoadScenario(army, 0, 100, GATES_STAND, null, "bot");

            assertThat(goals(play(scenario, DEFENDER, STEPS))).isNotEmpty().allMatch(places.inside()::contains);
        }

        @Test
        void fighter_shouldAttackOnlyTheOtherSide() {
            final SiegeLoadScenario scenario = new SiegeLoadScenario(army, 100, 0, GATES_STAND, null, "bot");

            assertThat(play(scenario, DEFENDER, STEPS))
                    .contains(new Attack(ATTACKER))
                    .noneMatch(new Attack(2)::equals);
        }

        @Test
        void healer_shouldRaiseTheDeadOfItsSide() {
            final SiegeLoadScenario scenario = new SiegeLoadScenario(army, 50, 20, GATES_STAND, null, "bot");
            final int healer =
                    IntStream.range(1, 121).filter(army::heals).findFirst().orElseThrow();

            assertThat(play(scenario, healer, 60))
                    .contains(new UseSkill(CharacterKit.RESURRECTION, DEAD_DEFENDER))
                    .noneMatch(intent -> intent instanceof UseSkill skill && skill.targetObjectId() == ATTACKER);
        }

        @Test
        void leaderOfAParty_shouldInviteTheOthersByName() {
            final SiegeLoadScenario scenario = new SiegeLoadScenario(army, 0, 0, GATES_STAND, null, "bot");

            assertThat(play(scenario, DEFENDER, 40))
                    .startsWith(new InviteToParty("bots2"), new InviteToParty("bots3"))
                    .contains(new InviteToParty("bots9"))
                    .doesNotContain(new InviteToParty("bots10"));
            assertThat(play(scenario, DEFENDER + 1, 40)).isEmpty();
        }

        @Test
        void leaderOfTheAttack_shouldPutUpTheHeadquarters_beforeTheWall() {
            final SiegeLoadScenario scenario = new SiegeLoadScenario(army, 0, 0, GATES_STAND, null, "bot");

            assertThat(play(scenario, ATTACKER, STEPS)).contains(new UseSkill(247));
            assertThat(play(scenario, ATTACKER + 1, STEPS)).doesNotContain(new UseSkill(247));
        }

        @Test
        void parts_shouldHaveTheirShareOnBothSides() {
            final SiegeLoadScenario scenario = new SiegeLoadScenario(army, 0, 20, GATES_STAND, null, "bot");

            final long walkers = IntStream.rangeClosed(1, 100)
                    .filter(index -> !army.heals(index))
                    .filter(index -> play(scenario, index, 50).stream().anyMatch(MoveTo.class::isInstance))
                    .count();

            assertThat(walkers).isEqualTo(20);
        }
    }

    @Nested
    class OpensWindow {
        @Test
        void opensWindow_shouldWaitForABlowAtAnEnemy_notAtTheGateNorAtAFriend() {
            final Duration within = Duration.ofMinutes(5);
            final SiegeLoadScenario scenario = new SiegeLoadScenario(army, 50, 20, GATES_STAND, within, "bot");
            final FakeBot bot = new FakeBot(army.position(ATTACKER));
            bot.index = ATTACKER;
            see(bot, DEFENDER);
            see(bot, ATTACKER + 1);

            assertThat(scenario.opensWithin()).isEqualTo(within);
            assertThat(scenario.opensWindow(bot, IntentKind.ATTACK, DEFENDER)).isTrue();
            assertThat(scenario.opensWindow(bot, IntentKind.ATTACK, GATE)).isFalse();
            assertThat(scenario.opensWindow(bot, IntentKind.ATTACK, ATTACKER + 1))
                    .isFalse();
            assertThat(scenario.opensWindow(bot, IntentKind.MOVE_TO, DEFENDER)).isFalse();
        }
    }

    @Nested
    class Requires {
        @Test
        void requires_shouldAskForTheCastle() {
            assertThatThrownBy(() -> new SiegeLoadScenario(null, 50, 20, GATES_STAND, null, "bot").requires())
                    .hasMessageContaining("l2nx.load.siege.castle");
        }
    }

    private List<Intent> play(SiegeLoadScenario scenario, int index, int steps) {
        final FakeBot bot = new FakeBot(army.position(index));
        bot.index = index;
        for (int other : new int[] {2, DEAD_DEFENDER, ATTACKER}) {
            see(bot, other);
        }
        return play(scenario.behaviour(bot), bot, steps);
    }

    private static void see(FakeBot bot, int other) {
        bot.see(ObjectSeen.builder()
                .objectId(other)
                .kind(ObjectSeen.Kind.CHARACTER)
                .position(bot.position)
                .loadBot(other)
                .dead(other == DEAD_DEFENDER)
                .build());
    }

    private static List<Intent> play(LoadBehaviour behaviour, FakeBot bot, int steps) {
        final SplittableRandom random = new SplittableRandom(bot.index);
        final List<Intent> intents = new ArrayList<>();
        for (int step = 0; step < steps; step++) {
            final Intent intent = behaviour.next(bot, random);
            if (intent != null) {
                intents.add(intent);
            }
            if (intent instanceof MoveTo move) {
                bot.position = move.destination();
            }
        }
        return intents;
    }

    private static List<Position> goals(List<Intent> intents) {
        return intents.stream()
                .filter(MoveTo.class::isInstance)
                .map(intent -> ((MoveTo) intent).destination())
                .toList();
    }
}
