/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npc;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What players see of NPCs and may do to them.
 *
 * @param attackable whether a player can force an attack on an NPC whose data do not make it attackable
 * @param statsForPlayers whether a click with shift shows its stats to everybody, or to game masters only
 * @param levelShown before the name of a monster
 * @param aggressionShown whether a monster attacks on sight and calls its kind, before its name
 * @param crestWithoutQuest whether the NPCs of a town show the crest of the clan that owns its castle at once, or when its
 *     lord has done the quest for it
 * @param randomEnchant a glow by chance on the weapon of every NPC, for the eye only
 * @param speedsWithoutBonus whether it walks and casts as fast as its data say, or gets the bonus of DEX and WIT as players
 *     do; holds for all only after a restart
 * @param idle how often one that has nothing to do moves
 * @param idleMonsters how often a monster that has nothing to do moves
 */
@Validated
@ConfigurationProperties("l2nx.npc")
public record NpcSettings(
        @DefaultValue("true") boolean attackable,
        @DefaultValue("false") boolean statsForPlayers,
        @DefaultValue("false") boolean levelShown,
        @DefaultValue("false") boolean aggressionShown,
        @DefaultValue("false") boolean crestWithoutQuest,
        @DefaultValue("false") boolean randomEnchant,
        @DefaultValue("true") boolean speedsWithoutBonus,
        @DefaultValue Idle idle,
        @DefaultValue Idle idleMonsters) {
    /**
     * For the eye only: by chance between the two times, in whole seconds.
     *
     * @param shortest between two of these moves
     * @param longest between two of these moves; 0 for never
     */
    public record Idle(
            @DefaultValue("5s") @NotNull @DurationMin Duration shortest,
            @DefaultValue("1m") @NotNull @DurationMin Duration longest) {}
}
