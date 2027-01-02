/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Rune.RuneCastle.Venom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillFinished;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.siege.CastleSiegeBegan;
import app.l2nx.highfive.siege.CastleSiegeEnded;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Calendar;
import java.util.Deque;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class VenomTest {
    // A loop per test: a siege leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int RUNE = 8;
    private static final int VENOM = 29054;
    private static final int CUBIC = 29055;
    private static final int GATEKEEPER = 35506;
    private static final SkillHolder STRIKE = new SkillHolder(4993, 1);
    private static final SkillHolder STORM = new SkillHolder(4994, 1);
    private static final SkillHolder TELEPORT = new SkillHolder(4995, 1);
    private static final SkillHolder RANGE_TELEPORT = new SkillHolder(4996, 1);
    private static final Location LAIR = new Location(11882, -49216, -3008);
    private static final Location THRONE = new Location(11025, -49152, -537);
    private static final Duration TOWER_LOOK = Duration.ofSeconds(30);
    private static final Duration PLACE_LOOK = Duration.ofSeconds(10);

    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final Castle castle = mock(Castle.class);
    private final Siege siege = mock(Siege.class);
    private final Deque<Integer> rolls = new ArrayDeque<>();
    private int nextHandle = 1_000;
    private MockedStatic<World> world;
    private FixedClockBinding clock;
    private ScriptPlay play;
    private Attackable venom;
    private Player player;

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                throw new AssertionError("a draw the test does not know");
            }

            @Override
            public int nextInt(int bound) {
                return rolls.remove();
            }
        };
        clock = FixedClockBinding.bind(WorldLoopExtension.callInPass(ClockBridge::clock), () -> dice);
        world = mockStatic(World.class);
        when(castle.getResidenceId()).thenReturn(RUNE);
        when(castle.getSiege()).thenReturn(siege);
        play = new ScriptPlay(new Venom(ScriptPlay.timers(), spawns, movements, ai, casting, speech));
        venom = npc(VENOM);
        when(spawns.find(VENOM)).thenReturn(venom);
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> npc(call.getArgument(0)));
        player = enter();
    }

    @AfterEach
    void tearDown() {
        play.close();
        world.close();
        clock.close();
    }

    private Attackable npc(int npcId) {
        final Attackable npc = StandIns.withVitals(play.npc(npcId));
        when(npc.getCastle()).thenReturn(castle);
        when(npc.getMaxHp()).thenReturn(900);
        when(npc.getMaxMp()).thenReturn(300);
        when(npc.getCurrentHp()).thenReturn(900.0);
        when(npc.isInsideZone(ZoneId.SIEGE)).thenReturn(true);
        return npc;
    }

    private Player enter() {
        final Player entered = play.player();
        final int handle = nextHandle++;
        when(entered.getObjectId()).thenReturn(handle);
        world.when(() -> World.getPlayer(handle)).thenReturn(entered);
        return entered;
    }

    private void setStatus(long status) {
        WorldLoopExtension.runInPass(() -> ServerValue.named("Venom", "status").set(status));
    }

    private long status() {
        return WorldLoopExtension.callInPass(
                () -> ServerValue.named("Venom", "status").get());
    }

    private void beginSiege(int towers) {
        when(siege.isInProgress()).thenReturn(true);
        when(siege.getControlTowerCount()).thenReturn(towers);
        play.happens(new CastleSiegeBegan(RUNE));
    }

    private void endSiege() {
        when(siege.isInProgress()).thenReturn(false);
        play.happens(new CastleSiegeEnded(RUNE));
    }

    private void roll(int... next) {
        rolls.clear();
        for (int number : next) {
            rolls.add(number);
        }
    }

    private void castOn(Player target, SkillHolder cast) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(cast.getSkillId());
        final OnNpcSkillFinished finished = OnNpcSkillFinished.builder()
                .caster(venom)
                .target(target)
                .skill(skill)
                .build();
        WorldLoopExtension.runInPass(() -> venom.getTemplate()
                .getListeners(EventType.ON_NPC_SKILL_FINISHED)
                .forEach(listener -> listener.executeEvent(finished)));
        play.pass(Duration.ZERO);
    }

    @Nested
    class InTheDungeon {
        @Test
        void spawn_shouldHoldBackHisTeleports_andShout() {
            play.spawn(venom);

            verify(casting).holdBack(eq(venom), eq(TELEPORT), any());
            verify(casting).holdBack(eq(venom), eq(RANGE_TELEPORT), any());
            verify(speech)
                    .shout(
                            venom,
                            NpcStringId
                                    .WHO_DARES_TO_COVET_THE_THRONE_OF_OUR_CASTLE_LEAVE_IMMEDIATELY_OR_YOU_WILL_PAY_THE_PRICE_OF_YOUR_AUDACITY_WITH_YOUR_VERY_OWN_BLOOD);
            verify(ai).neverReturn(venom);
            verify(spawns, never()).despawn(any());
        }

        /** He is back with the next siege only. */
        @Test
        void spawn_shouldBeUndone_onceHeIsDead() {
            setStatus(1);

            play.spawn(venom);

            verify(spawns).despawn(venom);
            verifyNoInteractions(speech);
        }

        @ParameterizedTest(name = "the status of Venom: {0}")
        @ValueSource(longs = {0, 1})
        void gatekeeper_shouldStay_whetherVenomLivesOrNot(long status) {
            setStatus(status);

            play.spawn(npc(GATEKEEPER));

            verify(spawns, never()).despawn(any());
        }

        @ParameterizedTest(name = "a siege in {0} ms: {1}")
        @CsvSource({"86400000, false", "86399999, true", "1, true", "0, false"})
        void gatekeeper_shouldOpenTheWay_inTheLast24HoursBeforeASiege(long until, boolean opens) {
            final Calendar date = Calendar.getInstance();
            date.setTimeInMillis(WorldLoopExtension.WALL_START.toEpochMilli() + until);
            when(castle.getSiegeDate()).thenReturn(date);
            final Attackable gatekeeper = npc(GATEKEEPER);

            play.firstTalk(player, gatekeeper);
            play.talk(player, gatekeeper);

            final String refusal = opens ? null : "35506-02.html";
            assertThat(play.pagesOf(player))
                    .containsExactlyElementsOf(Stream.of("35506.html", refusal)
                            .filter(page -> page != null)
                            .toList());
            verify(movements, times(opens ? 1 : 0)).teleport(player, new Location(12589, -49044, -3008));
        }

        @ParameterizedTest(name = "in a siege: {0}")
        @ValueSource(booleans = {false, true})
        void death_shouldBeRemembered_andBringACubicOutsideOfASiege(boolean inASiege) {
            when(siege.isInProgress()).thenReturn(inASiege);
            final Attackable cubic = npc(CUBIC);
            doReturn(cubic).when(spawns).spawn(CUBIC, new Location(12047, -49211, -3009));

            play.die(venom);
            assertThat(status()).isOne();
            play.kill(player, venom);

            verify(speech).shout(venom, NpcStringId.IT_S_NOT_OVER_YET_IT_WON_T_BE_OVER_LIKE_THIS_NEVER);
            verify(spawns, times(inASiege ? 0 : 1)).spawn(anyInt(), any());
            play.pass(Duration.ofSeconds(119));
            verify(spawns, never()).despawn(any());
            play.pass(Duration.ofSeconds(1));
            verify(spawns, times(inASiege ? 0 : 1)).despawn(cubic);
        }

        @Test
        void cubic_shouldLeadToTown() {
            final Attackable cubic = npc(CUBIC);

            play.firstTalk(player, cubic);
            play.talk(player, cubic);

            assertThat(play.pagesOf(player)).containsExactly("29055.html");
            verify(movements).toTown(player);
        }
    }

    @Nested
    class InASiege {
        @Test
        void begin_shouldGiveHimAllHisStrength() {
            WorldLoopExtension.runInPass(() -> venom.vitals().setHp(10, 900));

            beginSiege(4);

            assertThat(WorldLoopExtension.callInPass(() -> venom.vitals().hp())).isEqualTo(900.0);
            assertThat(WorldLoopExtension.callInPass(() -> venom.vitals().mp())).isEqualTo(300.0);
            verify(casting).makeReady(venom, TELEPORT);
            verify(casting).makeReady(venom, RANGE_TELEPORT);
        }

        @Test
        void siegeOfAnotherCastle_shouldNotBotherHim() {
            play.happens(new CastleSiegeBegan(RUNE - 1));
            play.happens(new CastleSiegeEnded(RUNE - 1));
            play.pass(TOWER_LOOK);

            verifyNoInteractions(casting, movements, ai);
            verify(spawns, never()).spawn(anyInt(), any());
        }

        /** Every 30 seconds he asks for the towers, one left is as good as none. */
        @Test
        void venom_shouldGoToTheThrone_onceTheTowersHaveFallen() {
            final Attackable gatekeeper = npc(GATEKEEPER);
            when(spawns.find(GATEKEEPER)).thenReturn(gatekeeper);
            beginSiege(2);
            play.pass(TOWER_LOOK);
            verify(movements, never()).teleport(any(), any());

            when(siege.getControlTowerCount()).thenReturn(1);
            play.pass(Duration.ofSeconds(29));
            verify(movements, never()).teleport(any(), any());
            play.pass(Duration.ofSeconds(1));
            verify(movements).teleport(venom, THRONE);
            verify(speech)
                    .shout(
                            gatekeeper,
                            NpcStringId
                                    .OH_NO_THE_DEFENSES_HAVE_FAILED_IT_IS_TOO_DANGEROUS_TO_REMAIN_INSIDE_THE_CASTLE_FLEE_EVERY_MAN_FOR_HIMSELF);

            play.pass(Duration.ofMinutes(1));
            verify(movements).teleport(venom, THRONE);
            verify(speech, times(1)).shout(eq(gatekeeper), any());
        }

        @Test
        void venom_shouldBeBroughtBackToTheThrone_whenHeStandsOutsideOfTheSiegeZone() {
            beginSiege(0);
            play.pass(TOWER_LOOK);
            clearInvocations(movements);
            when(venom.isInsideZone(ZoneId.SIEGE)).thenReturn(false);
            when(venom.isTeleporting()).thenReturn(true);
            play.pass(PLACE_LOOK);
            verify(movements, never()).teleport(any(), any());

            when(venom.isTeleporting()).thenReturn(false);
            play.pass(PLACE_LOOK);
            verify(movements).teleport(venom, THRONE);

            when(venom.isInsideZone(ZoneId.SIEGE)).thenReturn(true);
            play.pass(PLACE_LOOK);
            verify(movements).teleport(venom, THRONE);
        }

        @Test
        void body_shouldStayWhereItLies_whenTheTowersFall() {
            final Attackable gatekeeper = npc(GATEKEEPER);
            when(spawns.find(GATEKEEPER)).thenReturn(gatekeeper);
            beginSiege(0);
            when(venom.isDead()).thenReturn(true);
            play.die(venom);

            play.pass(TOWER_LOOK);
            play.pass(PLACE_LOOK);

            verifyNoInteractions(movements, speech);
        }

        @Test
        void body_shouldStayWhereItLies_onceHeHasFallenAtTheThrone() {
            beginSiege(0);
            play.pass(TOWER_LOOK);
            clearInvocations(movements);
            when(venom.isInsideZone(ZoneId.SIEGE)).thenReturn(false);
            when(venom.isDead()).thenReturn(true);
            play.die(venom);

            play.pass(PLACE_LOOK);

            verifyNoInteractions(movements);
        }

        @Test
        void end_shouldBringTheLivingOneBack_withoutHisTeleports() {
            setStatus(1);
            beginSiege(0);
            play.pass(TOWER_LOOK);
            clearInvocations(movements);

            endSiege();

            assertThat(status()).isZero();
            verify(ai).giveUp(venom);
            verify(movements).teleport(venom, LAIR);
            verify(casting).holdBack(eq(venom), eq(TELEPORT), any());
            verify(casting).holdBack(eq(venom), eq(RANGE_TELEPORT), any());
            verify(spawns, never()).spawn(anyInt(), any());
            when(venom.isInsideZone(ZoneId.SIEGE)).thenReturn(false);
            play.pass(TOWER_LOOK);
            verify(movements, times(1)).teleport(any(), any());
        }

        /** A dead one would be sent away at once if the status still said so. */
        @ParameterizedTest(name = "his body lies there: {0}")
        @ValueSource(booleans = {true, false})
        void end_shouldBringAnotherOne_whenHeIsDead(boolean bodyLiesThere) {
            setStatus(1);
            when(venom.isDead()).thenReturn(true);
            when(spawns.find(VENOM)).thenReturn(bodyLiesThere ? venom : null);
            doAnswer(_ -> {
                        assertThat(ServerValue.named("Venom", "status").get()).isZero();
                        return npc(VENOM);
                    })
                    .when(spawns)
                    .spawn(VENOM, LAIR);

            endSiege();

            verify(spawns).spawn(VENOM, LAIR);
            verify(movements, never()).teleport(any(), any());
        }
    }

    /** The news of his kill comes seconds after his death. */
    @Test
    void newVenom_shouldBeStoredAsAlive_whenTheSiegeEndsBeforeTheNewsOfTheKill() {
        beginSiege(4);
        when(venom.isDead()).thenReturn(true);
        play.die(venom);

        endSiege();
        play.kill(player, venom);

        verify(spawns).spawn(VENOM, LAIR);
        assertThat(status()).isZero();
    }

    @Nested
    class Struck {
        @ParameterizedTest(name = "siege {0}, {1} HP, {2} away, casting {3}, rolls {4}: {5}")
        @CsvSource({
            "true, 900, 0, false, '24', 4995",
            "true, 900, 0, true, '24', 4995",
            "true, 900, 0, false, '25 9', 4994",
            "true, 299, 0, false, '25 24', 4996",
            "true, 299, 0, false, '25 25 9', 4994",
            "true, 300, 0, false, '25 9', 4994",
            "true, 299, 0, true, '25 24 9', 0",
            "false, 1, 301, false, '9', 4993",
            "false, 1, 301, false, '10 9', 4994",
            "false, 1, 300, false, '9', 4994",
            "false, 1, 300, false, '10', 0",
            "false, 1, 301, true, '9 9', 0"
        })
        void blow_shouldBringASkill_byTheFirstRowThatHolds(
                boolean inASiege, double hp, double distance, boolean isCasting, String dice, int skill) {
            if (inASiege) {
                beginSiege(4);
            }
            when(venom.getCurrentHp()).thenReturn(hp);
            when(venom.calculateDistance2D(player)).thenReturn(distance);
            when(venom.isCastingNow()).thenReturn(isCasting);
            roll(Stream.of(dice.split(" ")).mapToInt(Integer::parseInt).toArray());

            play.attack(player, venom, true);

            assertThat(rolls).isEmpty();
            verify(casting, times(skill == 0 ? 0 : 1)).cast(any(), any(), any());
            Stream.of(STRIKE, STORM, TELEPORT, RANGE_TELEPORT)
                    .filter(known -> known.getSkillId() == skill)
                    .forEach(known -> verify(casting).cast(venom, player, known));
        }
    }

    @Nested
    class Thrown {
        @ParameterizedTest(name = "a roll of {0}: near {1} {2} {3}, {4} at most")
        @CsvSource({"0, 12860, -49158, 976, 650", "10, 15538, -49153, -1056, 200"})
        void teleport_shouldThrowThePlayer_andHeForgivesThem(int roll, int x, int y, int z, int spread) {
            roll(roll);

            castOn(player, TELEPORT);

            verify(movements).teleportNear(player, new Location(x, y, z), spread);
            verify(ai).forgive(venom, player);
        }

        @Test
        void teleport_shouldLeaveTheDeadWhereTheyLie() {
            when(player.isDead()).thenReturn(true);

            castOn(player, TELEPORT);

            verifyNoInteractions(movements);
        }

        @Test
        void strike_shouldThrowNobody() {
            castOn(player, STRIKE);

            verifyNoInteractions(movements, ai);
        }

        @Test
        void rangeTeleport_shouldMeasureFromWhereItsTargetStood_andThrowEachOnce() {
            beginSiege(4);
            roll(0);
            play.approach(player, venom, false);
            final Player near = notice(0);
            final double[] distance = {0};
            when(player.calculateDistance3D(near)).thenAnswer(_ -> distance[0]);
            doAnswer(_ -> {
                        distance[0] = 5_000;
                        return null;
                    })
                    .when(movements)
                    .teleportNear(eq(player), any(), anyInt());
            roll(0, 1);

            castOn(player, RANGE_TELEPORT);

            verify(movements).teleportNear(eq(player), any(), anyInt());
            verify(movements).teleportNear(eq(near), any(), anyInt());
        }

        @Test
        void rangeTeleport_shouldThrowWhomHeHasNoticed_within250() {
            beginSiege(4);
            final Player near = notice(0);
            final Player far = notice(0);
            final Player unnoticed = notice(1);
            when(player.calculateDistance3D(near)).thenReturn(250.0);
            when(player.calculateDistance3D(far)).thenReturn(250.1);
            roll(0, 1);

            castOn(player, RANGE_TELEPORT);

            verify(movements).teleportNear(player, new Location(12860, -49158, 976), 650);
            verify(movements).teleportNear(near, new Location(14878, -51339, 1024), 100);
            verify(ai).forgive(venom, near);
            verify(movements, never()).teleportNear(eq(far), any(), anyInt());
            verify(movements, never()).teleportNear(eq(unnoticed), any(), anyInt());

            clearInvocations(movements);
            when(player.calculateDistance3D(far)).thenReturn(0.0);
            roll(0);
            castOn(player, RANGE_TELEPORT);
            verify(movements, never()).teleportNear(eq(far), any(), anyInt());
        }

        @Test
        void venom_shouldNoticeTenAtMost() {
            beginSiege(4);
            for (int i = 0; i < 9; i++) {
                notice(0);
            }
            final Player tenth = notice(0);
            final Player eleventh = enter();
            play.approach(eleventh, venom, false);

            roll(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
            castOn(player, RANGE_TELEPORT);

            verify(movements).teleportNear(eq(tenth), any(), anyInt());
            verify(movements, never()).teleportNear(eq(eleventh), any(), anyInt());
            assertThat(rolls).isEmpty();
        }

        @Test
        void venom_shouldNoticeNobody_outsideOfASiege_norASummonOrADeadPlayer() {
            play.approach(player, venom, false);
            beginSiege(4);
            play.approach(player, venom, true);
            final Player dead = enter();
            when(dead.isDead()).thenReturn(true);
            roll(0);
            play.approach(dead, venom, false);
            when(dead.isDead()).thenReturn(false);

            final Player other = enter();
            roll(0);
            castOn(other, RANGE_TELEPORT);

            verify(movements).teleportNear(eq(other), any(), anyInt());
            verify(movements, never()).teleportNear(eq(player), any(), anyInt());
            verify(movements, never()).teleportNear(eq(dead), any(), anyInt());
        }

        private Player notice(int roll) {
            final Player comer = enter();
            roll(roll);
            play.approach(comer, venom, false);
            return comer;
        }
    }
}
