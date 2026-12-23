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
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneTestObjects;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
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

    /** A zone with somebody in it goes on in the world of the next test, and so does a tick that has not reached everybody. */
    private static void empty(EffectZone zone) {
        zone.setEnabled(false);
        zone.getCharactersInside().forEach(zone::removeCharacter);
    }

    @Nested
    class Act {
        private static final int SKILL = 4644;
        private static final Duration TICK = Duration.ofSeconds(6);
        private static final int DEFAULT_TICK = 30_000;

        private final Skill skill = mock(Skill.class);
        private final WorldRegion region = mock(WorldRegion.class);
        private final Player player = ZoneTestObjects.player(268_300_101);
        private final Creature npc = ZoneTestObjects.creature(268_300_102);
        private final List<EffectZone> zones = new ArrayList<>();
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
            WorldLoopExtension.runInPass(() -> zones.forEach(EffectZoneTest::empty));
            skills.close();
        }

        /** Both stand in it. */
        private EffectZone zoneFor(String targetClass, boolean enabled) {
            return WorldLoopExtension.callInPass(() -> {
                final EffectZone zone = new EffectZone(70_402);
                zones.add(zone);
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

        /** What the zone did before it renewed anything: at the first tick at which the effect is gone. */
        private static List<Duration> onceTheEffectIsGone(Duration lasts, Duration tick, int ticks) {
            final List<Duration> times = new ArrayList<>();
            Duration until = Duration.ZERO;
            for (int i = 1; i <= ticks; i++) {
                final Duration now = tick.multipliedBy(i);
                if (now.compareTo(until) >= 0) {
                    times.add(now);
                    until = now.plus(lasts);
                }
            }
            return times;
        }

        private List<Duration> timesOfTheEffect(Duration lasts, Duration tick, int ticks) {
            final List<Duration> times = new ArrayList<>();
            final AtomicReference<Duration> now = new AtomicReference<>(Duration.ZERO);
            final AtomicReference<Duration> until = new AtomicReference<>(Duration.ZERO);
            final BuffInfo effect = mock(BuffInfo.class);
            when(effect.getTime())
                    .thenAnswer(_ -> (int) until.get().minus(now.get()).toSeconds());
            final EffectList effects = mock(EffectList.class);
            when(effects.getBuffInfoBySkillId(SKILL)).thenReturn(effect);
            when(effect.getSkill()).thenReturn(skill);
            doAnswer(_ -> {
                        times.add(now.get());
                        until.set(now.get().plus(lasts));
                        return null;
                    })
                    .when(effect)
                    .renew();
            when(player.getEffectList()).thenReturn(effects);
            when(player.isAffectedBySkill(SKILL)).thenAnswer(_ -> until.get().compareTo(now.get()) > 0);
            when(skill.getAbnormalTime()).thenReturn((int) lasts.toSeconds());
            doAnswer(_ -> {
                        times.add(now.get());
                        until.set(now.get().plus(lasts));
                        return null;
                    })
                    .when(skill)
                    .applyEffects(player, player);
            final EffectZone zone = WorldLoopExtension.callInPass(() -> {
                final EffectZone made = new EffectZone(70_403);
                made.setZone(ZoneTestObjects.boxAroundOrigin());
                made.setParameter("skillIdLvl", SKILL + "-2");
                made.setParameter("reuse", Long.toString(tick.toMillis()));
                made.setParameter("initialDelay", Long.toString(tick.toMillis()));
                made.revalidateInZone(player);
                return made;
            });
            for (int i = 1; i <= ticks; i++) {
                now.set(tick.multipliedBy(i));
                WorldLoopExtension.passAfter(tick);
            }
            WorldLoopExtension.runInPass(() -> zone.removeCharacter(player));
            return times;
        }

        @Test
        void zone_shouldRenewAnEffect_thatWouldEndBetweenTwoTicks() {
            final Duration tick = Duration.ofSeconds(9);

            assertThat(timesOfTheEffect(Duration.ofSeconds(11), tick, 4))
                    .containsExactly(tick, tick.multipliedBy(2), tick.multipliedBy(3), tick.multipliedBy(4));
            // A second effect would be two lines in the chat each time.
            verify(skill).applyEffects(player, player);
        }

        @Test
        void zone_shouldGiveTheNewLevel_atTheNextTick() {
            final Skill weaker = mock(Skill.class);
            when(weaker.getLevel()).thenReturn(1);
            final BuffInfo effect = mock(BuffInfo.class);
            when(effect.getSkill()).thenReturn(weaker);
            when(effect.getTime()).thenReturn(11);
            final EffectList effects = mock(EffectList.class);
            when(effects.getBuffInfoBySkillId(SKILL)).thenReturn(effect);
            when(player.getEffectList()).thenReturn(effects);
            when(player.isAffectedBySkill(SKILL)).thenReturn(true);
            when(skill.getLevel()).thenReturn(2);
            when(skill.getAbnormalTime()).thenReturn(11);
            zoneFor(null, true);

            WorldLoopExtension.passAfter(TICK);

            verify(skill, atLeastOnce()).applyEffects(player, player);
            verify(effect, never()).renew();
        }

        @Test
        void zonesOfTheDatapack_shouldGiveTheirEffectsAsBefore() throws IOException {
            final Map<Integer, Integer> lasting = new HashMap<>();
            for (String file : read(Path.of("data/stats/skills"))) {
                Pattern.compile("<skill id=\"(\\d+)\".*?</skill>", Pattern.DOTALL)
                        .matcher(file)
                        .results()
                        .forEach(found -> {
                            final Matcher time =
                                    Pattern.compile("<abnormalTime>(\\d+)").matcher(found.group());
                            lasting.put(
                                    Integer.valueOf(found.group(1)), time.find() ? Integer.parseInt(time.group(1)) : 0);
                        });
            }
            // How long the effect lasts and how often the zone ticks, in milliseconds.
            final Set<List<Integer>> pairs = new HashSet<>();
            for (String file : read(Path.of("data/zones"))) {
                Pattern.compile("type=\"EffectZone\".*?</zone>", Pattern.DOTALL)
                        .matcher(file.replaceAll("(?s)<!--.*?-->", ""))
                        .results()
                        .forEach(found -> {
                            final Matcher tick = Pattern.compile("name=\"reuse\" val=\"(\\d+)\"")
                                    .matcher(found.group());
                            final int every = tick.find() ? Integer.parseInt(tick.group(1)) : DEFAULT_TICK;
                            final Matcher given = Pattern.compile("name=\"skillIdLvl\" val=\"([^\"]*)\"")
                                    .matcher(found.group());
                            if (given.find()) {
                                Pattern.compile("(\\d+)-\\d+")
                                        .matcher(given.group(1))
                                        .results()
                                        .forEach(one -> pairs.add(List.of(
                                                lasting.getOrDefault(Integer.valueOf(one.group(1)), 0), every)));
                            }
                        });
            }

            assertThat(pairs).hasSizeGreaterThan(5).allSatisfy(pair -> {
                final Duration lasts = Duration.ofSeconds(pair.get(0));
                final Duration tick = Duration.ofMillis(pair.get(1));
                final int ticks = (int) (lasts.dividedBy(tick) * 3) + 6;
                assertThat(timesOfTheEffect(lasts, tick, ticks)).isEqualTo(onceTheEffectIsGone(lasts, tick, ticks));
                // Thousands of ticks, each of which the mocks remember.
                clearInvocations(player, skill);
            });
        }

        private static List<String> read(Path folder) throws IOException {
            try (Stream<Path> files = Files.walk(folder)) {
                final List<String> texts = new ArrayList<>();
                for (Path file :
                        files.filter(path -> path.toString().endsWith(".xml")).toList()) {
                    texts.add(Files.readString(file));
                }
                return texts;
            }
        }
    }

    /** More stand inside than one pass may serve. */
    @Nested
    class Crowd {
        private static final int SKILL = 4644;
        private static final int PLAYERS = 250;
        private static final int PORTION = 10;
        private static final Duration TICK = Duration.ofSeconds(6);

        /** Until the next portions, also when the timers of the pass before were late. */
        private static final Duration INTERVAL = Duration.ofMillis(25);

        private final Skill skill = mock(Skill.class);
        private final List<Player> players = new ArrayList<>();
        private final List<Creature> given = new ArrayList<>();
        private long nanos;
        private long costOfAPortion = 3_000_000;
        private MockedStatic<SkillData> skills;
        private MassWork workOfTheWorld;
        private EffectZone zone;

        @BeforeEach
        void setUp() {
            when(skill.getId()).thenReturn(SKILL);
            when(skill.checkCondition(any(), any(), anyBoolean())).thenReturn(true);
            doAnswer(call -> given.add(call.getArgument(0))).when(skill).applyEffects(any(), any());
            final SkillData data = mock(SkillData.class);
            when(data.getSkill(SKILL, 2)).thenReturn(skill);
            skills = mockStatic(SkillData.class);
            skills.when(SkillData::getInstance).thenReturn(data);
            // Asked before and after each portion.
            workOfTheWorld =
                    WorldLoopExtension.callInPass(() -> MassWork.swap(new MassWork(() -> nanos += costOfAPortion)));
        }

        @AfterEach
        void close() {
            WorldLoopExtension.runInPass(() -> {
                empty(zone);
                MassWork.swap(workOfTheWorld);
            });
            skills.close();
        }

        private void fill(int count, Duration tick) {
            WorldLoopExtension.runInPass(() -> {
                zone = new EffectZone(70_404);
                zone.setZone(ZoneTestObjects.boxAroundOrigin());
                zone.setParameter("skillIdLvl", SKILL + "-2");
                zone.setParameter("reuse", Long.toString(tick.toMillis()));
                zone.setParameter("initialDelay", Long.toString(tick.toMillis()));
                zone.setParameter("showDangerIcon", "false");
                for (int i = 0; i < count; i++) {
                    enter(268_400_000 + i);
                }
            });
        }

        private Player enter(int handle) {
            final Player player = mock(Player.class, withSettings().stubOnly());
            when(player.getObjectId()).thenReturn(handle);
            when(player.isPlayer()).thenReturn(true);
            when(player.isInstanceTypes(InstanceType.Playable)).thenReturn(true);
            players.add(player);
            zone.revalidateInZone(player);
            return player;
        }

        /** Enough passes for everybody. */
        private void letTheTickEnd() {
            for (int i = 0; i < PLAYERS / PORTION; i++) {
                WorldLoopExtension.passAfter(INTERVAL);
            }
        }

        @Test
        void crowd_shouldGetTheEffect_overSeveralPasses() {
            fill(PLAYERS, TICK);

            WorldLoopExtension.passAfter(TICK);
            assertThat(given).hasSize(2 * PORTION);
            WorldLoopExtension.passAfter(INTERVAL);
            assertThat(given).hasSize(4 * PORTION);
            letTheTickEnd();

            assertThat(given).containsExactlyElementsOf(players);
        }

        /** A portion asks for the next one: called instead of queued, five hundred of them would lie on the stack. */
        @Test
        void portions_shouldNotLieInOneAnother_whenThereIsTimeForAll() {
            costOfAPortion = 0;
            final Set<Long> depths = new HashSet<>();
            doAnswer(call -> {
                        depths.add(StackWalker.getInstance().walk(Stream::count));
                        return given.add(call.getArgument(0));
                    })
                    .when(skill)
                    .applyEffects(any(), any());
            fill(5_000, TICK);

            WorldLoopExtension.passAfter(TICK);

            assertThat(given).containsExactlyElementsOf(players);
            assertThat(depths)
                    .as("depths of the stack, the first portion and the others")
                    .hasSizeLessThanOrEqualTo(2);
        }

        @Test
        void aFewHundred_shouldGetTheEffectInTheTick_whateverElseWaits() {
            costOfAPortion = Duration.ofSeconds(1).toNanos();
            fill(200, TICK);

            WorldLoopExtension.runInPass(() -> {
                MassWork.run(MassWork.Kind.HIT, () -> {});
                MassWork.run(MassWork.Kind.HIT, () -> {});
            });
            WorldLoopExtension.passAfter(TICK);

            assertThat(given).containsExactlyElementsOf(players);
        }

        @Test
        void whoIsGoneBeforeTheirTurn_shouldGetNothing_andWhoComesShouldWait() {
            fill(PLAYERS, TICK);
            WorldLoopExtension.passAfter(TICK);
            final Player left = players.get(100);
            final Player dead = players.get(101);
            when(dead.isDead()).thenReturn(true);

            final Player came = WorldLoopExtension.callInPass(() -> {
                zone.removeCharacter(left);
                return enter(268_500_000);
            });
            letTheTickEnd();

            assertThat(given).hasSize(PLAYERS - 2).doesNotContain(left, dead, came);
            WorldLoopExtension.passAfter(TICK);
            letTheTickEnd();
            assertThat(given).contains(came);
        }

        @Test
        void aTick_shouldNotBeginBeforeTheLastOneHasReachedEverybody() {
            costOfAPortion = 6_000_000;
            fill(PLAYERS, INTERVAL);

            while (given.size() < PLAYERS) {
                WorldLoopExtension.passAfter(INTERVAL);
            }

            assertThat(given).containsExactlyElementsOf(players);
        }

        @Test
        void aZoneSwitchedOff_shouldGiveNothingAnyMore() {
            fill(PLAYERS, TICK);
            WorldLoopExtension.passAfter(TICK);
            final int before = given.size();

            WorldLoopExtension.runInPass(() -> zone.setEnabled(false));
            letTheTickEnd();

            assertThat(given).hasSize(before);
        }

        @Test
        void aFailure_shouldCostItsPortion_andNotTheZone() {
            fill(PLAYERS, TICK);
            final Player broken = players.get(105);
            when(broken.isDead()).thenThrow(new IllegalStateException("broken"));

            WorldLoopExtension.passAfter(TICK);
            letTheTickEnd();
            assertThat(given)
                    .contains(players.getFirst(), players.get(110), players.getLast())
                    .doesNotContain(broken);

            given.clear();
            WorldLoopExtension.passAfter(TICK);
            assertThat(given).isNotEmpty();
        }
    }
}
