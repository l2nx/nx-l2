/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00234_FatesWhisper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00234_FatesWhisperTest {
    private static final String NAME = "Q00234_FatesWhisper";
    private static final int KASPAR = 30833;
    private static final int LEORIN = 31002;
    private static final int GUARDIAN_ANGEL = 20830;
    private static final int BAIUM = 29020;
    private static final int STAINED_FABRIC = 14361;
    private static final int WHITE_FABRIC = 14362;
    private static final int KNIFE = 4665;
    private static final int RED_KNIFE = 4673;
    private static final int MOLD = 4671;
    private static final int CRYSTAL = 1460;
    private static final int STAR_OF_DESTINY = 5011;
    private static final int TALLUM_BLADE = 80;
    private static final int SWORD_OF_DAMASCUS = 79;
    private static final int SWORD_OF_DAMASCUS_FOCUS = 4717;
    private static final int BRING_THE_CRYSTALS = 11;
    private static final int BRING_THE_WEAPON = 12;

    /** The link of the promise, its page, the pages without the weapon and with it, and every kind of the weapon. */
    private static final List<String> MELTED_WEAPONS = List.of(
            "10 31002-26.html 31002-35a.html 31002-35.html 79 4717 4718 4719",
            "11 31002-26a.html 31002-43a.html 31002-43.html 2626",
            "12 31002-27.html 31002-36a.html 31002-36.html 287 4828 4829 4830",
            "13 31002-28.html 31002-37a.html 31002-37.html 97 4858 4859 4860",
            "14 31002-29.html 31002-38a.html 31002-38.html 175 4753 4754 4755",
            "15 31002-30.html 31002-39a.html 31002-39.html 210 4900 4901 4902",
            "16 31002-31.html 31002-40a.html 31002-40.html 234 4780 4781 4782",
            "17 31002-32.html 31002-41a.html 31002-41.html 268 4804 4805 4806",
            "18 31002-33.html 31002-42a.html 31002-42.html 171 4750 4751 4752",
            "41 31002-33a.html 31002-43c.html 31002-43b.html 7883 8105 8106 8107",
            "42 31002-33b.html 31002-43e.html 31002-43d.html 7889 8117 8118 8119",
            "43 31002-33c.html 31002-43g.html 31002-43f.html 7901 8132 8133 8134",
            "44 31002-33d.html 31002-43i.html 31002-43h.html 7893 8144 8145 8146");

    private static final int FIRST_KIND = 4;

    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final Quests quests = new Quests();
    private final ScriptPlay play =
            new ScriptPlay(new Q00234_FatesWhisper(quests, bag, spawns, ScriptPlay.timers(), speech));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    private static Stream<Arguments> leorin_shouldMeltThePromisedWeapon_andNoOther() {
        return MELTED_WEAPONS.stream()
                .map(weapon -> weapon.split(" "))
                .flatMap(weapon -> Arrays.stream(weapon)
                        .skip(FIRST_KIND)
                        .map(kind -> Arguments.of(weapon[0], weapon[1], weapon[2], weapon[3], Integer.parseInt(kind))));
    }

    @ParameterizedTest(name = "link {0}: the weapon {4}")
    @MethodSource
    void leorin_shouldMeltThePromisedWeapon_andNoOther(
            String link, String promised, String missing, String brought, int weapon) {
        play.startQuest(player, NAME, BRING_THE_CRYSTALS);
        bag.with(CRYSTAL, 984);
        MELTED_WEAPONS.stream()
                .map(other -> other.split(" "))
                .filter(other -> !other[0].equals(link))
                .flatMap(other -> Arrays.stream(other).skip(FIRST_KIND))
                .forEach(other -> bag.with(Integer.parseInt(other), 1));

        play.click(player, LEORIN, link);
        assertThat(play.stepOf(player, NAME)).isEqualTo(BRING_THE_WEAPON);
        final Map<Integer, Long> others = bag.content();
        assertThat(others).doesNotContainKey(CRYSTAL);
        play.talk(player, LEORIN);
        play.click(player, LEORIN, "21");
        assertThat(bag.content()).isEqualTo(others);

        bag.with(weapon, 1);
        play.talk(player, LEORIN);
        play.click(player, LEORIN, "21");

        assertThat(play.pagesOf(player)).containsExactly(promised, missing, brought, "31002-44.html");
        assertThat(bag.count(player, TALLUM_BLADE)).isOne();
        assertThat(bag.count(player, STAR_OF_DESTINY)).isOne();
        bag.takeAll(player, TALLUM_BLADE, STAR_OF_DESTINY);
        assertThat(bag.content()).isEqualTo(others);
    }

    @ParameterizedTest(name = "link {0}: the weapon {1}")
    @CsvSource({
        "21, 80, 31002-44.html",
        "22, 288, 31002-45.html",
        "23, 98, 31002-46.html",
        "24, 150, 31002-47.html",
        "25, 212, 31002-48.html",
        "26, 235, 31002-49.html",
        "27, 269, 31002-50.html",
        "28, 2504, 31002-51.html",
        "29, 5233, 31002-52.html",
        "30, 7884, 31002-53.html",
        "31, 7894, 31002-54.html",
        "32, 7899, 31002-55.html"
    })
    void leorin_shouldForgeTheChosenWeapon_once(String link, int masterpiece, String page) {
        promiseASwordOfDamascus();
        bag.with(SWORD_OF_DAMASCUS, 2);

        play.click(player, LEORIN, link);
        play.click(player, LEORIN, link);

        assertThat(play.pagesOf(player)).containsExactly("31002-26.html", page);
        assertThat(bag.content()).isEqualTo(Map.of(masterpiece, 1L, STAR_OF_DESTINY, 1L, SWORD_OF_DAMASCUS, 1L));
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> quests.byName(player, NAME).isCompleted()))
                .isTrue();
    }

    @Test
    void leorin_shouldMeltThePlainWeapon_ofTwoKinds() {
        promiseASwordOfDamascus();
        bag.with(SWORD_OF_DAMASCUS_FOCUS, 1).with(SWORD_OF_DAMASCUS, 1);

        play.click(player, LEORIN, "21");

        assertThat(bag.content()).isEqualTo(Map.of(TALLUM_BLADE, 1L, STAR_OF_DESTINY, 1L, SWORD_OF_DAMASCUS_FOCUS, 1L));
    }

    @Test
    void leorin_shouldTakeNoCrystals_whenOneIsMissing() {
        play.startQuest(player, NAME, BRING_THE_CRYSTALS);
        bag.with(CRYSTAL, 983);

        play.talk(player, LEORIN);
        play.click(player, LEORIN, "10");
        bag.with(CRYSTAL, 1);
        play.talk(player, LEORIN);
        play.click(player, LEORIN, "10");

        assertThat(play.pagesOf(player))
                .containsExactly("31002-24.html", "31002-34.html", "31002-25.html", "31002-26.html");
        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "without the scepter {0}")
    @ValueSource(ints = {4667, 4668, 4669})
    void leorin_shouldAskForAllThreeScepters(int missing) {
        play.startQuest(player, NAME, 2);
        bag.with(4667, 1).with(4668, 1).with(4669, 1);
        bag.takeAll(player, missing);

        play.talk(player, LEORIN);
        play.click(player, LEORIN, "6");
        assertThat(bag.content()).hasSize(2);
        bag.with(missing, 1);
        play.talk(player, LEORIN);
        play.click(player, LEORIN, "6");
        play.click(player, LEORIN, "6");

        assertThat(play.pagesOf(player)).containsExactly("31002-12.html", "31002-13.html", "31002-14.html");
        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(3);
    }

    @ParameterizedTest(name = "the chest {1} of the boss {0}")
    @CsvSource({"25035, 31027, 1, 4666", "25054, 31028, 2, 4667", "25126, 31029, 2, 4668", "25220, 31030, 2, 4669"})
    void boss_shouldLeaveAChest_forTwoMinutes(int boss, int chestId, int step, int treasure) {
        final Attackable chest = play.npc(chestId);
        when(spawns.spawn(eq(chestId), any())).thenReturn(chest);
        play.startQuest(player, NAME, step);

        play.kill(player, boss);
        play.talk(player, chest);
        play.talk(player, chest);

        assertThat(play.pagesOf(player)).containsExactly(chestId + "-01.html", chestId + "-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(treasure, 1L));
        play.pass(Duration.ofSeconds(119));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(chest);
    }

    @ParameterizedTest(name = "the chest {0} at the step {1}")
    @CsvSource({"31027, 2", "31028, 1", "31029, 3", "31030, 3"})
    void chest_shouldBeEmpty_atAnotherStep(int chest, int step) {
        play.startQuest(player, NAME, step);

        play.talk(player, chest);

        assertThat(play.pagesOf(player)).containsExactly(chest + "-02.html");
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void baium_shouldStainTheKnife_onlyWhenItIsInHand() {
        play.startQuest(player, NAME, 6);
        play.click(player, KASPAR, "2");
        final Attackable baium = play.npc(BAIUM);

        hold(SWORD_OF_DAMASCUS);
        play.attack(player, baium, false);
        assertThat(bag.content()).isEqualTo(Map.of(KNIFE, 1L));
        hold(KNIFE);
        play.attack(player, baium, false);
        play.attack(player, baium, false);

        assertThat(bag.content()).isEqualTo(Map.of(RED_KNIFE, 1L));
        verify(speech).say(baium, NpcStringId.WHO_DARES_TO_TRY_AND_STEAL_MY_NOBLE_BLOOD);
        play.talk(player, KASPAR);
        play.talk(player, KASPAR);
        assertThat(play.pagesOf(player)).containsExactly("30833-03a.html", "30833-04.html", "30833-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(MOLD, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
    }

    @Test
    void kaspar_shouldGiveAnotherKnife_onlyToWhoHasLostTheRedOne() {
        play.startQuest(player, NAME, 7);

        play.talk(player, KASPAR);
        play.talk(player, KASPAR);

        assertThat(play.pagesOf(player)).containsExactly("30833-03a.html", "30833-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(KNIFE, 1L));
    }

    @Test
    void angels_shouldStainThirtyFabrics_forOneMold() {
        play.startQuest(player, NAME, 6);
        play.click(player, KASPAR, "3");
        assertThat(bag.content()).isEqualTo(Map.of(WHITE_FABRIC, 30L));

        for (int kill = 0; kill < 29; kill++) {
            play.kill(player, GUARDIAN_ANGEL);
        }
        play.talk(player, KASPAR);
        assertThat(bag.content()).isEqualTo(Map.of(WHITE_FABRIC, 1L, STAINED_FABRIC, 29L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(8);

        play.kill(player, GUARDIAN_ANGEL);
        play.kill(player, GUARDIAN_ANGEL);
        assertThat(bag.content()).isEqualTo(Map.of(STAINED_FABRIC, 30L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(9);

        play.talk(player, KASPAR);
        play.talk(player, KASPAR);
        assertThat(play.pagesOf(player))
                .containsExactly("30833-03b.html", "30833-03c.html", "30833-03d.html", "30833-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(MOLD, 1L));
    }

    @ParameterizedTest(name = "step {0}: {1} stained and {2} white are left")
    @CsvSource({"8, 0, 0", "8, 10, 5", "9, 0, 0", "9, 29, 0"})
    void kaspar_shouldGiveThirtyFabrics_toWhoHasLostSome(int step, int stained, int white) {
        play.startQuest(player, NAME, step);
        bag.with(STAINED_FABRIC, stained).with(WHITE_FABRIC, white);

        play.talk(player, KASPAR);
        play.talk(player, KASPAR);
        assertThat(play.pagesOf(player)).containsExactly("30833-03e.html", "30833-03c.html");
        assertThat(bag.content()).isEqualTo(Map.of(WHITE_FABRIC, 30L));

        for (int kill = 0; kill < 30; kill++) {
            play.kill(player, GUARDIAN_ANGEL);
        }
        play.talk(player, KASPAR);
        assertThat(bag.content()).isEqualTo(Map.of(MOLD, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(10);
    }

    private void promiseASwordOfDamascus() {
        play.startQuest(player, NAME, BRING_THE_CRYSTALS);
        bag.with(CRYSTAL, 984);
        play.click(player, LEORIN, "10");
    }

    private void hold(int weaponId) {
        final Weapon weapon = mock(Weapon.class);
        when(weapon.getId()).thenReturn(weaponId);
        when(player.getActiveWeaponItem()).thenReturn(weapon);
    }
}
