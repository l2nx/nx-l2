/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * New characters.
 *
 * @param races that a new character may be of
 */
@ConfigurationProperties("l2nx.character.creation")
public record CharacterCreationSettings(
        @DefaultValue({"human", "elf", "dark-elf", "orc", "dwarf", "kamael"})
        Set<Race> races) {}
