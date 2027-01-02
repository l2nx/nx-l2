/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.holders.PetData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.stat.PetStat;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.random.RandomGenerator;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.platform.commons.support.ReflectionSupport;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BabyPetTest {
    private static final Path DATA = Path.of("../datapack/data/stats");
    private static final int IMPROVED_BABY_BUFFALO = 16_034;
    private static final String BUFF_CONTROL = "skillId=\"5771\"";
    private static final Pattern PET = Pattern.compile("<pet id=\"(\\d+)\"");
    private static final Pattern BABY_PET = Pattern.compile("<npc id=\"(\\d+)\"[^>]* type=\"BabyPet\"");

    @Test
    void everyPetWithBuffControl_shouldBeABabyPet_whichAloneCanSwitch() throws IOException {
        final List<String> babies =
                texts("npcs").flatMap(text -> ids(BABY_PET, text)).toList();

        final List<String> switching = texts("pets")
                .filter(text -> text.contains(BUFF_CONTROL))
                .flatMap(text -> ids(PET, text))
                .toList();

        assertThat(switching).isNotEmpty();
        assertThat(babies).containsAll(switching);
    }

    @Test
    void isCastByItself_shouldLeaveToAnOrderWhatCostsAnItemOrBuffsThePet() {
        assertThat(BabyPet.isCastByItself(buff(TargetType.ONE, 0))).isTrue();
        assertThat(BabyPet.isCastByItself(buff(TargetType.ONE, 20904))).isFalse();
        assertThat(BabyPet.isCastByItself(buff(TargetType.SELF, 0))).isFalse();
    }

    private static Skill buff(TargetType target, int itemConsumeId) {
        final Skill skill = mock(Skill.class);
        when(skill.isContinuous()).thenReturn(true);
        when(skill.getTargetType()).thenReturn(target);
        when(skill.getItemConsumeId()).thenReturn(itemConsumeId);
        return skill;
    }

    @Test
    void startCastTask_shouldLeaveOneTask_whenATeleportSpawnsThePetAgain() throws NoSuchFieldException {
        final BabyPet pet = mock(BabyPet.class);
        doCallRealMethod().when(pet).startCastTask();
        pet.majorHeal = new SkillHolder(1, 1);
        final Field task = BabyPet.class.getDeclaredField("castTask");
        task.setAccessible(true);
        final List<Future<?>> tasks = new ArrayList<>();

        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < 2; i++) {
                pet.startCastTask();
                tasks.add((Future<?>)
                        ReflectionSupport.tryToReadFieldValue(task, pet).getOrThrow(IllegalStateException::new));
            }
            tasks.getLast().cancel(false);
        });

        assertThat(tasks.getFirst())
                .isNotSameAs(tasks.getLast())
                .satisfies(first -> assertThat(first.isCancelled()).isTrue());
    }

    @Nested
    class CastTask {
        private static final int MP = 39;
        private static final int INITIAL_MP = 8;
        private static final int SHIELD = 5587;

        private final Player owner = mock(Player.class);
        private final BabyPet pet = mock(BabyPet.class);
        private final Skill skill = skill(SHIELD, 1);

        @BeforeEach
        void appear() {
            when(owner.getEffectList()).thenReturn(mock(EffectList.class));
            when(owner.getMaxHp()).thenReturn(100);
            when(owner.getCurrentHp()).thenReturn(100.0);
            when(owner.getMaxMp()).thenReturn(100);
            when(owner.getCurrentMp()).thenReturn(100.0);
            final PetStat stat = mock(PetStat.class);
            when(stat.getMpConsume(any())).thenReturn(MP);
            when(stat.getMpInitialConsume(any())).thenReturn(INITIAL_MP);
            when(pet.getOwner()).thenReturn(owner);
            when(pet.getAI()).thenReturn(mock(CreatureAI.class));
            when(pet.getStat()).thenReturn(stat);
            when(pet.getCurrentMp()).thenReturn((double) MP + INITIAL_MP);
            when(pet.getFollowStatus()).thenReturn(true);
            doCallRealMethod().when(pet).castSkill(any());
            doCallRealMethod().when(pet).startCastTask();
            pet.inSupportMode = true;
        }

        @AfterEach
        void leave() {
            when(pet.isDead()).thenReturn(true);
            WorldLoopExtension.runInPass(pet::startCastTask);
        }

        @ParameterizedTest
        @EnumSource
        void run_shouldTryNothing_whenTheMpIsNotEnoughForAll(Need need) {
            need.show(owner, pet, skill);
            when(pet.getCurrentMp()).thenReturn(MP + INITIAL_MP - 1.0);

            turns(40);

            verify(pet, never()).useMagic(any(), anyBoolean(), anyBoolean());
            verify(pet, never()).tell(any(ViewEvent.class));
        }

        @ParameterizedTest
        @EnumSource
        void run_shouldCastAndTellOfIt_whenTheMpIsEnough(Need need) {
            need.show(owner, pet, skill);
            when(pet.useMagic(skill, false, false)).thenAnswer(_ -> {
                when(pet.isCastingNow()).thenReturn(true);
                return true;
            });

            turns(40);

            verify(pet).useMagic(skill, false, false);
            verify(pet).tell(any(MessageShown.class));
        }

        @ParameterizedTest(name = "{0}, a roll of {1}: {2} times")
        @CsvSource({"MUCH_HP, 74, 1", "MUCH_HP, 75, 0", "SOME_HP, 24, 1", "SOME_HP, 25, 0", "MP, 59, 1", "MP, 60, 0"})
        void run_shouldHealAndRecharge_byTheChance(Need need, int roll, int casts) {
            need.show(owner, pet, skill);
            final RandomGenerator dice = mock(RandomGenerator.class);
            when(dice.nextInt(100)).thenReturn(roll);

            try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                clock.when(ClockBridge::random).thenReturn(dice);
                turns(1);
            }

            verify(pet, times(casts)).useMagic(skill, false, false);
        }

        @Test
        void run_shouldTellNothing_whenTheSkillIsRefused() {
            Need.A_BUFF.show(owner, pet, skill);

            turns(1);

            verify(pet).useMagic(skill, false, false);
            verify(pet, never()).tell(any(ViewEvent.class));
        }

        @Test
        void run_shouldCastTheSkillsOfTheNewLevel() {
            final PetData data = new PetData(IMPROVED_BABY_BUFFALO, 0);
            data.addNewSkill(SHIELD, 3, 60);
            final PetDataTable pets = mock(PetDataTable.class);
            when(pets.getPetData(IMPROVED_BABY_BUFFALO)).thenReturn(data);
            final Skill ofLevel60 = skill(SHIELD, 3);
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(SHIELD, 3)).thenReturn(ofLevel60);
            when(pet.getId()).thenReturn(IMPROVED_BABY_BUFFALO);
            when(pet.getLevel()).thenReturn(60);
            Need.A_BUFF.show(owner, pet, skill);

            try (MockedStatic<PetDataTable> petTable = mockStatic(PetDataTable.class);
                    MockedStatic<SkillData> skillTable = mockStatic(SkillData.class)) {
                petTable.when(PetDataTable::getInstance).thenReturn(pets);
                skillTable.when(SkillData::getInstance).thenReturn(skills);
                turns(1);
                when(pet.getLevel()).thenReturn(61);
                turns(1);
            }

            verify(pet, never()).useMagic(skill, false, false);
            verify(pet, times(2)).useMagic(ofLevel60, false, false);
            assertThat(pet.buffs).extracting(SkillHolder::getSkill).containsExactly(ofLevel60);
        }

        private void turns(int count) {
            WorldLoopExtension.runInPass(pet::startCastTask);
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            for (int i = 0; i < count; i++) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            }
        }

        private static Skill skill(int id, int level) {
            final Skill skill = buff(TargetType.ONE, 0);
            when(skill.getId()).thenReturn(id);
            when(skill.getLevel()).thenReturn(level);
            when(skill.getMpConsume()).thenReturn(MP);
            return skill;
        }
    }

    /** What the pet sees that its owner lacks. */
    private enum Need {
        MUCH_HP {
            @Override
            void show(Player owner, BabyPet pet, Skill skill) {
                when(owner.getCurrentHp()).thenReturn(10.0);
                pet.majorHeal = new SkillHolder(skill);
            }
        },
        SOME_HP {
            @Override
            void show(Player owner, BabyPet pet, Skill skill) {
                when(owner.getCurrentHp()).thenReturn(50.0);
                pet.majorHeal = new SkillHolder(buff(TargetType.ONE, 0));
                pet.minorHeal = new SkillHolder(skill);
            }
        },
        A_BUFF {
            @Override
            void show(Player owner, BabyPet pet, Skill skill) {
                pet.buffs = List.of(new SkillHolder(skill));
            }
        },
        MP {
            @Override
            void show(Player owner, BabyPet pet, Skill skill) {
                when(owner.isInCombat()).thenReturn(true);
                when(owner.getCurrentMp()).thenReturn(10.0);
                pet.recharge = new SkillHolder(skill);
            }
        };

        abstract void show(Player owner, BabyPet pet, Skill skill);
    }

    private static Stream<String> ids(Pattern pattern, String text) {
        return pattern.matcher(text).results().map(found -> found.group(1));
    }

    private static Stream<String> texts(String folder) throws IOException {
        try (Stream<Path> files = Files.list(DATA.resolve(folder))) {
            return files.filter(file -> file.toString().endsWith(".xml")).map(BabyPetTest::read).toList().stream();
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
