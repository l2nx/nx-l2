/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.others;

import app.l2nx.highfive.clock.ClockBridge;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The talismans that the court magicians of the castles and the support unit captains of the fortresses give for
 * epaulettes.
 *
 * @author St3eT
 */
public final class Talismans {
    private static final int PERCENT = 100;

    private static final List<TalismanGroup> RARE = List.of(
            new TalismanGroup(
                    5,
                    List.of(
                            new Talisman(25, 9931), // Red Talisman of Meditation
                            new Talisman(50, 9932), // Blue Talisman - Divine Protection
                            new Talisman(75, 10416), // Blue Talisman - Explosion
                            new Talisman(99, 10417))), // Blue Talisman - Magic Explosion
            new TalismanGroup(
                    15,
                    List.of(
                            new Talisman(20, 9917), // Red Talisman of Minimum Clarity
                            new Talisman(40, 9918), // Red Talisman of Maximum Clarity
                            new Talisman(60, 9928), // Red Talisman of Mental Regeneration
                            new Talisman(80, 9929), // Blue Talisman of Protection
                            new Talisman(99, 9920))), // Blue Talisman of Invisibility
            new TalismanGroup(
                    30,
                    List.of(
                            new Talisman(12, 9916), // Blue Talisman of Defense
                            new Talisman(25, 9923), // Black Talisman - Escape
                            new Talisman(37, 9924), // Blue Talisman of Healing
                            new Talisman(50, 9925), // Red Talisman of Recovery
                            new Talisman(62, 9926), // Blue Talisman of Defense
                            new Talisman(75, 9927), // Blue Talisman of Magic Defense
                            new Talisman(87, 10518), // Red Talisman - Life Force
                            new Talisman(99, 10424)))); // Blue Talisman - Greater Healing

    private static final int[] COMMON = {
        9914, // Blue Talisman of Power
        9915, // Blue Talisman of Wild Magic
        9920, // Blue Talisman of Invisibility
        9921, // Blue Talisman - Shield Protection
        9922, // Black Talisman - Mending
        9933, // Yellow Talisman of Power
        9934, // Yellow Talisman of Violent Haste
        9935, // Yellow Talisman of Arcane Defense
        9936, // Yellow Talisman of Arcane Power
        9937, // Yellow Talisman of Arcane Haste
        9938, // Yellow Talisman of Accuracy
        9939, // Yellow Talisman of Defense
        9940, // Yellow Talisman of Alacrity
        9941, // Yellow Talisman of Speed
        9942, // Yellow Talisman of Critical Reduction
        9943, // Yellow Talisman of Critical Damage
        9944, // Yellow Talisman of Critical Dodging
        9945, // Yellow Talisman of Evasion
        9946, // Yellow Talisman of Healing
        9947, // Yellow Talisman of CP Regeneration
        9948, // Yellow Talisman of Physical Regeneration
        9949, // Yellow Talisman of Mental Regeneration
        9950, // Grey Talisman of Weight Training
        9952, // Orange Talisman - Hot Springs CP Potion
        9953, // Orange Talisman - Elixir of Life
        9954, // Orange Talisman - Elixir of Mental Strength
        9955, // Black Talisman - Vocalization
        9956, // Black Talisman - Arcane Freedom
        9957, // Black Talisman - Physical Freedom
        9958, // Black Talisman - Rescue
        9959, // Black Talisman - Free Speech
        9960, // White Talisman of Bravery
        9961, // White Talisman of Motion
        9962, // White Talisman of Grounding
        9963, // White Talisman of Attention
        9964, // White Talisman of Bandages
        9965, // White Talisman of Protection
        10418, // White Talisman - Storm
        10420, // White Talisman - Water
        10519, // White Talisman - Earth
        10422, // White Talisman - Light
        10423, // Blue Talisman - Self-Destruction
        10419, // White Talisman - Darkness, only in a castle
    };

    /** The draws beyond the common talismans give a White Talisman - Fire. */
    private static final int DRAWS_OF_THE_COMMON = 46;

    private static final int WHITE_FIRE = 10421;

    /** @param last the highest number out of a hundred that gives one of the group */
    private record TalismanGroup(int last, List<Talisman> talismans) {}

    /** @param last the highest number out of a hundred that gives it */
    private record Talisman(int last, int itemId) {}

    private Talismans() {}

    public static final Set<Integer> OF_A_CASTLE = allWith(COMMON.length);
    public static final Set<Integer> OF_A_FORTRESS = allWith(COMMON.length - 1);

    private static Set<Integer> allWith(int commons) {
        return Stream.of(
                        RARE.stream()
                                .flatMap(group -> group.talismans().stream())
                                .map(Talisman::itemId),
                        Arrays.stream(COMMON, 0, commons).boxed(),
                        Stream.of(WHITE_FIRE))
                .flatMap(Function.identity())
                .collect(Collectors.toUnmodifiableSet());
    }

    /** @return the id of the item */
    public static int drawInACastle() {
        return draw(COMMON.length);
    }

    /** @return the id of the item */
    public static int drawInAFortress() {
        return draw(COMMON.length - 1);
    }

    /** @param commons how many of the common talismans there are to draw, from the first one on */
    private static int draw(int commons) {
        final int group = ClockBridge.random().nextInt(PERCENT);
        for (TalismanGroup rare : RARE) {
            if (group <= rare.last()) {
                return drawFrom(rare);
            }
        }
        final int common = ClockBridge.random().nextInt(DRAWS_OF_THE_COMMON);
        return common < commons ? COMMON[common] : WHITE_FIRE;
    }

    private static int drawFrom(TalismanGroup group) {
        final int drawn = ClockBridge.random().nextInt(PERCENT);
        return group.talismans().stream()
                .filter(talisman -> drawn <= talisman.last())
                .findFirst()
                .orElseThrow()
                .itemId();
    }
}
