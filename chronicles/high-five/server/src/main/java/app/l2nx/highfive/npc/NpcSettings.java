/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npc;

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
        @DefaultValue("true") boolean speedsWithoutBonus) {}
