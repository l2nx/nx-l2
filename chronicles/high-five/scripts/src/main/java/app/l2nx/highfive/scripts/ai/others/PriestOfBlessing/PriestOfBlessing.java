/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.others.PriestOfBlessing;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.util.FormatUtil;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * The priests of blessing sell the voice of Nevit and an hourglass for the level of the player, each once in twenty hours.
 *
 * @author Gnacik
 */
@RequiredArgsConstructor
public final class PriestOfBlessing implements Script {
    private static final int PRIEST = 32783;
    private static final int VOICE_OF_NEVIT = 17094;
    private static final int PRICE_OF_THE_VOICE = 100_000;
    private static final Duration UNTIL_THE_NEXT = Duration.ofHours(20);
    private static final CharacterValue VOICE_AGAIN_AT = CharacterValue.named("PriestOfBlessing", "voiceAgainAt");

    /** There are five of each kind, one after the other. */
    private static final int HOURGLASSES_OF_A_KIND = 5;

    private static final List<Hourglass> HOURGLASSES = List.of(
            new Hourglass(20, 4_000, 17095, CharacterValue.named("PriestOfBlessing", "hourglass0AgainAt")),
            new Hourglass(40, 30_000, 17100, CharacterValue.named("PriestOfBlessing", "hourglass1AgainAt")),
            new Hourglass(52, 110_000, 17105, CharacterValue.named("PriestOfBlessing", "hourglass2AgainAt")),
            new Hourglass(61, 310_000, 17110, CharacterValue.named("PriestOfBlessing", "hourglass3AgainAt")),
            new Hourglass(76, 970_000, 17115, CharacterValue.named("PriestOfBlessing", "hourglass4AgainAt")),
            new Hourglass(80, 2_160_000, 17120, CharacterValue.named("PriestOfBlessing", "hourglass5AgainAt")),
            new Hourglass(
                    Integer.MAX_VALUE,
                    5_000_000,
                    17125,
                    CharacterValue.named("PriestOfBlessing", "hourglass6AgainAt")));

    private static final List<Location> PLACES = List.of(
            new Location(-84144, 243148, -3713, 8473),
            new Location(-119694, 44553, 365, 33023),
            new Location(45412, 48358, -3060, 50020),
            new Location(115626, -177944, -905, 38058),
            new Location(12086, 16583, -4587, 63000),
            new Location(-45032, -113561, -192, 32767),
            new Location(-83123, 150921, -3132, 2280),
            new Location(-13921, 121937, -2989, 30212),
            new Location(87123, -141327, -1340, 49153),
            new Location(43520, -47590, -792, 43738),
            new Location(148060, -55314, -2728, 40961),
            new Location(82801, 149381, -3464, 53707),
            new Location(82431, 53281, -1496, 16383),
            new Location(147063, 25943, -2013, 49151),
            new Location(111169, 221052, -3549, 0),
            new Location(15907, 142901, -2688, 14324),
            new Location(116973, 77245, -2697, 41760));

    private final Items items;
    private final Spawns spawns;

    /** @param belowLevel the first level it is not for any more */
    private record Hourglass(int belowLevel, int price, int firstItem, CharacterValue againAt) {}

    @Override
    public void register(ScriptRegistration on) {
        on.npc(PRIEST)
                .firstTalk(this::welcome)
                .pages("32783-1.htm", "32783-2.htm")
                .link("buy_voice", this::sellTheVoice)
                .link("buy_hourglass", this::sellAnHourglass);
        on.whenLoaded(() -> PLACES.forEach(place -> spawns.spawn(PRIEST, place)));
    }

    private void welcome(Talk talk) {
        talk.open(
                "32783.htm",
                Map.of(
                        "donate",
                        FormatUtil.formatAdena(hourglassFor(talk.player()).price())));
    }

    private static Hourglass hourglassFor(Player player) {
        return HOURGLASSES.stream()
                .filter(hourglass -> player.getLevel() < hourglass.belowLevel())
                .findFirst()
                .orElseThrow();
    }

    private void sellTheVoice(Click click) {
        sell(
                click,
                List.of(VOICE_OF_NEVIT),
                PRICE_OF_THE_VOICE,
                VOICE_AGAIN_AT,
                message -> message.item(VOICE_OF_NEVIT));
    }

    private void sellAnHourglass(Click click) {
        final Hourglass hourglass = hourglassFor(click.player());
        final List<Integer> kind = IntStream.range(0, HOURGLASSES_OF_A_KIND)
                .mapToObj(number -> hourglass.firstItem() + number)
                .toList();
        sell(click, kind, hourglass.price(), hourglass.againAt(), message -> message.text("Nevit's Hourglass"));
    }

    private void sell(
            Click click,
            List<Integer> oneOf,
            int price,
            CharacterValue againAt,
            UnaryOperator<MessageShownBuilder> named) {
        final Player player = click.player();
        if (items.count(player, Inventory.ADENA_ID) < price) {
            click.open("32783-adena.htm");
            return;
        }
        final Duration left = Duration.ofMillis(againAt.of(player) - ClockBridge.wallMillis());
        if (!left.isNegative()) {
            player.tell(named.apply(MessageShown.builder(
                            MessageKey.S1_WILL_BE_AVAILABLE_FOR_RE_USE_AFTER_S2_HOUR_S_S3_MINUTE_S))
                    .number((int) left.toHours())
                    .number(left.toMinutesPart())
                    .build());
        } else if (items.exchangeForOneOf(
                        player,
                        List.of(Items.adena(price)),
                        oneOf,
                        () -> OptionalInt.of(oneOf.get(ClockBridge.random().nextInt(oneOf.size()))))
                .outcome()
                .isDone()) {
            againAt.set(player, ClockBridge.wallMillis() + UNTIL_THE_NEXT.toMillis());
        }
    }
}
