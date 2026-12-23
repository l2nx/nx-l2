/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

/** Who gives a creature a skill. What one gives does not touch what another one gave. */
public enum SkillSource {
    /** Of an NPC. */
    TEMPLATE,
    SCRIPT,
    /** The class in play. */
    LEARNED,
    /** All that is worn, with its enchant, its augmentation and the armor set. */
    ITEM(false),
    /** In the bag. */
    RUNE,
    CLAN,
    /** The castle or the fort of the clan, which never has both. */
    RESIDENCE,
    /** The leader of a clan that may take part in a siege. */
    SIEGE,
    HERO,
    NOBLE,
    /** The Seal of Strife. */
    SEVEN_SIGNS,
    /** The wyvern the player rides. */
    MOUNT,
    /** Those that call a strider or a wyvern for nothing, where the server allows it. */
    FREE_MOUNTS,
    GAME_MASTER,
    CURSED_WEAPON,
    DEATH_PENALTY,
    WEIGHT,
    /** What is worn is of a grade above the expertise. */
    GRADE_PENALTY,
    TRANSFORMATION(false);

    private final boolean endsEffects;

    SkillSource() {
        this(true);
    }

    SkillSource(boolean endsEffects) {
        this.endsEffects = endsEffects;
    }

    /**
     * Whether an active skill that nobody gives any more takes the effects with it that it has on the creature; those of a
     * passive one and of a toggle always go.
     */
    boolean endsEffects() {
        return endsEffects;
    }
}
