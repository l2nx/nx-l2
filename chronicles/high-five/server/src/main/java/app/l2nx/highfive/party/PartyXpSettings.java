/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.highfive.entity.groups.PartyExpType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Who of a party gets experience for a kill.
 *
 * @param cutoff {@code highfive} for a share by the gap of levels, {@code level} for nobody too far below the highest,
 *     {@code percentage} for nobody whose part of the levels is too small, {@code auto} for nobody whose share is less
 *     than the bonus the party gets for having it, {@code none} for everybody
 * @param gaps {@code "10-14 30%"} for 30 percent to who is 10 to 14 levels below the highest, nothing for a gap that is
 *     not listed; for {@code highfive}
 * @param levels below the highest at most, for {@code level}
 * @param percent of the squares of all levels at least, for {@code percentage}
 */
@Validated
@ConfigurationProperties("l2nx.party.xp")
public record PartyXpSettings(
        @DefaultValue("highfive") @NotNull PartyExpType cutoff,
        @DefaultValue({"0-9 100%", "10-14 30%", "15-99 0%"}) List<GapShare> gaps,
        @DefaultValue("20") @PositiveOrZero int levels,
        @DefaultValue("3") @PositiveOrZero double percent) {}
