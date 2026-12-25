/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * What skills leave on a creature for a while.
 *
 * @param buffs at once, and one more for each level of Divine Inspiration
 * @param triggered at once, of those that go off by themselves
 * @param dances at once, songs included
 * @param dancesCancellable whether a player can take a dance or a song off itself
 * @param dancesCostMore whether each dance and song costs more MP the more of them are on the player
 * @param toldAtEntry whether a player reads in the chat which effects it still has when it enters the game
 * @param tick between two parts of what works little by little; how much each part does grows with it
 */
@Validated
@ConfigurationProperties("l2nx.skill.effects")
public record EffectSettings(
        @DefaultValue("20") @PositiveOrZero int buffs,
        @DefaultValue("12") @PositiveOrZero int triggered,
        @DefaultValue("12") @PositiveOrZero int dances,
        @DefaultValue("false") boolean dancesCancellable,
        @DefaultValue("true") boolean dancesCostMore,
        @DefaultValue("false") boolean toldAtEntry,

        @DefaultValue("666ms") @NotNull @DurationMin(millis = 1)
        Duration tick,

        @DefaultValue Kept kept) {
    /**
     * What a player finds again.
     *
     * @param afterLogout whether effects and cooldowns are saved at all
     * @param subclassEffects whether a class has its effects again when the player comes back to it; its cooldowns it
     *     always has
     * @param dances whether dances and songs are among the effects that are saved
     * @param toggles whether those that stay on until they are taken off are
     */
    public record Kept(
            @DefaultValue("true") boolean afterLogout,
            @DefaultValue("false") boolean subclassEffects,
            @DefaultValue("false") boolean dances,
            @DefaultValue("false") boolean toggles) {}
}
