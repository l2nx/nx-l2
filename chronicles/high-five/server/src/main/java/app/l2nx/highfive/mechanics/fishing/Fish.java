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
package app.l2nx.highfive.mechanics.fishing;

import app.l2nx.highfive.util.StatSet;
import lombok.Getter;

/**
 * Class for the Fish object.
 * @author nonom
 */
public class Fish implements Cloneable {
    @Getter
    private final int fishId;

    @Getter
    private final int itemId;

    @Getter
    private final String itemName;

    @Getter
    private FishGroup fishGroup;

    @Getter
    private final int fishLevel;

    @Getter
    private final double fishBiteRate;

    /** Percent, at each check for a bite. */
    @Getter
    private final double biteChance;

    @Getter
    private final int fishHp;

    @Getter
    private final int fishMaxLength;

    @Getter
    private final double fishLengthRate;

    @Getter
    private final double hpRegen;

    /** How long a player waits for a bite at most, after the first check. */
    @Getter
    private final int maxWaitSeconds;

    @Getter
    private final int combatDuration;

    /** The time between two checks for a bite, in tenths of a second. */
    @Getter
    private final int biteCheckTenths;

    @Getter
    private final double gutsCheckProbability;

    @Getter
    private final double cheatingProb;

    @Getter
    private final int fishGrade;

    public Fish(StatSet set) {
        fishId = set.getInt("fishId");
        itemId = set.getInt("itemId");
        itemName = set.getString("itemName");
        final String groupName = set.getString("fishGroup");
        fishGroup = FishGroup.ofDatapackName(groupName)
                .orElseThrow(() -> new IllegalArgumentException("Unknown fish group: " + groupName));
        fishLevel = set.getInt("fishLevel");
        fishBiteRate = set.getDouble("fishBiteRate"); // TODO: Support needed.
        biteChance = set.getDouble("fishGuts");
        fishHp = set.getInt("fishHp");
        fishMaxLength = set.getInt("fishMaxLength"); // TODO: Support needed.
        fishLengthRate = set.getDouble("fishLengthRate"); // TODO: Support needed.
        hpRegen = set.getDouble("hpRegen");
        maxWaitSeconds = set.getInt("startCombatTime");
        combatDuration = set.getInt("combatDuration");
        biteCheckTenths = set.getInt("gutsCheckTime");
        gutsCheckProbability = set.getDouble("gutsCheckProbability"); // TODO: Support needed.
        cheatingProb = set.getDouble("cheatingProb"); // TODO: Support needed.
        fishGrade = getGradeId(set.getString("fishGrade"));
    }

    /** The fish data is shared static data, so a different group comes as a copy. */
    public Fish withFishGroup(FishGroup group) {
        try {
            final Fish copy = (Fish) super.clone();
            copy.fishGroup = group;
            return copy;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    /**
     * @param name the Grade Name.
     * @return the fish Grade Id.
     */
    private int getGradeId(String name) {
        switch (name) {
            case "fish_easy": {
                return 0;
            }
            case "fish_hard": {
                return 2;
            }
            case "fish_normal":
            default: {
                return 1;
            }
        }
    }
}
