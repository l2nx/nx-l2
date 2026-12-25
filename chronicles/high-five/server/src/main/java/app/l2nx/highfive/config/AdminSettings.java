/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What game masters may do.
 *
 * @param rightsForEverybody whether every character has all the rights of the highest access level. Never on a server that
 *     others can reach: any player could then take it over
 * @param entry what one has from the first moment, each only if the access level allows the command for it
 * @param heroGlow whether they glow like heroes
 * @param itemConditions whether the conditions of an item hold for them too
 * @param skillConditions whether the conditions of a skill hold for them too
 * @param boundItems whether they may drop and exchange items that are bound to their owner
 * @param leavingFights whether they may restart or leave the game in the middle of a fight
 * @param namedInAnnouncements whether an announcement ends with the name of who made it
 * @param targetSkills whether they have the special skills for one target from the entry on
 * @param auraSkills whether they have the special skills for everybody around from the entry on; with one of the two
 *     {@code //switch_gm_buffs} changes between them
 * @param dialogPaths whether the chat tells them which file a dialog comes from
 * @param speedByHaste whether {@code //gmspeed} does the same as {@code //superhaste}
 */
@Validated
@ConfigurationProperties("l2nx.admin")
public record AdminSettings(
        @DefaultValue("false") boolean rightsForEverybody,
        @DefaultValue Entry entry,
        @DefaultValue("false") boolean heroGlow,
        @DefaultValue("true") boolean itemConditions,
        @DefaultValue("true") boolean skillConditions,
        @DefaultValue("false") boolean boundItems,
        @DefaultValue("true") boolean leavingFights,
        @DefaultValue("false") boolean namedInAnnouncements,
        @DefaultValue("false") boolean targetSkills,
        @DefaultValue("false") boolean auraSkills,
        @DefaultValue("true") boolean dialogPaths,
        @DefaultValue("false") boolean speedByHaste) {
    /**
     * @param hidden invisible, invulnerable and silent at once, whatever the next three say; the answers to commands come as
     *     lines of the chat then
     * @param invulnerable nothing hurts one
     * @param invisible nobody sees one
     * @param silent nobody can whisper to one
     * @param weightless the bag never slows one down; not together with hidden
     * @param listed in the list of game masters that players can ask for
     */
    public record Entry(
            @DefaultValue("true") boolean hidden,
            @DefaultValue("true") boolean invulnerable,
            @DefaultValue("true") boolean invisible,
            @DefaultValue("false") boolean silent,
            @DefaultValue("false") boolean weightless,
            @DefaultValue("false") boolean listed) {}
}
