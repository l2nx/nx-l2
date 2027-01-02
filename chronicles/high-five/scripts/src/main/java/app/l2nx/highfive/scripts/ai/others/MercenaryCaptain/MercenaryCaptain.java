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
package app.l2nx.highfive.scripts.ai.others.MercenaryCaptain;

import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import app.l2nx.highfive.territory.TerritoryWars;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * Nine captains, one for each territory, who sell to the mercenaries of its war.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class MercenaryCaptain implements Script {
    /** From Gludio to Schuttgart, in the order of the castles; so are their badges. */
    private static final int[] CAPTAINS = IntStream.rangeClosed(36481, 36489).toArray();

    private static final int FIRST_BADGE = 13757;

    /** By the number in the link: of the Wind, of the Star, of the Twilight. */
    private static final List<Integer> STRIDERS = List.of(4422, 4423, 4424);

    private static final int GUARDIAN_STRIDER = 14819;

    private static final int ELITE_CERTIFICATE = 13767;
    private static final int TOP_ELITE_CERTIFICATE = 13768;
    /** With the number of the castle added. */
    private static final int ELITE_GOODS = 676;

    private static final int TOP_ELITE_GOODS = 685;

    private static final int MIN_LEVEL = 40;
    private static final int MIN_CLASS_LEVEL = 2;

    private static final Duration BETWEEN_CALLS = Duration.ofHours(1);

    private final TerritoryWarSettings settings;
    private final TerritoryWars wars;
    private final Items items;
    private final Multisells multisells;
    private final Speech speech;
    private final Spawns spawns;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        final NpcHooks captains = on.npc(CAPTAINS)
                .firstTalk(this::greet)
                .spawn(this::callFromNowOn)
                .pages("36481-02.html")
                .link("36481-03.html", this::tellThePrices)
                .link("territory", MercenaryCaptain::showTheWar)
                .link(
                        "strider 3",
                        click -> sell(click, GUARDIAN_STRIDER, settings.badges().guardianStrider()))
                .link("elite", click -> openGoods(click, ELITE_CERTIFICATE, ELITE_GOODS))
                .link("top-elite", click -> openGoods(click, TOP_ELITE_CERTIFICATE, TOP_ELITE_GOODS));
        for (int number = 0; number < STRIDERS.size(); number++) {
            final int strider = STRIDERS.get(number);
            captains.link(
                    "strider " + number,
                    click -> sell(click, strider, settings.badges().strider()));
        }
        on.whenLoaded(this::findCaptains);
    }

    /** The war brings them before any script reacts. */
    private void findCaptains() {
        for (int captain : CAPTAINS) {
            spawns.findAll(captain).forEach(this::callFromNowOn);
        }
    }

    private void callFromNowOn(Npc captain) {
        timers.with(captain).every(BETWEEN_CALLS, () -> call(captain));
    }

    private void call(Npc captain) {
        if (wars.isOn()) {
            speech.shout(captain, NpcStringId.CHARGE_CHARGE_CHARGE);
        } else if (ClockBridge.random().nextInt(2) == 0) {
            speech.shout(
                    captain,
                    NpcStringId
                            .COURAGE_AMBITION_PASSION_MERCENARIES_WHO_WANT_TO_REALIZE_THEIR_DREAM_OF_FIGHTING_IN_THE_TERRITORY_WAR_COME_TO_ME_FORTUNE_AND_GLORY_ARE_WAITING_FOR_YOU);
        } else {
            speech.shout(
                    captain,
                    NpcStringId
                            .DO_YOU_WISH_TO_FIGHT_ARE_YOU_AFRAID_NO_MATTER_HOW_HARD_YOU_TRY_YOU_HAVE_NOWHERE_TO_RUN_BUT_IF_YOU_FACE_IT_HEAD_ON_OUR_MERCENARY_TROOP_WILL_HELP_YOU_OUT);
        }
    }

    private void greet(Talk talk) {
        final Player player = talk.player();
        final Npc captain = talk.npc();
        final boolean atWar = captain.getCastle().getSiege().isInProgress() || wars.isOn();
        if ((player.getLevel() < MIN_LEVEL) || (player.getPlayerClass().level() < MIN_CLASS_LEVEL)) {
            talk.open("36481-08.html");
        } else if (captain.isMyLord(player)) {
            talk.open(atWar ? "36481-05.html" : "36481-04.html");
        } else {
            talk.open(atWar ? "36481-06.html" : captain.getId() + "-01.html");
        }
    }

    private void tellThePrices(Click click) {
        click.open(
                "36481-03.html",
                Map.of(
                        "strider", String.valueOf(settings.badges().strider()),
                        "gstrider", String.valueOf(settings.badges().guardianStrider())));
    }

    private static void showTheWar(Click click) {
        NpcServices.open(click.player(), NpcService.TERRITORY_WAR_REGISTRATION, click.npc());
        click.player().tell(TerritoryWarShown.of(click.npc().getCastle().getResidenceId(), click.player()));
    }

    private void sell(Click click, int strider, int price) {
        final int badge = FIRST_BADGE + click.npc().getId() - CAPTAINS[0];
        final List<ItemHolder> cost = price == 0 ? List.of() : List.of(item(badge, price));
        switch (items.exchange(click.player(), cost, List.of(item(strider, 1)))) {
            case DONE -> click.open("36481-09.html");
            case NOT_ENOUGH -> click.open("36481-07.html");
            case REFUSED -> {
                // The player has read why.
            }
        }
    }

    private void openGoods(Click click, int certificate, int goods) {
        if (items.has(click.player(), certificate)) {
            multisells.open(
                    click.npc(), click.player(), goods + click.npc().getCastle().getResidenceId());
        } else {
            click.open("36481-10.html");
        }
    }
}
