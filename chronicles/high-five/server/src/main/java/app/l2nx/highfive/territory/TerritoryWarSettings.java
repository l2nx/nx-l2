/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The war of the nine territories.
 *
 * @param length after which every ward stays where it is
 * @param wardCarrierVulnerableInPeaceZone whether who carries a ward can be killed in a peace zone, unlike anybody else
 * @param wardsStandBetweenWars whether the wards of a castle can be seen while there is no war
 * @param wardsGoHomeAtTheStart whether each ward returns to its own castle when a war begins
 */
@Validated
@ConfigurationProperties("l2nx.territory-war")
public record TerritoryWarSettings(
        @DefaultValue("2h") @NotNull @DurationMin(minutes = 1)
        Duration length,

        @DefaultValue("false") boolean wardCarrierVulnerableInPeaceZone,
        @DefaultValue("false") boolean wardsStandBetweenWars,
        @DefaultValue("true") boolean wardsGoHomeAtTheStart,
        @DefaultValue Badges badges) {
    /**
     * What is paid with the badges of a territory.
     *
     * @param noblesse for the rank of a noble
     * @param strider for a strider
     * @param guardianStrider for a Guardian's Strider
     */
    public record Badges(
            @DefaultValue("100") @PositiveOrZero int noblesse,
            @DefaultValue("50") @PositiveOrZero int strider,
            @DefaultValue("80") @PositiveOrZero int guardianStrider) {}
}
