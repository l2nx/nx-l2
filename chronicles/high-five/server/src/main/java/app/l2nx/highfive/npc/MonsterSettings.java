/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npc;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import java.util.Map;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** How monsters find their prey, how far they follow it, and what is left of them. */
@Validated
@ConfigurationProperties("l2nx.monster")
public record MonsterSettings(
        @DefaultValue Aggression aggression,
        @DefaultValue Leash leash,
        @DefaultValue Corpse corpse,
        @DefaultValue Minions minions) {
    /**
     * Whom a monster attacks on sight.
     *
     * @param inPeaceZones whether also who stands in a peace zone
     * @param maxRange at most, whatever its data say; taken when the data of the NPCs are read
     * @param staysAtTheDead whether it keeps to a player it has killed, or looks for the next one
     * @param huntedByGuards whether guards attack monsters that attack on sight
     */
    public record Aggression(
            @DefaultValue("true") boolean inPeaceZones,
            @DefaultValue("450") @PositiveOrZero int maxRange,
            @DefaultValue("false") boolean staysAtTheDead,
            @DefaultValue("false") boolean huntedByGuards) {}

    /**
     * How far from its place a monster goes. Grand bosses follow no such rule.
     *
     * @param drift by itself, with nobody to fight
     * @param enabled whether one that has followed a player too far gives up and goes back
     * @param range too far for a monster; a spawn can have a longer one of its own
     * @param raidBosses the same as enabled, for raid bosses
     * @param raidBossRange too far for a raid boss
     * @param inInstances whether the rule holds in instances too
     * @param restoresLife whether who gives up has all its HP and MP again
     */
    public record Leash(
            @DefaultValue("300") @PositiveOrZero int drift,
            @DefaultValue("false") boolean enabled,
            @DefaultValue("2000") @PositiveOrZero int range,
            @DefaultValue("false") boolean raidBosses,
            @DefaultValue("4000") @PositiveOrZero int raidBossRange,
            @DefaultValue("false") boolean inInstances,
            @DefaultValue("true") boolean restoresLife) {}

    /**
     * How long a dead monster lies there, in whole seconds.
     *
     * @param time unless its data say another one; taken when the data of the NPCs are read
     * @param spoiledLonger so much more for one that is spoiled or sown
     * @param unusableBefore so long before it vanishes no skill that needs a corpse works on it any more
     */
    public record Corpse(
            @DefaultValue("7s") @NotNull @DurationMin Duration time,
            @DefaultValue("10s") @NotNull @DurationMin Duration spoiledLonger,
            @DefaultValue("2s") @NotNull @DurationMin Duration unusableBefore) {}

    /**
     * Those that come with a leader.
     *
     * @param respawn {@code 22450: 30s} for minions of NPC 22450 that come back after 30 seconds, whatever the data of their
     *     leader say; 0 for never
     * @param goWithTheirLeader whether they vanish when it dies; those of a raid boss always do
     */
    public record Minions(
            @DefaultValue Map<Integer, @DurationMin Duration> respawn,
            @DefaultValue("false") boolean goWithTheirLeader) {}
}
