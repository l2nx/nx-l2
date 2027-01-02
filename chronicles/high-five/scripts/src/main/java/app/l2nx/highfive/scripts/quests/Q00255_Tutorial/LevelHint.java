/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00255_Tutorial;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.scripts.quests.Q00128_PailakaSongOfIceAndFire.Q00128_PailakaSongOfIceAndFire;
import app.l2nx.highfive.scripts.quests.Q00129_PailakaDevilsLegacy.Q00129_PailakaDevilsLegacy;
import app.l2nx.highfive.scripts.quests.Q00144_PailakaInjuredDragon.Q00144_PailakaInjuredDragon;
import app.l2nx.highfive.scripts.quests.Q00192_SevenSignsSeriesOfDoubt.Q00192_SevenSignsSeriesOfDoubt;
import app.l2nx.highfive.scripts.quests.Q00234_FatesWhisper.Q00234_FatesWhisper;
import app.l2nx.highfive.scripts.quests.Q10276_MutatedKaneusGludio.Q10276_MutatedKaneusGludio;
import app.l2nx.highfive.scripts.quests.Q10277_MutatedKaneusDion.Q10277_MutatedKaneusDion;
import app.l2nx.highfive.scripts.quests.Q10278_MutatedKaneusHeine.Q10278_MutatedKaneusHeine;
import app.l2nx.highfive.scripts.quests.Q10279_MutatedKaneusOren.Q10279_MutatedKaneusOren;
import app.l2nx.highfive.scripts.quests.Q10280_MutatedKaneusSchuttgart.Q10280_MutatedKaneusSchuttgart;
import app.l2nx.highfive.scripts.quests.Q10281_MutatedKaneusRune.Q10281_MutatedKaneusRune;
import app.l2nx.highfive.scripts.quests.Q10292_SevenSignsGirlOfDoubt.Q10292_SevenSignsGirlOfDoubt;
import java.util.List;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/**
 * What a character can do from some level on. The client knows each hint by a number, and reports the number when it notices the event itself.
 *
 * @param number one bit
 * @param audience who is told of it; the others only go on to the next one
 * @param voice {@code null} for none
 * @param toTheTeacher with an arrow to who teaches the class
 * @param next what the client is asked to report from then on, 0 for nothing
 */
@Builder(toBuilder = true)
record LevelHint(
        int level, int number, Audience audience, @Nullable String voice, int mark, boolean toTheTeacher, int next) {
    private static final int SECOND_TRANSFER_OF_A_KAMAEL = 39;

    static final List<LevelHint> ALL = List.of(
            builder()
                    .level(5)
                    .number(1_024)
                    .audience((player, _) -> !player.isMageClass())
                    .voice("tutorial_voice_014")
                    .mark(9)
                    .toTheTeacher(true)
                    .next(134_217_728)
                    .build(),
            builder()
                    .level(6)
                    .number(134_217_728)
                    .audience(everybody())
                    .voice("tutorial_voice_020")
                    .mark(24)
                    .next(2_048)
                    .build(),
            builder()
                    .level(7)
                    .number(2_048)
                    .audience((player, _) -> player.isMageClass())
                    .voice("tutorial_voice_019")
                    .mark(11)
                    .toTheTeacher(true)
                    .next(268_435_456)
                    .build(),
            builder()
                    .level(9)
                    .number(268_435_456)
                    .audience((player, _) -> player.getPlayerClass() == PlayerClass.FIGHTER)
                    .voice("tutorial_voice_021")
                    .mark(25)
                    .next(536_870_912)
                    .build(),
            builder()
                    .level(10)
                    .number(536_870_912)
                    .audience((player, _) -> !hearsOfTheWeaponAtLevel10(player))
                    .voice("tutorial_voice_030")
                    .mark(27)
                    .next(1_073_741_824)
                    .build(),
            builder()
                    .level(10)
                    .number(536_870_912)
                    .audience((player, _) -> hearsOfTheWeaponAtLevel10(player))
                    .voice("tutorial_voice_021")
                    .mark(25)
                    .next(1_073_741_824)
                    .build(),
            builder()
                    .level(12)
                    .number(1_073_741_824)
                    .audience((player, _) -> isNewOrc(player))
                    .voice("tutorial_voice_021")
                    .mark(25)
                    .next(67_108_864)
                    .build(),
            builder()
                    .level(15)
                    .number(67_108_864)
                    .audience(everybody())
                    .mark(17)
                    .next(4_096)
                    .build(),
            builder()
                    .level(18)
                    .number(4_096)
                    .audience(everybody())
                    .mark(13)
                    .next(16_777_216)
                    .build(),
            builder()
                    .level(35)
                    .number(16_777_216)
                    .audience((player, _) -> !isOfAKamaelClass(player))
                    .voice("tutorial_voice_023")
                    .mark(15)
                    .next(32)
                    .build(),
            builder()
                    .level(36)
                    .number(32)
                    .audience(stillWithout(Q00128_PailakaSongOfIceAndFire.class))
                    .mark(30)
                    .next(16_384)
                    .build(),
            builder()
                    .level(SECOND_TRANSFER_OF_A_KAMAEL)
                    .number(16_384)
                    .audience((player, _) ->
                            isOfAKamaelClass(player) && (player.getPlayerClass().level() == 1))
                    .voice("tutorial_voice_028")
                    .mark(15)
                    .next(64)
                    .build(),
            builder()
                    .level(61)
                    .number(64)
                    .audience(stillWithout(Q00129_PailakaDevilsLegacy.class))
                    .mark(31)
                    .next(128)
                    .build(),
            builder()
                    .level(73)
                    .number(128)
                    .audience(stillWithout(Q00144_PailakaInjuredDragon.class))
                    .mark(32)
                    .next(33_554_432)
                    .build(),
            builder()
                    .level(75)
                    .number(33_554_432)
                    .audience(stillWithout(Q00234_FatesWhisper.class))
                    .voice("tutorial_voice_024")
                    .mark(16)
                    .next(32_768)
                    .build(),
            builder()
                    .level(76)
                    .number(32_768)
                    .audience((player, quests) -> isOfAKamaelClass(player)
                            && quests.of(player, Q00234_FatesWhisper.class).isCompleted())
                    .mark(29)
                    .build());

    @FunctionalInterface
    interface Audience {
        boolean includes(Player player, Quests quests);
    }

    /**
     * A quest that waits for the character at one level: until it is completed the letter comes with the level, and while it is started a mark
     * comes with each entry.
     */
    @Builder(toBuilder = true)
    record Letter(int level, Class<?> quest, String page, Location place, int mark) {
        static final int MARK_OF_A_MUTATION = 33;
        static final int MARK_OF_THE_SEVEN_SIGNS = 34;

        static final List<Letter> ALL = List.of(
                builder()
                        .level(18)
                        .quest(Q10276_MutatedKaneusGludio.class)
                        .page("tw-gludio.html")
                        .place(new Location(-13900, 123822, -3112))
                        .mark(MARK_OF_A_MUTATION)
                        .build(),
                builder()
                        .level(28)
                        .quest(Q10277_MutatedKaneusDion.class)
                        .page("tw-dion.html")
                        .place(new Location(18199, 146081, -3080))
                        .mark(MARK_OF_A_MUTATION)
                        .build(),
                builder()
                        .level(38)
                        .quest(Q10278_MutatedKaneusHeine.class)
                        .page("tw-heine.html")
                        .place(new Location(108384, 221563, -3592))
                        .mark(MARK_OF_A_MUTATION)
                        .build(),
                builder()
                        .level(48)
                        .quest(Q10279_MutatedKaneusOren.class)
                        .page("tw-oren.html")
                        .place(new Location(81023, 56456, -1552))
                        .mark(MARK_OF_A_MUTATION)
                        .build(),
                builder()
                        .level(58)
                        .quest(Q10280_MutatedKaneusSchuttgart.class)
                        .page("tw-schuttgart.html")
                        .place(new Location(85868, -142164, -1342))
                        .mark(MARK_OF_A_MUTATION)
                        .build(),
                builder()
                        .level(68)
                        .quest(Q10281_MutatedKaneusRune.class)
                        .page("tw-rune.html")
                        .place(new Location(42596, -47988, -800))
                        .mark(MARK_OF_A_MUTATION)
                        .build(),
                builder()
                        .level(79)
                        .quest(Q00192_SevenSignsSeriesOfDoubt.class)
                        .page("tutorial-ss-79.html")
                        .place(new Location(81655, 54736, -1509))
                        .mark(MARK_OF_THE_SEVEN_SIGNS)
                        .build(),
                builder()
                        .level(81)
                        .quest(Q10292_SevenSignsGirlOfDoubt.class)
                        .page("tutorial-ss-81.html")
                        .place(new Location(146995, 23755, -1984))
                        .mark(MARK_OF_THE_SEVEN_SIGNS)
                        .build());
    }

    /** @return the number of the hint for the level the player has reached, 0 for none */
    static int numberFor(Player player, int level) {
        if ((level == SECOND_TRANSFER_OF_A_KAMAEL) && (player.getRace() != Race.KAMAEL)) {
            return 0;
        }
        return ALL.stream()
                .filter(hint -> hint.level == level)
                .mapToInt(LevelHint::number)
                .findFirst()
                .orElse(0);
    }

    private static Audience everybody() {
        return (_, _) -> true;
    }

    private static Audience stillWithout(Class<?> quest) {
        return (player, quests) -> !quests.of(player, quest).isCompleted();
    }

    private static boolean isOfAKamaelClass(Player player) {
        return player.getPlayerClass().getRace() == Race.KAMAEL;
    }

    private static boolean isNewOrc(Player player) {
        return (player.getPlayerClass() == PlayerClass.ORC_FIGHTER)
                || (player.getPlayerClass() == PlayerClass.ORC_MAGE);
    }

    /** A Human Fighter has heard of it a level before, an Orc hears of it two levels later. */
    private static boolean hearsOfTheWeaponAtLevel10(Player player) {
        return Beginner.of(player).isPresent() && (player.getPlayerClass() != PlayerClass.FIGHTER) && !isNewOrc(player);
    }
}
