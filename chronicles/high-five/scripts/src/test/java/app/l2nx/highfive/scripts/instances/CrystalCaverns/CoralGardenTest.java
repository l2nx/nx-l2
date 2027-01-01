/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CoralGardenTest {
    private static final int CAVERNS = 10;
    private static final int GUIDE = 32_281;
    private static final int GOLEM = 32_328;
    private static final int TEARS = 25_534;
    private static final int IMAGE = 25_535;
    private static final int[] MONSTERS = {22_311, 22_312, 22_313, 22_314, 22_315, 22_316, 22_317};

    private static final int CRYSTAL_FRAGMENT = 9_693;
    private static final int CLEAR_CRYSTAL = 9_697;
    private static final int WATER_DRAGON_SCALE = 2_369;

    private static final int DOOR_OF_TEARS = 24_220_026;
    private static final Location PLACE_OF_TEARS = new Location(144_298, 154_420, -11_854, 32_767);
    private static final Location FIRST_GOLEM = new Location(140_547, 151_670, -11_813, 32_767);
    private static final Location SECOND_GOLEM = new Location(141_941, 151_684, -11_813, 63_371);
    private static final Location GOAL_IN_THE_EAST = new Location(142_999, 151_671, -11_813);
    private static final Location GOAL_IN_THE_WEST = new Location(139_494, 151_668, -11_813);

    private static final Duration A_LOOK = Duration.ofSeconds(2);
    private static final Duration A_MOMENT = Duration.ofMillis(1);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Caverns caverns = mock(Caverns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Speech speech = mock(Speech.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Death death = mock(Death.class);
    private final Drops drops = mock(Drops.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final Set<Integer> openDoors = new HashSet<>();

    private int monstersDrawn;
    private int percent = 99;
    private int draw = 500;
    private int foodLaid = 5_000;
    private FixedClockBinding clock;
    private MockedStatic<Health> health;
    private MockedStatic<Replication> replication;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;
    private Instance run;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(MONSTERS.length)).thenAnswer(_ -> monstersDrawn++ % MONSTERS.length);
        when(dice.nextInt(100)).thenAnswer(_ -> percent);
        when(dice.nextInt(1_000)).thenAnswer(_ -> draw);
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        final MockedStatic<Doors> doors = open(Doors.class);
        doors.when(() -> Doors.open(any()))
                .thenAnswer(call -> openDoors.add(call.<Door>getArgument(0).getId()));
        health = open(Health.class);
        replication = open(Replication.class);

        stage = new DungeonStage();
        play = stage.play(new CoralGarden(
                new Reflections(),
                caverns,
                ScriptPlay.timers(),
                stage.spawns(),
                movements,
                ai,
                speech,
                scenes,
                death,
                drops,
                new Parties()));

        leader = stage.player("Leader");
        member = stage.player("Member");
        stage.party(leader, member);
        run = makeARun();
    }

    private <T> MockedStatic<T> open(Class<T> type) {
        final MockedStatic<T> opened = mockStatic(type);
        statics.add(opened);
        return opened;
    }

    private Instance makeARun() {
        final ReflectionScope<Object> entrance = new Reflections().of(CAVERNS, Object.class, Object::new);
        WorldLoopExtension.runInPass(() -> entrance.enter(leader, new Location(143_348, 148_707, -11_972)));
        final Instance made = stage.dungeon();
        stage.put(member, made.getId());
        when(made.getDoor(anyInt())).thenAnswer(call -> {
            final int number = call.getArgument(0);
            final Door door = mock(Door.class);
            when(door.getId()).thenReturn(number);
            when(door.isOpen()).thenAnswer(_ -> openDoors.contains(number));
            return door;
        });
        return made;
    }

    @AfterEach
    void close() {
        stage.close();
        statics.forEach(MockedStatic::close);
        clock.close();
    }

    private Attackable guide() {
        final Attackable guide = stage.bring(GUIDE, run.getId());
        when(guide.isSpawned()).thenReturn(true);
        return guide;
    }

    private void begin() {
        play.talk(leader, guide());
    }

    private void clearTheGarden() {
        begin();
        stage.npcs(MONSTERS).toList().forEach(monster -> stage.kill(leader, monster));
    }

    private List<Attackable> golems() {
        return stage.npcs(GOLEM).toList();
    }

    private void lookAround() {
        play.pass(A_LOOK);
    }

    private void stand(Attackable golem, Location place) {
        when(golem.getLocation()).thenReturn(place);
        when(golem.calculateDistance2D(any(ILocational.class))).thenAnswer(call -> {
            final ILocational goal = call.getArgument(0);
            return Math.hypot(goal.getX() - place.getX(), goal.getY() - place.getY());
        });
    }

    private GroundItem layFood(Attackable golem, Location place) {
        final GroundItem food = mock(GroundItem.class);
        final int handle = foodLaid++;
        when(food.getObjectId()).thenReturn(handle);
        when(food.getLocation()).thenReturn(place);
        when(drops.nearest(golem, 300, CRYSTAL_FRAGMENT)).thenReturn(food);
        when(World.findObject(handle)).thenReturn(food);
        doAnswer(_ -> {
                    takeAway(golem, food);
                    return null;
                })
                .when(drops)
                .takeAway(food);
        return food;
    }

    private void takeAway(Attackable golem, GroundItem food) {
        final int handle = food.getObjectId();
        when(drops.nearest(golem, 300, CRYSTAL_FRAGMENT)).thenReturn(null);
        when(World.findObject(handle)).thenReturn(null);
    }

    private GroundItem setOutFor(Attackable golem, Location place) {
        final GroundItem food = layFood(golem, place);
        when(ai.intentionOf(golem)).thenReturn(Intention.MOVE_TO);
        lookAround();
        lookAround();
        return food;
    }

    private void arrive(Attackable golem, Location place) {
        stand(golem, place);
        when(ai.intentionOf(golem)).thenReturn(Intention.ACTIVE);
        lookAround();
    }

    private void feed(Attackable golem, Location place) {
        setOutFor(golem, place);
        arrive(golem, place);
    }

    private Attackable openTheDoorOfTears() {
        clearTheGarden();
        feed(golems().getFirst(), GOAL_IN_THE_WEST);
        feed(golems().getLast(), GOAL_IN_THE_EAST);
        return wound(1_000);
    }

    private Attackable wound(int hp) {
        final Attackable tears = stage.last(TEARS);
        when(tears.getMaxHp()).thenReturn(1_000);
        when(tears.getCurrentHp()).thenReturn((double) hp);
        when(tears.getX()).thenReturn(PLACE_OF_TEARS.getX());
        when(tears.getY()).thenReturn(PLACE_OF_TEARS.getY());
        when(tears.getZ()).thenReturn(PLACE_OF_TEARS.getZ());
        return tears;
    }

    private static Skill skill(int id, TargetType targets) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getTargetType()).thenReturn(targets);
        return skill;
    }

    @Nested
    class Begin {
        @Test
        void guide_shouldOpenTheGarden_andGo() {
            final Attackable guide = guide();
            final int reflection = run.getId();

            play.talk(member, guide);

            assertThat(openDoors).containsExactlyInAnyOrder(24_220_024, 24_220_025);
            verify(stage.spawns()).despawn(guide);
            final ArgumentCaptor<Location> places = ArgumentCaptor.forClass(Location.class);
            verify(stage.spawns(), times(37)).spawn(anyInt(), places.capture(), eq(reflection));
            assertThat(places.getAllValues())
                    .doesNotHaveDuplicates()
                    .startsWith(new Location(141_842, 152_556, -11_814, 50_449))
                    .endsWith(new Location(141_095, 150_281, -11_814, 55_186));
            for (int kind : MONSTERS) {
                assertThat(stage.npcs(kind)).isNotEmpty();
            }
        }

        @Test
        void guide_shouldOpenNothing_onceHeHasGone() {
            final Attackable guide = guide();
            when(guide.isSpawned()).thenReturn(false);

            play.talk(member, guide);

            assertThat(openDoors).isEmpty();
            assertThat(stage.npcs(MONSTERS)).isEmpty();
        }

        @Test
        void page_shouldNameTheScript() throws IOException {
            assertThat(Files.readString(Path.of("data/scripts/instances/CrystalCaverns/32281.htm")))
                    .contains("\"bypass -h Script CoralGarden\"")
                    .contains("\"bypass -h Script CrystalCaverns EmeraldSteam\"");
        }

        @Test
        void lastMonster_shouldBringTearsAndTheGolems() {
            begin();
            final List<Attackable> monsters = stage.npcs(MONSTERS).toList();
            monsters.subList(1, monsters.size()).forEach(monster -> stage.kill(leader, monster));
            assertThat(stage.npcs(TEARS, GOLEM)).isEmpty();

            stage.kill(leader, monsters.getFirst());

            verify(stage.spawns()).spawn(TEARS, PLACE_OF_TEARS, run.getId());
            verify(stage.spawns()).spawn(GOLEM, FIRST_GOLEM, run.getId());
            verify(stage.spawns()).spawn(GOLEM, SECOND_GOLEM, run.getId());
        }
    }

    @Nested
    class Golems {
        private Attackable golem;

        @BeforeEach
        void comeToTheGolems() {
            clearTheGarden();
            golem = golems().getFirst();
            stand(golem, FIRST_GOLEM);
        }

        @Test
        void click_shouldOpenNothing() {
            play.firstTalk(leader, golem);

            assertThat(play.pagesOf(leader)).isEmpty();
        }

        @ParameterizedTest(name = "a draw of {0}: {1}")
        @CsvSource({"4, 1", "5, 0"})
        void hungryOne_shouldSaySo_nowAndThen(int drawn, int times) {
            percent = drawn;

            play.pass(A_LOOK.minus(A_MOMENT));
            verifyNoInteractions(speech);
            play.pass(A_MOMENT);

            verify(speech, times(times)).sayInShoutChat(golem, NpcStringId.AH_I_M_HUNGRY);
        }

        @Test
        void golem_shouldEatOneFragmentAfterTheOther() {
            final Location near = new Location(140_300, 151_670, -11_813);
            final Location farther = new Location(140_050, 151_670, -11_813);
            final GroundItem first = layFood(golem, near);
            when(ai.intentionOf(golem)).thenReturn(Intention.MOVE_TO);

            lookAround();
            verifyNoInteractions(movements);
            lookAround();
            verify(movements).moveTo(golem, near);
            lookAround();
            verify(drops, never()).takeAway(any());
            arrive(golem, near);
            verify(drops).takeAway(first);
            verify(movements).stay(golem);

            feed(golem, farther);

            verify(movements).moveTo(golem, farther);
            verify(movements, times(2)).stay(golem);
        }

        @Test
        void golem_shouldGoBack_whenItsFragmentIsTakenAway() {
            final Location food = new Location(140_300, 151_670, -11_813);
            takeAway(golem, setOutFor(golem, food));

            lookAround();
            verify(movements).moveTo(golem, FIRST_GOLEM);
            verify(drops, never()).takeAway(any());
            lookAround();
            verify(movements, never()).stay(golem);
            arrive(golem, FIRST_GOLEM);
            verify(movements).stay(golem);

            feed(golem, food);
            verify(movements, times(2)).moveTo(golem, food);
        }

        @Test
        void golem_shouldGoBack_whenItsFragmentIsLaidElsewhere() {
            final Location place = new Location(140_300, 151_670, -11_813);
            final GroundItem food = setOutFor(golem, place);
            when(food.getLocation()).thenReturn(new Location(140_400, 151_800, -11_813));

            arrive(golem, place);

            verify(movements).moveTo(golem, FIRST_GOLEM);
            verify(drops, never()).takeAway(any());
        }

        @ParameterizedTest(name = "at ({0}, {1}): {2}")
        @CsvSource({"139593, 151668, true", "139594, 151668, false", "142999, 151770, true", "142999, 151771, false"})
        void golem_shouldBeThere_withinAHundredOfItsGoal(int x, int y, boolean isThere) {
            feed(golem, new Location(x, y, -11_700));

            replication.verify(
                    () -> Replication.emit(golem, SkillAnimationPlayed.of(golem, 5441, 1, 1)), times(isThere ? 1 : 0));
            clearInvocations(drops);
            lookAround();
            verify(drops, times(isThere ? 0 : 1)).nearest(golem, 300, CRYSTAL_FRAGMENT);
        }

        @Test
        void doorOfTears_shouldOpen_withTheSecondGolem() {
            feed(golem, GOAL_IN_THE_WEST);
            assertThat(openDoors).doesNotContain(DOOR_OF_TEARS);

            feed(golems().getLast(), GOAL_IN_THE_EAST);

            assertThat(openDoors).contains(DOOR_OF_TEARS);
        }
    }

    @Nested
    class FightWithTears {
        private void strike(Player striker, Attackable tears, Skill skill) {
            final OnAttackableAttack blow = OnAttackableAttack.builder()
                    .attacker(striker)
                    .target(tears)
                    .damage(1)
                    .skill(skill)
                    .build();
            WorldLoopExtension.runInPass(() -> tears.getTemplate()
                    .getListeners(blow.getType())
                    .forEach(listener -> listener.executeEvent(blow, null)));
            // A handler that has failed turns the test red here.
            play.pass(Duration.ZERO);
        }

        private List<Attackable> images() {
            return stage.npcs(IMAGE).toList();
        }

        private void callTheImages() {
            final Attackable tears = wound(399);
            draw = 4;
            play.attack(leader, tears, false);
            draw = 500;
            images().forEach(
                            image -> when(World.findObject(image.getObjectId())).thenReturn(image));
        }

        @Test
        void striker_shouldBePutOut_beforeTheDoorIsOpen() {
            clearTheGarden();
            feed(golems().getFirst(), GOAL_IN_THE_WEST);
            final Attackable tears = wound(50);

            play.attack(member, tears, false);

            verify(member).teleToLocation(new Location(149_361, 172_327, -945), 0, 0);
            assertThat(stage.templatesOfTheRuns()).containsExactly(CAVERNS);
            assertThat(member.getInstanceId()).isZero();
            assertThat(leader.getInstanceId()).isEqualTo(run.getId());
            assertThat(images()).isEmpty();
            verifyNoInteractions(death);
        }

        @ParameterizedTest(name = "{0} of 1,000 HP and a draw of {1}: {2} images")
        @CsvSource({"399, 4, 10", "399, 5, 0", "400, 4, 0"})
        void images_shouldCome_belowFortyPercent(int hp, int drawn, int count) {
            openTheDoorOfTears();
            draw = drawn;

            play.attack(leader, wound(hp), false);

            assertThat(images()).hasSize(count);
            verifyNoInteractions(death);
        }

        @Test
        void images_shouldGoAfterHerEnemy_whileThePartyLosesItsTargets() {
            final Attackable tears = openTheDoorOfTears();
            when(ai.enemyOf(tears)).thenReturn(member);

            callTheImages();

            verify(scenes).loseTarget(leader);
            verify(scenes).loseTarget(member);
            verify(stage.spawns(), times(10))
                    .spawn(
                            IMAGE,
                            new Location(PLACE_OF_TEARS.getX(), PLACE_OF_TEARS.getY(), PLACE_OF_TEARS.getZ()),
                            run.getId());
            for (Attackable image : images()) {
                verify(ai).attack(image, member, 99_999);
                health.verify(() -> Health.setHp(image, 399));
            }
        }

        @ParameterizedTest(name = "case {index}")
        @CsvSource({
            ", true",
            "ONE, true",
            "AREA, false",
            "FRONT_AREA, false",
            "BEHIND_AREA, false",
            "AURA, false",
            "FRONT_AURA, false",
            "BEHIND_AURA, false"
        })
        void blow_shouldMakeHerInvincibleNearHerDeath_whileTheImagesStand(TargetType targets, boolean isTheirEnd) {
            openTheDoorOfTears();
            callTheImages();
            final Attackable tears = wound(50);
            draw = 4;

            strike(leader, tears, targets == null ? null : skill(1, targets));

            for (Attackable image : images()) {
                verify(stage.spawns(), times(isTheirEnd ? 1 : 0)).despawn(image);
            }
            assertThat(images()).hasSize(10);
            verify(death).prevent(tears);
            draw = 500;
            strike(leader, tears, targets == null ? null : skill(1, targets));
            verify(death).prevent(tears);
        }

        @Test
        void blow_shouldCountAgain_onceTheImagesAreGone() {
            final Attackable tears = openTheDoorOfTears();
            callTheImages();
            play.attack(leader, tears, false);
            draw = 4;

            play.attack(leader, tears, false);

            assertThat(images()).hasSize(20);
        }

        @ParameterizedTest(name = "{0} of 1,000 HP and a draw of {1}: {2}")
        @CsvSource({"150, 995, 0", "149, 994, 0", "149, 995, 1", "100, 994, 0", "99, 5, 1"})
        void tears_shouldBecomeInvincible_nearHerDeath(int hp, int drawn, int times) {
            openTheDoorOfTears();
            draw = drawn;
            final Attackable tears = wound(hp);

            play.attack(leader, tears, false);

            verify(death, times(times)).prevent(tears);
        }

        @Test
        void tears_shouldBecomeInvincible_onlyOnce() {
            openTheDoorOfTears();
            final Attackable tears = wound(99);

            play.attack(leader, tears, false);
            play.attack(leader, tears, false);

            verify(death).prevent(tears);
        }

        @Test
        void lastBlow_shouldCallNobody() {
            openTheDoorOfTears();
            final Attackable tears = wound(0);
            when(tears.isDead()).thenReturn(true);
            draw = 4;

            play.attack(leader, tears, false);

            assertThat(images()).isEmpty();
        }

        @Test
        void kill_shouldEndTheWay_withTheClearCrystal() {
            final Attackable tears = openTheDoorOfTears();

            stage.kill(leader, tears);

            verify(caverns)
                    .slain(
                            any(),
                            eq(new Kill(leader, tears, false)),
                            eq(CLEAR_CRYSTAL),
                            eq(new Location(144_312, 154_420, -11_855)));
        }

        @Test
        void kill_shouldEndNothing_beforeTheDoorIsOpen() {
            clearTheGarden();

            stage.kill(leader, stage.last(TEARS));

            verifyNoInteractions(caverns);
        }
    }

    @Nested
    class Cure {
        private Attackable tears;

        @BeforeEach
        void comeToInvincibleTears() {
            clearTheGarden();
            tears = stage.last(TEARS);
            when(tears.isInvul()).thenReturn(true);
            percent = 79;
        }

        private void useAScale(Player player) {
            play.cast(player, tears, skill(WATER_DRAGON_SCALE, TargetType.ONE));
        }

        @Test
        void scales_shouldCureHer_onlyWhenTheWholePartyUsesThem() {
            useAScale(leader);
            verifyNoInteractions(death);

            useAScale(member);

            verify(death).allow(tears);
        }

        @Test
        void scales_shouldDoNothing_whenTheDrawMisses() {
            percent = 80;

            useAScale(leader);
            useAScale(member);

            verifyNoInteractions(death);
        }

        @ParameterizedTest(name = "a game master: {0}")
        @CsvSource({"true, 1", "false, 0"})
        void loner_shouldCureHer_onlyAsAGameMaster(boolean isGameMaster, int times) {
            final Player loner = stage.player("Loner");
            when(loner.isGM()).thenReturn(isGameMaster);

            useAScale(loner);

            verify(death, times(times)).allow(tears);
        }

        @Test
        void otherSkill_shouldNotCount() {
            useAScale(leader);

            play.cast(member, tears, skill(2_360, TargetType.ONE));

            verifyNoInteractions(death);
        }

        @Test
        void scale_shouldNotCount_whenItIsMeantForAnotherOne() {
            useAScale(leader);

            play.castBeside(member, tears, golems().getFirst(), skill(WATER_DRAGON_SCALE, TargetType.ONE));

            verifyNoInteractions(death);
        }

        @Test
        void scale_shouldNotCount_whileSheCanBeHurt() {
            when(tears.isInvul()).thenReturn(false);
            useAScale(leader);
            when(tears.isInvul()).thenReturn(true);

            useAScale(member);

            verifyNoInteractions(death);
        }
    }
}
