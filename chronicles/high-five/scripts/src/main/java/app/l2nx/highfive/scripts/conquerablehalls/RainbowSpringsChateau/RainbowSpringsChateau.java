/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.conquerablehalls.RainbowSpringsChateau;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSiegeKind;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.mechanics.siege.clanhalls.OwnerInSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.conquerablehalls.RainbowArenas;
import app.l2nx.highfive.scripts.conquerablehalls.RainbowGames;
import app.l2nx.highfive.scripts.conquerablehalls.RainbowRegistrations;
import app.l2nx.highfive.scripts.conquerablehalls.RainbowWord;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.HashMap;
import java.util.Map;
import org.apache.commons.lang3.time.DateFormatUtils;

/**
 * The siege of Rainbow Springs is a contest: clans pay War Decrees for one of four arenas, and the first to break the gourd in
 * its arena has the hall.
 *
 * @author LordWinter
 */
public final class RainbowSpringsChateau implements Script {
    private static final int MESSENGER = 35604;
    private static final int COORDINATOR = 35603;
    private static final int[] YETIS = {35596, 35597, 35598, 35599};
    private static final int[] GOURDS = {35588, 35589, 35590, 35591};
    private static final int CHEST = 35593;
    private static final int WAR_DECREE = 8034;
    private static final int LEAST_MEMBERS = 5;

    /** After a restart the way into the arenas is open again for a while; ten minutes more are left for the games. */
    private static final HallSiegeKind KIND = HallSiegeKind.builder()
            .owner(OwnerInSiege.KEEPS_THE_HALL)
            .leastClans(2)
            .leastTimeToGoOn(ClanHallSiege.TIME_TO_GET_READY.plusMinutes(10))
            .readyAfterRestart(ClanHallSiege.TIME_TO_GET_READY)
            .gatesCanBeAttacked(true)
            .contest(true)
            .build();

    private final Items items;
    private final SiegableHall hall;
    private final RainbowArenas arenas;
    private final RainbowRegistrations registrations;
    private final ClanHallSiege<RainbowGames> siege;

    RainbowSpringsChateau(HallSieges sieges, Spawns spawns, Speech speech, Timers timers, Items items) {
        this.items = items;
        hall = sieges.hall(ClanHallSiege.RAINBOW_SPRINGS);
        arenas = new RainbowArenas(hall, timers);
        registrations = new RainbowRegistrations(hall, arenas);
        siege = sieges.of(ClanHallSiege.RAINBOW_SPRINGS, KIND, registrations, () -> newGames(spawns, speech, timers));
    }

    private RainbowGames newGames(Spawns spawns, Speech speech, Timers timers) {
        return new RainbowGames(siege, registrations, arenas, spawns, speech, timers.with(Lives.begin()));
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MESSENGER)
                .firstTalk(this::welcome)
                .link("Register", this::register)
                .link("Cancel", this::cancel)
                .link("Unregister", this::takeBack)
                .pages("35604-02.htm", "35604-03.htm", "35604-04.htm", "35604-15.htm", "35604-17.htm");
        on.npc(COORDINATOR)
                .firstTalk(talk -> talk.open(hall.isWaitingBattle() ? "35603-01.htm" : "35603-00.htm"))
                .link("GoToArena", this::enterArena);
        on.npc(YETIS)
                .firstTalk(talk -> talk.open(pageOfTheYeti(talk)))
                .link("getItem", this::bringTheWord)
                .link("seeItem", this::tellTheWord)
                .pages("35596-03.htm")
                .skillSeen(drink -> siege.battle().ifPresent(games -> games.poured(drink)));
        on.npc(GOURDS).kill(kill -> siege.battle().ifPresent(games -> games.broken(kill)));
        on.npc(CHEST).kill(kill -> siege.battle().ifPresent(games -> games.opened(kill)));
        on.whenLoaded(siege::load);
    }

    private void welcome(Talk talk) {
        final Map<String, String> values = new HashMap<>();
        values.put("nextSiege", DateFormatUtils.format(siege.getSiegeDate().getTime(), "HH:mm dd.MM.yyyy"));
        final Clan owner = registrations.owner();
        if (owner != null) {
            values.put("owner", owner.getName());
        }
        talk.open(owner == null ? "35604-00.htm" : "35604-01.htm", values);
    }

    private void register(Click click) {
        final Player player = click.player();
        final Clan clan = player.getClan();
        if (!player.isClanLeader()) {
            click.open("35604-07.htm");
        } else if (clan.getDissolvingExpiryTime() > 0) {
            player.tell(
                    MessageKey
                            .YOUR_CLAN_MAY_NOT_REGISTER_TO_PARTICIPATE_IN_A_SIEGE_WHILE_UNDER_A_GRACE_PERIOD_OF_THE_CLAN_S_DISSOLUTION);
        } else if ((clan.getCastleId() > 0) || (clan.getFortId() > 0) || (clan.getHideoutId() > 0)) {
            click.open("35604-09.htm");
        } else if (!hall.isRegistering()) {
            click.open("35604-11.htm");
        } else if (siege.checkIsAttacker(clan)) {
            click.open("35604-10.htm");
        } else if (siege.getAttackerCount() >= YETIS.length) {
            click.open("35604-18.htm");
        } else if ((clan.getLevel() < GameSettings.CLAN_HALL_SIEGE.get().minClanLevel())
                || (clan.getMembersCount() < LEAST_MEMBERS)) {
            click.open("35604-08.htm");
        } else {
            click.open(siege.joinFor(clan, () -> payAllDecrees(player, clan)) ? "35604-06.htm" : "35604-05.htm");
        }
    }

    private boolean payAllDecrees(Player leader, Clan clan) {
        final long count = items.count(leader, WAR_DECREE);
        if ((count == 0) || !Items.charge(ItemProcessType.DESTROY, leader, WAR_DECREE, count, leader)) {
            return false;
        }
        registrations.paid(clan, count);
        return true;
    }

    private void cancel(Click click) {
        final Player player = click.player();
        if (!player.isClanLeader()) {
            click.open("35604-07.htm");
        } else if (!siege.checkIsAttacker(player.getClan())) {
            click.open("35604-12.htm");
        } else if (!hall.isRegistering()) {
            click.open("35604-13.htm");
        } else {
            withdraw(click);
        }
    }

    private void takeBack(Click click) {
        final Player player = click.player();
        if (!player.isClanLeader()) {
            click.open("35604-07.htm");
        } else if (hall.isRegistering() && siege.checkIsAttacker(player.getClan())) {
            withdraw(click);
        } else {
            click.open("35604-16.htm");
        }
    }

    private void withdraw(Click click) {
        final Player leader = click.player();
        final Clan clan = leader.getClan();
        siege.withdraw(clan, () -> {
            final long refund = registrations.refundOf(clan);
            if (refund > 0) {
                Items.grant(ItemProcessType.REFUND, leader, WAR_DECREE, refund, click.npc());
            }
        });
        click.open("35604-14.htm");
    }

    private void enterArena(Click click) {
        final Player player = click.player();
        final String refusal = refusalOf(player);
        if (refusal == null) {
            arenas.enter(player.getParty(), registrations.arenaOf(player.getClan()));
        } else {
            click.open(refusal);
        }
    }

    /** @return the page that says why not, {@code null} for a party that may enter */
    private String refusalOf(Player player) {
        final Clan clan = player.getClan();
        final Party party = player.getParty();
        if (!hall.isWaitingBattle()) {
            return "35603-00.htm";
        }
        if (clan == null) {
            return "35603-07.htm";
        }
        if (!player.isClanLeader()) {
            return "35603-02.htm";
        }
        if (party == null) {
            return "35603-03.htm";
        }
        if (party.getLeaderObjectId() != player.getObjectId()) {
            return "35603-04.htm";
        }
        if (!RainbowArenas.isOfOneClan(party, clan)) {
            return "35603-05.htm";
        }
        if (party.getMemberCount() < LEAST_MEMBERS) {
            return "35603-06.htm";
        }
        // The owner of this hall plays for it like the others.
        if ((clan.getCastleId() > 0) || (clan.getFortId() > 0) || siege.ownsAnotherHall(clan)) {
            return "35603-08.htm";
        }
        if (clan.getLevel() < GameSettings.CLAN_HALL_SIEGE.get().minClanLevel()) {
            return "35603-09.htm";
        }
        return registrations.arenaOf(clan) < 0 ? "35603-10.htm" : null;
    }

    private String pageOfTheYeti(Talk talk) {
        if (!isTheYetiOf(talk.player(), talk.npc().getId())) {
            return "35596-06.htm";
        }
        return talk.player().isClanLeader() ? "35596-01.htm" : "35596-00.htm";
    }

    private boolean isTheYetiOf(Player player, int yeti) {
        final int arena = registrations.arenaOf(player.getClan());
        return (arena >= 0) && (YETIS[arena] == yeti);
    }

    private void bringTheWord(Click click) {
        final Player player = click.player();
        if (!isTheYetiOf(player, click.npc().getId()) || !player.isClanLeader()) {
            return;
        }
        siege.battle()
                .flatMap(RainbowGames::word)
                .ifPresent(word -> click.open(exchange(player, word) ? "35596-04.htm" : "35596-02.htm"));
    }

    private boolean exchange(Player leader, RainbowWord word) {
        final boolean complete = Items.chargeAll(ItemProcessType.DESTROY, leader, word.letters(), leader);
        if (complete) {
            items.give(leader, word.drink(), 1);
        }
        return complete;
    }

    private void tellTheWord(Click click) {
        final String word = siege.battle()
                .flatMap(RainbowGames::word)
                .map(RainbowWord::name)
                .orElse(NpcStringId.UNDECIDED.getText());
        click.open("35596-05.htm", Map.of("word", word));
    }
}
