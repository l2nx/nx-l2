/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * New characters.
 *
 * @param races that a new character may be of
 * @param adena it begins with
 * @param level it begins at
 * @param sp skill points it begins with
 * @param place where it appears, instead of the village of its race
 */
@Validated
@ConfigurationProperties("l2nx.character.creation")
public record CharacterCreationSettings(
        @DefaultValue({"human", "elf", "dark-elf", "orc", "dwarf", "kamael"})
        Set<Race> races,

        @DefaultValue("0") @PositiveOrZero long adena,
        @DefaultValue("1") @Min(1) @Max(Byte.MAX_VALUE) int level,
        @DefaultValue("0") @PositiveOrZero int sp,
        @DefaultValue Place place) {
    /**
     * One place for all of them, in the coordinates of the world. As shipped it is Giran.
     *
     * @param enabled whether new characters appear there
     * @param x to the east
     * @param y to the south
     * @param z height
     */
    public record Place(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("83020") int x,
            @DefaultValue("147880") int y,
            @DefaultValue("-3469") int z) {}
}
