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
package app.l2nx.highfive.scripts.custom.events.CaptureTheFlag;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.ZoneVisit;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.custom.events.ArenaEvents;
import app.l2nx.highfive.scripts.custom.events.ArenaGame;
import app.l2nx.highfive.scripts.custom.events.ArenaMatch;
import app.l2nx.highfive.scripts.custom.events.ArenaRules;
import app.l2nx.highfive.scripts.custom.events.FlagInHand;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Two teams in the Coliseum, each with its flag in front of the base. Whoever brings the flag of the enemy to their own scores. The
 * headquarters stands there exactly while its flag is at home, and who carries a flag carries that of the other side.
 * @author BraveHeart
 * @inspired by Mobius Team vs Team
 */
@RequiredArgsConstructor
public final class CtF implements Script, ArenaGame {
    private static final int REACH = 70;
    private static final int GESTURE_AT_THE_HEADQUARTERS = 1034;

    private final ArenaEvents arena;

    @RequiredArgsConstructor
    private enum Camp {
        BLUE(Team.BLUE, "Blue", 82016, new Location(148487, 46703, -3414, 297), 13531, 200141),
        RED(Team.RED, "Red", 82017, new Location(150452, 46714, -3414, 34490), 13534, 200142);

        private final Team side;
        private final String title;
        private final int headquarters;
        private final Location place;
        private final int flag;
        private final int base;

        private static Camp of(Team side) {
            return side == Team.BLUE ? BLUE : RED;
        }

        private Camp enemy() {
            return this == BLUE ? RED : BLUE;
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final ArenaRules rules = ArenaRules.builder()
                .manager(70012)
                .reflection(3050)
                .name(ScriptText.NAME_OF_CTF)
                .beginning(ScriptText.CTF_STARTED)
                .signUp(Duration.ofMinutes(10))
                .gathering(Duration.ofMinutes(1))
                .fight(Duration.ofMinutes(20))
                .lowestLevel(76)
                .prize(100_000)
                .places(Map.of(
                        Team.BLUE, ArenaRules.somewhereIn(on, 200143), Team.RED, ArenaRules.somewhereIn(on, 200144)))
                .lineInTheBaseOfTheEnemy(Duration.ofSeconds(7))
                .build();
        if (arena.define(on, rules, this)) {
            on.npc(Camp.BLUE.headquarters, Camp.RED.headquarters).firstTalk(this::clicked);
            on.zone(Camp.BLUE.base, Camp.RED.base).enter(this::entersABase);
        }
    }

    @Override
    public void begun(ArenaMatch match) {
        for (Camp camp : Camp.values()) {
            match.spawn(camp.headquarters, camp.place);
        }
    }

    private void clicked(Talk talk) {
        final Player player = talk.player();
        final ArenaMatch match = arena.matchOf(player);
        if (match == null) {
            return;
        }
        final Camp own = Camp.of(match.sideOf(player));
        final boolean atTheOwnOne = talk.npc().getId() == own.headquarters;
        if (atTheOwnOne && !FlagInHand.isIn(player)) {
            open(talk, "flag_friendly.html", own);
        } else if ((int) player.calculateDistance2D(talk.npc()) > REACH) {
            final String name = talk.npc().getName();
            player.tell(ServerTextShown.builder(ScriptText.NPC_REQUEST_REFUSED)
                    .text(name)
                    .build());
            player.tell(
                    ServerTextShown.builder(ScriptText.NPC_TOO_FAR).text(name).build());
        } else if (atTheOwnOne) {
            scoreWithTheFlag(match, player, talk.npc());
        } else {
            takeTheFlag(match, talk);
        }
    }

    private static void open(Talk talk, String page, Camp own) {
        talk.open(
                page,
                Map.of(
                        "team", own.title,
                        "enemyteam", own.enemy().title,
                        "player", talk.player().getName()));
    }

    private void takeTheFlag(ArenaMatch match, Talk talk) {
        final Player player = talk.player();
        final Camp own = Camp.of(match.sideOf(player));
        if (!FlagInHand.take(player, own.enemy().flag)) {
            player.tell(ScriptText.CTF_HANDS_NOT_FREE);
            return;
        }
        match.despawn(own.enemy().headquarters);
        open(talk, "flag_enemy.html", own);
        match.tell(aboutAFlag(ScriptText.FLAG_TAKEN, 7, player, own.enemy()));
    }

    private void scoreWithTheFlag(ArenaMatch match, Player player, Npc headquarters) {
        final Camp own = Camp.of(match.sideOf(player));
        Replication.emit(player, SkillAnimationPlayed.of(player, headquarters, GESTURE_AT_THE_HEADQUARTERS, 1, 1));
        sendTheFlagHome(match, player);
        match.tell(aboutAFlag(ScriptText.FLAG_CAPTURED, 5, player, own.enemy()));
        match.addPoint(own.side);
    }

    private static ScreenTextShown aboutAFlag(ScriptText line, int seconds, Player player, Camp camp) {
        return ScreenTextShown.builder(line, Duration.ofSeconds(seconds))
                .text(player.getName())
                .text(camp.title)
                .build();
    }

    private static void sendTheFlagHome(ArenaMatch match, Player carrier) {
        FlagInHand.giveBack(carrier);
        final Camp home = Camp.of(match.sideOf(carrier)).enemy();
        match.spawn(home.headquarters, home.place);
    }

    private void entersABase(ZoneVisit visit) {
        final Player player = switch (visit.creature()) {
            case Player self -> self;
            case Summon summon -> summon.getOwner();
            default -> null;
        };
        if ((player == null) || !FlagInHand.isIn(player)) {
            return;
        }
        final ArenaMatch match = arena.matchOf(player);
        final Camp enemy = Camp.of(match.sideOf(player)).enemy();
        if (visit.zoneId() == enemy.base) {
            sendTheFlagHome(match, player);
            match.after(
                    Duration.ofSeconds(1),
                    () -> match.tell(
                            enemy.side,
                            ArenaMatch.onScreen(ScriptText.CTF_ENEMY_BRINGS_FLAG, 4)
                                    .build()));
            match.after(
                    Duration.ofSeconds(4),
                    () -> match.tell(
                            enemy.side,
                            ArenaMatch.onScreen(ScriptText.CTF_FLAG_BACK, 3).build()));
        }
    }

    @Override
    public void died(ArenaMatch match, Player dead, Player killer) {
        final Camp own = Camp.of(match.sideOf(dead));
        if ((killer != null) && (own == Camp.BLUE) && (match.sideOf(killer) == Team.RED)) {
            match.tell(
                    Team.RED,
                    ServerLineShown.saying(ChatType.WHISPER, killer.getName(), ScriptText.CTF_KILL_REPORT)
                            .player(dead.getName())
                            .build());
        }
        if (!FlagInHand.isIn(dead)) {
            return;
        }
        sendTheFlagHome(match, dead);
        if (killer == null) {
            match.tell(
                    own.enemy().side,
                    ArenaMatch.onScreen(ScriptText.CTF_FLAG_BACK, 7).build());
        } else {
            match.tell(ArenaMatch.onScreen(ScriptText.CTF_CARRIER_KILLED, 7)
                    .player(killer.getName())
                    .player(dead.getName())
                    .build());
        }
    }

    @Override
    public void leaving(ArenaMatch match, Player player, boolean idle) {
        if (!FlagInHand.isIn(player)) {
            return;
        }
        sendTheFlagHome(match, player);
        if (!idle) {
            match.tell(ArenaMatch.onScreen(ScriptText.CTF_CARRIER_LEFT, 7)
                    .player(player.getName())
                    .build());
        }
    }

    @Override
    public void over(ArenaMatch match) {
        match.players().forEach(FlagInHand::giveBack);
        match.despawn(Camp.BLUE.headquarters, Camp.RED.headquarters);
    }
}
