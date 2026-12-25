/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pvp;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import java.util.Set;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Fights between players.
 *
 * @param flag the purple name of who attacks a player
 * @param drop what a player loses at death
 * @param antiFeed against kills that are arranged
 * @param murdererCounts whether a victory over a player with karma counts as one in PvP
 * @param peaceZones whom towns and other zones of peace protect; holds for who comes in from now on
 * @param announcements of what players kill each other
 */
@Validated
@ConfigurationProperties("l2nx.pvp")
public record PvpSettings(
        @DefaultValue Flag flag,
        @DefaultValue Drop drop,
        @DefaultValue AntiFeed antiFeed,
        @DefaultValue("false") boolean murdererCounts,
        @DefaultValue("everybody") @NotNull PeaceZones peaceZones,
        @DefaultValue Announcements announcements) {
    public enum PeaceZones {
        EVERYBODY,
        /** Not who takes part in a siege, as long as it lasts. */
        ALL_BUT_SIEGE_SIDES,
        NOBODY
    }

    /**
     * The purple name of who attacks a player.
     *
     * @param afterInnocent how long it lasts after a hit on a player without a flag
     * @param afterFlagged how long it lasts after a hit on a player with one
     * @param atRaids an attack on a raid boss gives it too
     * @param atChampions an attack on a champion gives it too
     * @param byServitor the same for the owner of a servitor or a pet that attacks one of these
     */
    public record Flag(
            @DefaultValue("2m") @NotNull @DurationMin Duration afterInnocent,
            @DefaultValue("1m") @NotNull @DurationMin Duration afterFlagged,
            @DefaultValue("false") boolean atRaids,
            @DefaultValue("false") boolean atChampions,
            @DefaultValue("false") boolean byServitor) {}

    /**
     * What a player loses at death.
     *
     * @param minMurders a player with karma and fewer of them loses nothing
     * @param gameMasters whether they lose something too
     * @param neverItems ids of items that stay; adena stays anyway
     * @param neverPetItems ids of items of pets that stay
     */
    public record Drop(
            @DefaultValue("6") @PositiveOrZero int minMurders,
            @DefaultValue("false") boolean gameMasters,

            @DefaultValue({
                "57", "1147", "425", "1146", "461", "10", "2368", "7", "6", "2370", "2369", "6842", "6611", "6612",
                "6613", "6614", "6615", "6616", "6617", "6618", "6619", "6620", "6621", "7694", "8181", "5575", "9388",
                "9389", "9390"
            })
            Set<Integer> neverItems,

            @DefaultValue({"2375", "3500", "3501", "3502", "4422", "4423", "4424", "4425", "6648", "6649", "6650"})
            Set<Integer> neverPetItems) {}

    /**
     * A kill that looks arranged gives neither points nor reputation.
     *
     * @param enabled whether kills are looked at
     * @param sameAddress killer and killed come from one address
     * @param unknownAddress as from one address, when one of them has lost the connection
     * @param interval the killed died before in this time, 0 for no such check
     */
    public record AntiFeed(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("true") boolean sameAddress,
            @DefaultValue("true") boolean unknownAddress,
            @DefaultValue("2m") @NotNull @DurationMin Duration interval) {}

    /**
     * Everybody in the game is told who has killed whom, but nothing about game masters who kill.
     *
     * @param enabled whether it is done
     * @param asSystemMessage as a line of the system, else as an announcement
     * @param murder what is said when the dead had no purple name; $killer and $target stand for the names
     * @param victory what is said when the dead had one
     */
    public record Announcements(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("true") boolean asSystemMessage,

            @DefaultValue("$killer has slaughtered $target") @NotBlank
            String murder,

            @DefaultValue("$killer has defeated $target") @NotBlank
            String victory) {}
}
