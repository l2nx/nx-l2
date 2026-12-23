/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.platform.commons.support.ReflectionSupport;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BabyPetTest {
    private static final Path DATA = Path.of("../datapack/data/stats");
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
