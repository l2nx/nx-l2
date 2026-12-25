/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import app.l2nx.highfive.entity.Location;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * The community board of the client.
 *
 * @param enabled whether it opens
 * @param firstPage the command of the page it opens with
 * @param inPeaceZonesOnly whether it opens only in towns and other zones of peace
 * @param neverInCombat whether its services and shops refuse who fights, duels, casts, is dead, has a private store or
 *     plays in the Olympiad or an event
 * @param neverWithKarma whether it opens for nobody with karma
 * @param custom shops and services
 */
@Validated
@ConfigurationProperties("l2nx.community-board")
public record CommunityBoardSettings(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("_bbshome") @NotBlank String firstPage,
        @DefaultValue("false") boolean inPeaceZonesOnly,
        @DefaultValue("true") boolean neverInCombat,
        @DefaultValue("true") boolean neverWithKarma,
        @DefaultValue Custom custom) {
    /**
     * Another first page, with shops and services. All of them need {@code custom.enabled}.
     *
     * @param enabled whether there is one
     * @param currency the item that pays for the services; 57 is adena
     * @param shops whether it has shops
     */
    public record Custom(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("57") @Positive int currency,
            @DefaultValue("true") boolean shops,
            @DefaultValue Teleports teleports,
            @DefaultValue Buffs buffs,
            @DefaultValue Heal heal,
            @DefaultValue Premium premium) {}

    /**
     * Takes a player to a place.
     *
     * @param enabled whether it does
     * @param price of one, 0 for free
     * @param places {@code Giran 82698 148638 -3473}: the name that the page has in its links, then x, y and z
     */
    public record Teleports(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("0") @PositiveOrZero int price,

            @DefaultValue({
                "Giran 82698 148638 -3473",
                "Aden 147450 27064 -2208",
                "Goddard 147725 -56517 -2780",
                "Rune 44070 -50243 -796",
                "Dion 18748 145437 -3132",
                "Oren 82321 55139 -1529",
                "Gludio -14225 123540 -3121",
                "Schuttgart 87358 -141982 -1341",
                "Heine 111115 219017 -3547",
                "Gludin -83063 150791 -3133",
                "Hunters 116589 76268 -2734",
                "TalkingIsland -82687 243157 -3734",
                "Dwarven 116551 -182493 -1525",
                "Orc -44211 -113521 -241",
                "DarkElven 12428 16551 -4588",
                "Elven 45873 49288 -3064",
                "Kamael -116934 46616 368"
            })
            List<BoardTeleport> places) {
        /** @return {@code null} for a name that is none of the places */
        public @Nullable Location placeOf(String name) {
            return places.stream()
                    .filter(place -> place.name().equals(name))
                    .findFirst()
                    .map(BoardTeleport::location)
                    .orElse(null);
        }
    }

    /**
     * Gives buffs to a player and its servitor.
     *
     * @param enabled whether it does
     * @param price of each, 0 for free
     * @param skills it can give, and no others, whatever a page offers
     * @param showsCast whether the client shows how each is cast
     */
    public record Buffs(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("0") @PositiveOrZero int price,

            @DefaultValue({
                "1077", "1240", "1086", "1032", "1073", "1036", "1035", "1068", "1040", "1044", "1182", "1191", "1033",
                "1189", "1392", "1393", "1303", "1059", "1242", "1268"
            })
            Set<Integer> skills,

            @DefaultValue("false") boolean showsCast) {}

    /**
     * Restores the HP, MP and CP of a player and its servitor.
     *
     * @param enabled whether it does
     * @param price of one, 0 for free
     */
    public record Heal(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("0") @PositiveOrZero int price) {}

    /**
     * Sells days of premium.
     *
     * @param enabled whether it does; needs {@code l2nx.premium.enabled}
     * @param currency the item that pays for them; 57 is adena
     * @param pricePerDay how many of it
     */
    public record Premium(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("57") @Positive int currency,
            @DefaultValue("1000000") @PositiveOrZero int pricePerDay) {}
}
