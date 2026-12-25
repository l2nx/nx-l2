/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.autoplay;

import jakarta.validation.constraints.Positive;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * A character hunts by itself while its player is there: {@code .play} opens the menu.
 *
 * @param enabled whether it can
 * @param usesPotions whether it drinks the potion the player has chosen
 * @param usesSkills whether it uses the skills the player has chosen
 * @param usesItems whether it uses the items the player has chosen
 * @param resumes whether who left the game while hunting goes on at the next entry
 * @param assistsLeader whether a member of a party attacks what its leader attacks
 * @param shortRange in which it looks for monsters, when the player has chosen the short one
 * @param longRange the other one
 * @param premiumOnly whether only premium accounts may; needs the premium system
 * @param neverSkills ids of skills the menu does not offer
 * @param neverItems ids of items the menu does not offer
 * @param leftItems ids of items it does not pick up; as shipped the two cursed weapons
 * @param greeting a line for who enters the game, nothing for none
 */
@Validated
@ConfigurationProperties("l2nx.autoplay")
public record AutoHuntSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("true") boolean usesPotions,
        @DefaultValue("true") boolean usesSkills,
        @DefaultValue("true") boolean usesItems,
        @DefaultValue("false") boolean resumes,
        @DefaultValue("false") boolean assistsLeader,
        @DefaultValue("600") @Positive int shortRange,
        @DefaultValue("1400") @Positive int longRange,
        @DefaultValue("false") boolean premiumOnly,
        @DefaultValue("42") Set<Integer> neverSkills,
        @DefaultValue Set<Integer> neverItems,
        @DefaultValue({"8190", "8689"}) Set<Integer> leftItems,
        String greeting) {
    public AutoHuntSettings {
        greeting = StringUtils.trimToNull(greeting);
    }
}
