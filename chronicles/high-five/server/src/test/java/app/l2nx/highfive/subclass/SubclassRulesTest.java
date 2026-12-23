/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.data.xml.CategoryData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.VillageMaster;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerclass.Subclass;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SubclassRulesTest {
    private final VillageMaster trainer = mock(VillageMaster.class);
    private MockedStatic<CategoryData> categories;

    /** The trainer teaches everybody. */
    @BeforeEach
    void bindCategories() {
        when(trainer.checkVillageMaster(any())).thenReturn(true);
        final CategoryData data = mock(CategoryData.class);
        when(data.getCategoryByType(CategoryType.THIRD_CLASS_GROUP)).thenReturn(ofLevel(2));
        when(data.isInCategory(eq(CategoryType.THIRD_CLASS_GROUP), anyInt())).thenAnswer(call -> {
            return ofLevel(2).contains(call.<Integer>getArgument(1));
        });
        categories = mockStatic(CategoryData.class);
        categories.when(CategoryData::getInstance).thenReturn(data);
    }

    @AfterEach
    void release() {
        categories.close();
    }

    private static Set<Integer> ofLevel(int level) {
        return Arrays.stream(PlayerClass.values())
                .filter(playerClass -> playerClass.level() == level)
                .map(PlayerClass::getId)
                .collect(Collectors.toSet());
    }

    private static Player player(PlayerClass base, boolean female, PlayerClass... subclasses) {
        final Player player = mock(Player.class);
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.isFemale()).thenReturn(female);
        final List<Subclass> held = new ArrayList<>();
        for (int i = 0; i < subclasses.length; i++) {
            final Subclass holder = mock(Subclass.class);
            when(holder.getPlayerClass()).thenReturn(subclasses[i]);
            when(holder.getClassIndex()).thenReturn(i + 1);
            held.add(holder);
        }
        when(player.getAppearance()).thenReturn(appearance);
        when(player.getPlayerClass()).thenReturn(base);
        when(player.getRace()).thenReturn(base.getRace());
        WorldLoopExtension.runInPass(() -> {
            PlayerClasses.setBase(player, base.getId());
            held.forEach(subclass -> PlayerClasses.put(player, subclass));
        });
        return player;
    }

    private boolean mayBecome(Player player, PlayerClass wanted) {
        return WorldLoopExtension.callInPass(() -> SubclassRules.isAvailable(player, trainer, wanted.getId()));
    }

    @ParameterizedTest(name = "{0} may become {1}: {2}")
    @CsvSource({
        "PALADIN, WARLORD, true",
        "PALADIN, DARK_AVENGER, false",
        "PALADIN, PALADIN, false",
        "PHOENIX_KNIGHT, TEMPLE_KNIGHT, false",
        "WARLORD, OVERLORD, false",
        "WARLORD, WARSMITH, false",
        "SWORDSINGER, BLADEDANCER, false",
        "BLADEDANCER, SWORDSINGER, false",
        "WARLORD, BERSERKER, false",
        "BERSERKER, WARLORD, false",
        "BERSERKER, ARBALESTER, true",
        "BERSERKER, MALE_SOULBREAKER, true",
        "BERSERKER, FEMALE_SOULBREAKER, false",
        "BERSERKER, INSPECTOR, false",
        "WARRIOR, PALADIN, false"
    })
    void subclass_shouldDependOnTheBaseClass(PlayerClass base, PlayerClass wanted, boolean available) {
        assertThat(mayBecome(player(base, false), wanted)).isEqualTo(available);
    }

    @Test
    void subclass_shouldNotBeOneThePlayerHas_alsoAfterItsThirdTransfer() {
        final Player player = player(PlayerClass.PALADIN, false, PlayerClass.DREADNOUGHT);

        assertThat(mayBecome(player, PlayerClass.WARLORD)).isFalse();
        assertThat(mayBecome(player, PlayerClass.GLADIATOR)).isTrue();
    }

    @ParameterizedTest(name = "a second subclass of level {0}: {1}")
    @CsvSource({"74, false", "75, true"})
    void inspector_shouldNeedASecondSubclassOfLevel75(byte level, boolean available) {
        final Player player =
                player(PlayerClass.BERSERKER, true, PlayerClass.ARBALESTER, PlayerClass.FEMALE_SOULBREAKER);
        final Subclass second =
                WorldLoopExtension.callInPass(() -> PlayerClasses.of(player).get(2));
        when(second.getLevel()).thenReturn(level);

        assertThat(mayBecome(player, PlayerClass.INSPECTOR)).isEqualTo(available);
    }

    @Test
    void soulbreaker_shouldBeOfTheSexOfTheCharacter() {
        final Player player = player(PlayerClass.BERSERKER, true);

        assertThat(mayBecome(player, PlayerClass.FEMALE_SOULBREAKER)).isTrue();
        assertThat(mayBecome(player, PlayerClass.MALE_SOULBREAKER)).isFalse();
    }

    @Test
    void subclass_shouldBeOneTheTrainerTeaches() {
        when(trainer.checkVillageMaster(PlayerClass.WARLORD)).thenReturn(false);

        assertThat(mayBecome(player(PlayerClass.PALADIN, false), PlayerClass.WARLORD))
                .isFalse();
    }

    // The number comes from the client.
    @ParameterizedTest
    @ValueSource(ints = {-1, 60, 100_000})
    void subclass_shouldBeAClassThereIs(int classId) {
        final boolean actual = WorldLoopExtension.callInPass(
                () -> SubclassRules.isAvailable(player(PlayerClass.PALADIN, false), trainer, classId));

        assertThat(actual).isFalse();
    }
}
