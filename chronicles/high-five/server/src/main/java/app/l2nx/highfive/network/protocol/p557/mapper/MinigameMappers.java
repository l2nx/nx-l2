/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.minigame.view.BlockCheckerShown;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Closed;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Ended;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Left;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.Points;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.PointsOfPlayer;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.ReadyAsked;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.StartsIn;
import app.l2nx.highfive.minigame.view.BlockCheckerShown.TeamChanged;
import app.l2nx.highfive.minigame.view.ColiseumKillsShown;
import app.l2nx.highfive.minigame.view.ColiseumRecordShown;
import app.l2nx.highfive.minigame.view.ColiseumRecordShown.Side;
import app.l2nx.highfive.minigame.view.EventRankingShown;
import app.l2nx.highfive.minigame.view.MatchLeft;
import app.l2nx.highfive.minigame.view.MatchPointsShown;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.minigame.view.MonsterRaceShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SExBlockUpsetList;
import app.l2nx.protocol.game.p557.wire.SExBlockUpsetList.Numbers;
import app.l2nx.protocol.game.p557.wire.SExBlockUpsetState;
import app.l2nx.protocol.game.p557.wire.SExBrLoadEventTopRankersAck;
import app.l2nx.protocol.game.p557.wire.SExPvpmatchCcMyRecord;
import app.l2nx.protocol.game.p557.wire.SExPvpmatchCcRecord;
import app.l2nx.protocol.game.p557.wire.SExPvpmatchCcRetire;
import app.l2nx.protocol.game.p557.wire.SExPvpmatchRecord;
import app.l2nx.protocol.game.p557.wire.SExPvpmatchUserDie;
import app.l2nx.protocol.game.p557.wire.SMonraceInfo;
import app.l2nx.protocol.game.p557.wire.WirePacket;
import java.util.List;
import org.springframework.stereotype.Component;

/** Fields as in {@code p267}; no real client confirms these packets. */
@Component
final class MinigameMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(EventRankingShown.class, event -> new SExBrLoadEventTopRankersAck(event.eventId(), event.day())),
                shared(BlockCheckerShown.Teams.class, MinigameMappers::blockChecker),
                shared(BlockCheckerShown.Joined.class, MinigameMappers::blockChecker),
                shared(BlockCheckerShown.Left.class, MinigameMappers::blockChecker),
                shared(BlockCheckerShown.StartsIn.class, MinigameMappers::blockChecker),
                shared(BlockCheckerShown.ReadyAsked.class, MinigameMappers::blockChecker),
                shared(BlockCheckerShown.TeamChanged.class, MinigameMappers::blockChecker),
                shared(BlockCheckerShown.Closed.class, MinigameMappers::blockChecker),
                shared(BlockCheckerShown.PointsOfPlayer.class, MinigameMappers::blockChecker),
                shared(BlockCheckerShown.Ended.class, MinigameMappers::blockChecker),
                shared(BlockCheckerShown.Points.class, MinigameMappers::blockChecker),
                shared(
                        MatchScoresShown.class,
                        event -> new SExPvpmatchCcRecord(
                                event.phase().ordinal(),
                                event.scores().stream()
                                        .map(score -> new SExPvpmatchCcRecord.Score(score.name(), score.points()))
                                        .toList())),
                shared(MatchPointsShown.class, event -> new SExPvpmatchCcMyRecord(event.points())),
                shared(MatchLeft.class, _ -> new SExPvpmatchCcRetire()),
                shared(
                        ColiseumRecordShown.class,
                        event -> new SExPvpmatchRecord(
                                event.phase().ordinal(), event.winner(), side(event.blue()), side(event.red()))),
                shared(ColiseumKillsShown.class, event -> new SExPvpmatchUserDie(event.blue(), event.red())),
                shared(MonsterRaceShown.class, MinigameMappers::race));
    }

    private static WirePacket blockChecker(BlockCheckerShown event) {
        return switch (event) {
            case BlockCheckerShown.Teams teams ->
                new SExBlockUpsetList(
                        new SExBlockUpsetList.Teams(teams.arena() - 1, members(teams.blue()), members(teams.red())));
            case BlockCheckerShown.Joined joined ->
                new SExBlockUpsetList(new SExBlockUpsetList.Joined(joined.red(), member(joined.member())));
            case Left left -> list(2, -1, left.red() ? 1 : 0, left.handle());
            case StartsIn starts -> list(3, starts.seconds());
            case ReadyAsked _ -> list(4);
            case TeamChanged changed -> list(5, changed.handle(), changed.fromRed() ? 1 : 0, changed.fromRed() ? 0 : 1);
            case Closed _ -> list(-1);
            case PointsOfPlayer own ->
                state(
                        0,
                        own.points().secondsLeft(),
                        own.points().blue(),
                        own.points().red(),
                        own.ofRed() ? 1 : 0,
                        own.handle(),
                        own.own());
            case Ended ended -> state(1, ended.redWon() ? 1 : 0);
            case Points points -> state(2, points.secondsLeft(), points.blue(), points.red());
        };
    }

    private static SExBlockUpsetList list(Integer... numbers) {
        return new SExBlockUpsetList(new Numbers(List.of(numbers)));
    }

    private static SExBlockUpsetState state(Integer... numbers) {
        return new SExBlockUpsetState(List.of(numbers));
    }

    private static List<SExBlockUpsetList.Member> members(List<BlockCheckerShown.Member> team) {
        return team.stream().map(MinigameMappers::member).toList();
    }

    private static SExBlockUpsetList.Member member(BlockCheckerShown.Member member) {
        return new SExBlockUpsetList.Member(member.handle(), member.name());
    }

    private static SExPvpmatchRecord.Side side(Side side) {
        return new SExPvpmatchRecord.Side(
                side.kills(),
                side.fighters().stream()
                        .map(fighter ->
                                new SExPvpmatchRecord.Fighter(fighter.name(), fighter.kills(), fighter.deaths()))
                        .toList());
    }

    private static SMonraceInfo race(MonsterRaceShown event) {
        final List<SMonraceInfo.Runner> runners = event.runners().stream()
                .map(runner -> SMonraceInfo.Runner.builder()
                        .objectId(runner.handle())
                        .npcTemplateId(runner.npcTemplateId())
                        .startX(MonsterRaceShown.START_X)
                        .endX(MonsterRaceShown.END_X)
                        .y(runner.lane())
                        .z(MonsterRaceShown.Z)
                        .height(runner.height())
                        .radius(runner.radius())
                        .speeds(runner.speeds())
                        .build())
                .toList();
        return switch (event.phase()) {
            case PREPARED -> new SMonraceInfo(-1, 0, runners);
            case STARTED -> new SMonraceInfo(0, 15_322, runners);
            case OVER -> new SMonraceInfo(13_765, -1, runners);
        };
    }
}
