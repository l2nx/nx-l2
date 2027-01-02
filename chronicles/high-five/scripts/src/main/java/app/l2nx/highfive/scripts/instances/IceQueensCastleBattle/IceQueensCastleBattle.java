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
package app.l2nx.highfive.scripts.instances.IceQueensCastleBattle;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.TimerShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.FreyaHallShown;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.instances.IceQueensCastleBattle.Run.Mode;
import app.l2nx.highfive.scripts.instances.IceQueensCastleBattle.Run.Stage;
import app.l2nx.highfive.scripts.quests.Q10286_ReunionWithSirra.Q10286_ReunionWithSirra;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A command channel fights the Ice Queen Freya in three acts: on her throne, her knights and their captain, and she herself.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class IceQueensCastleBattle implements Script {
    private static final int JINIA_BEFORE_THE_CASTLE = 32781;
    private static final int SIRRA = 32762;
    private static final int FREYA_ON_THE_THRONE = 29177;
    private static final int FREYA_AT_HER_SPELL = 29178;

    private static final int LEAST_PLAYERS = 10;
    private static final int MOST_PLAYERS = 27;
    private static final int KNIGHTS_BEFORE_GLAKIAS = 10;
    private static final double END_OF_THE_FIRST_ACT = 0.02;
    private static final double CALL_FOR_HELP = 0.2;

    private static final SkillHolder STRONG_BLIZZARD = new SkillHolder(6697, 1);
    private static final SkillHolder RAGE_OF_ICE = new SkillHolder(6285, 1);
    private static final SkillHolder FREYAS_BLESS = new SkillHolder(6284, 1);

    private static final int DOOR = 23140101;
    /** They show the cold in the destroyed hall. */
    private static final int[] EMITTERS = {23140202, 23140204, 23140206, 23140208, 23140212, 23140214, 23140216};

    private static final List<Location> ENTRANCES = List.of(
            new Location(114185, -112435, -11210),
            new Location(114183, -112280, -11210),
            new Location(114024, -112435, -11210),
            new Location(114024, -112278, -11210),
            new Location(113865, -112435, -11210),
            new Location(113865, -112276, -11210));
    private static final Location IN_THE_HALL = new Location(114694, -113700, -11200);
    private static final Location THRONE = new Location(114720, -117085, -11088, 15956);
    private static final Location PLACE_OF_HER_SPELL = new Location(114723, -117502, -10672, 15956);
    private static final Location MIDDLE = new Location(114730, -114805, -11200);
    private static final Location PLACE_OF_GLAKIAS = new Location(114707, -114799, -11199, 15956);
    private static final Location PLACE_OF_HER_BODY = new Location(114767, -114795, -11200);

    /** Who comes when Freya has lost most of her health. */
    private record Helper(int npcId, Location place, SkillHolder strike, SkillHolder blessing) {}

    private static final Helper JINIA = new Helper(
            18850, new Location(114751, -114781, -11205), new SkillHolder(6641, 1), new SkillHolder(6288, 1));
    private static final Helper KEGOR = new Helper(
            18851, new Location(114659, -114796, -11205), new SkillHolder(6643, 1), new SkillHolder(6289, 1));
    private static final int NEAR_HER = 100;

    private static final Duration UNTIL_THE_DOOR_CLOSES = Duration.ofMinutes(1);
    private static final Duration FILM_OF_THE_THRONE = Duration.ofMillis(53_500);
    private static final Duration UNTIL_THE_MONSTERS_OF_THE_THRONE = Duration.ofSeconds(2);
    private static final Duration UNTIL_THE_FIRST_BLIZZARD = Duration.ofSeconds(50);
    private static final Duration UNTIL_THE_MANA_IS_GONE = Duration.ofSeconds(7);
    private static final Duration FILM_OF_HER_FLIGHT = Duration.ofMillis(23_100);
    private static final Duration BETWEEN_TWO_ACTS = Duration.ofMinutes(1);
    private static final Duration TIME_FOR_GLAKIAS = Duration.ofMinutes(6);
    private static final Duration FILM_OF_GLAKIAS = Duration.ofSeconds(7);
    private static final Duration UNTIL_THE_CLOCK_IS_BACK = Duration.ofSeconds(3);
    private static final Duration FILM_OF_THE_DEFEAT = Duration.ofSeconds(22);
    private static final Duration FILM_OF_THE_DESTROYED_HALL = Duration.ofMillis(21_500);
    private static final Duration UNTIL_SHE_LEAVES_THE_THRONE = Duration.ofSeconds(10);
    private static final Duration BETWEEN_TWO_BLESSINGS = Duration.ofSeconds(15);
    private static final Duration BETWEEN_TWO_LOOKS = Duration.ofSeconds(1);
    private static final Duration FILM_OF_THE_HELPERS = Duration.ofSeconds(27);
    private static final Duration BETWEEN_TWO_TRIES = Duration.ofSeconds(5);
    private static final Duration AFTER_A_STRIKE = Duration.ofSeconds(20);
    private static final Duration UNTIL_THE_FIRST_SUPPORT = Duration.ofSeconds(1);
    private static final Duration BETWEEN_TWO_SUPPORTS = Duration.ofSeconds(25);
    private static final Duration UNTIL_THE_NEWS_OF_HER_DEATH = Duration.ofMillis(2_500);
    private static final Duration FILM_OF_HER_DEATH = Duration.ofSeconds(16);
    private static final Duration TIME_FOR_KEGOR = Duration.ofMinutes(5);
    private static final Duration LAST_FILM = Duration.ofMillis(58_500);

    // Steps of Q10286
    private static final int GO_TO_THE_CASTLE = 5;
    private static final int PUNISH_FREYA = 6;
    private static final int CYCLE_OF_TRAGEDY = 7;

    private final CastleRuns runs;
    private final IceHall hall;
    private final FreyaSkills skills;
    private final Glakias glakias;
    private final Quests quests;
    private final Parties parties;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Scenes scenes;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(JINIA_BEFORE_THE_CASTLE)
                .link("enterEasy", click -> enter(click.player(), Mode.EASY))
                .link("enterHardcore", click -> enter(click.player(), Mode.HARD));
        on.npc(SIRRA).firstTalk(talk -> talk.open(pageOf(talk.npc())));
        runs.npc(on, SIRRA).link("openDoor", this::openTheDoor).link("portInside", this::leadInside);

        hall.register(on);
        glakias.register(on);
        runs.npc(on, FREYA_ON_THE_THRONE).attack(this::strikeTheThrone);
        runs.npc(on, Mode.EASY.knight, Mode.HARD.knight).kill(this::countTheKnight);
        runs.npc(on, Mode.EASY.glakias, Mode.HARD.glakias).kill(kill -> endTheSecondAct(kill.npc()));
        runs.npc(on, Mode.EASY.freya, Mode.HARD.freya)
                .attack(this::strikeHerself)
                .died(this::died);
        runs.npc(on, Mode.HARD.freya).castFinished(cast -> bless(cast.npc()));
        runs.npc(on, JINIA.npcId()).firstTalk(_ -> {});
        runs.npc(on, KEGOR.npcId())
                .firstTalk(this::askKegor)
                .pages("18851-01.html")
                .link("killFreya", this::sayFarewell);
    }

    private void enter(Player leader, Mode mode) {
        runs.enter(
                mode,
                leader,
                parties.raidOf(leader),
                run -> run.stage == Stage.HERSELF
                        ? IN_THE_HALL
                        : ENTRANCES.get(ClockBridge.random().nextInt(ENTRANCES.size())),
                this::mayBegin);
    }

    private boolean mayBegin(Player leader) {
        final MessageKey refusal = leader.isGM() ? null : refusalOf(leader);
        if (refusal != null) {
            leader.tell(refusal);
        }
        return refusal == null;
    }

    /** @return {@code null} when the leader may begin */
    private MessageKey refusalOf(Player leader) {
        if (leader.getParty() == null) {
            return MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER;
        }
        if (!leader.getParty().isInCommandChannel()) {
            return MessageKey.YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL;
        }
        if (!parties.leadsRaid(leader)) {
            return MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER;
        }
        final int players = parties.raidOf(leader).size();
        return (players < LEAST_PLAYERS) || (players > MOST_PLAYERS)
                ? MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT
                : null;
    }

    private String pageOf(Npc sirra) {
        if (!runs.isInside(sirra)) {
            return "32762.html";
        }
        final Run run = runs.of(sirra);
        if (run.mode == Mode.EASY) {
            return run.stage == Stage.ENTRANCE ? "32762-easy.html" : "32762-easyfight.html";
        }
        return run.stage == Stage.ENTRANCE ? "32762-hard.html" : "32762-hardfight.html";
    }

    private void leadInside(Click click) {
        final int reflection = click.npc().getInstanceId();
        movements.teleportNear(
                click.player(),
                new Location(
                        IN_THE_HALL.getX(),
                        IN_THE_HALL.getY(),
                        IN_THE_HALL.getZ(),
                        IN_THE_HALL.getHeading(),
                        reflection));
    }

    private void openTheDoor(Click click) {
        final Npc sirra = click.npc();
        final Run run = runs.of(sirra);
        if (run.hasOpenedTheDoor) {
            return;
        }
        run.hasOpenedTheDoor = true;
        runs.openDoor(sirra, DOOR);
        showTheHall(sirra, false);
        if (run.mode == Mode.EASY) {
            runs.playersInside(sirra).stream()
                    .filter(player -> !player.isDead())
                    .forEach(player -> goOn(player, GO_TO_THE_CASTLE, PUNISH_FREYA));
        }
        runs.timers(sirra).after(UNTIL_THE_DOOR_CLOSES, () -> {
            runs.closeDoor(sirra, DOOR);
            run.stage = Stage.THRONE;
            play(sirra, Movie.SC_BOSS_FREYA_OPENING);
            runs.timers(sirra).after(FILM_OF_THE_THRONE, () -> beginTheFirstAct(sirra));
        });
    }

    private void goOn(Player player, int from, int to) {
        final QuestProgress quest = quests.of(player, Q10286_ReunionWithSirra.class);
        if (quest.isAtStep(from)) {
            quest.advanceTo(to);
        }
    }

    private void showTheHall(Npc inside, boolean destroyed) {
        runs.show(inside, new FreyaHallShown(destroyed));
        for (int emitter : EMITTERS) {
            runs.show(inside, new EmitterSwitched(emitter, destroyed));
        }
    }

    private void play(Npc inside, Movie film) {
        scenes.forPlayers(runs.playersInside(inside)).movie(film);
    }

    /** The monsters go on meanwhile, so nothing hurts who watches. */
    private void playInTheFight(Npc inside, Movie film, Duration length) {
        for (Player player : runs.playersInside(inside)) {
            death.protect(player);
            timers.with(player).after(length, () -> death.unprotect(player));
        }
        play(inside, film);
    }

    private void showTheClock(Npc inside, Duration rest, NpcStringId line) {
        runs.playersInside(inside)
                .forEach(player -> player.tell(TimerShown.down(player, (int) rest.toSeconds(), 0, line)));
    }

    private Npc bring(Npc inside, int npcId, Location place) {
        return spawns.spawn(npcId, place, inside.getInstanceId(), false, true);
    }

    /** @return {@code null} when she is gone or has never come */
    private static Npc find(int handle) {
        return World.findObject(handle) instanceof Npc npc ? npc : null;
    }

    private void dismiss(int handle) {
        final Npc npc = find(handle);
        if (npc != null) {
            spawns.despawn(npc);
        }
    }

    private void beginTheFirstAct(Npc inside) {
        final Run run = runs.of(inside);
        final Npc freya = bring(inside, FREYA_ON_THE_THRONE, THRONE);
        death.survive(freya);
        run.freya = freya.getObjectId();
        run.beginAct(runs.timers(inside));
        runs.show(inside, NpcStringId.BEGIN_STAGE_1);
        run.act().after(UNTIL_THE_MONSTERS_OF_THE_THRONE, () -> hall.begin(inside));
        run.act().after(UNTIL_THE_FIRST_BLIZZARD, () -> castTheBlizzard(inside));
    }

    private void strikeTheThrone(Attack blow) {
        final Npc freya = blow.npc();
        final Run run = runs.of(freya);
        // With a blow of the same moment the act may be over.
        if (!run.isInAnAct()) {
            return;
        }
        leaveTheThrone(run, true);
        if (freya.getCurrentHp() < (freya.getMaxHp() * END_OF_THE_FIRST_ACT)) {
            endTheFirstAct(freya);
        } else {
            skills.answer(blow);
        }
    }

    /** Once in an act, and not when she fights already. */
    private void leaveTheThrone(Run run, boolean isShown) {
        if (run.hasMoved) {
            return;
        }
        run.hasMoved = true;
        final Npc freya = find(run.freya);
        if ((freya == null) || freya.isInCombat()) {
            return;
        }
        if (isShown) {
            runs.show(freya, NpcStringId.FREYA_HAS_STARTED_TO_MOVE);
        }
        movements.runTo(freya, MIDDLE);
    }

    private void castTheBlizzard(Npc inside) {
        final Run run = runs.of(inside);
        final Npc freya = find(run.freya);
        if ((freya != null) && !freya.isInvul()) {
            castTheBlizzard(freya, run);
        }
        run.act().after(run.mode.untilTheNextBlizzard.draw(), () -> castTheBlizzard(inside));
        hall.rouse(inside);
    }

    /** On her way she begins no cast: then nobody hears of it, and the next one is as strong as this would have been. */
    private void castTheBlizzard(Npc freya, Run run) {
        final double nextStrongOne = 0.8 - (0.2 * run.strongBlizzards);
        if ((run.strongBlizzards < run.mode.strongBlizzards)
                && (freya.getCurrentHp() < (freya.getMaxHp() * nextStrongOne))) {
            if (!casting.cast(freya, STRONG_BLIZZARD)) {
                return;
            }
            run.strongBlizzards++;
            // Also when the act is over by then.
            runs.timers(freya)
                    .after(
                            UNTIL_THE_MANA_IS_GONE,
                            () -> runs.playersInside(freya).forEach(player -> Health.setMp(player, 0)));
            runs.show(
                    freya,
                    NpcStringId.MAGIC_POWER_SO_STRONG_THAT_IT_COULD_MAKE_YOU_LOSE_YOUR_MIND_CAN_BE_FELT_FROM_SOMEWHERE);
        } else if (casting.cast(freya, run.mode.blizzard)) {
            runs.show(freya, NpcStringId.STRONG_MAGIC_POWER_CAN_BE_FELT_FROM_SOMEWHERE);
        }
    }

    /** @return {@code false} when it was over already */
    private boolean endTheAct(Npc inside) {
        if (!runs.of(inside).endAct()) {
            return false;
        }
        hall.clear(inside);
        return true;
    }

    private void endTheFirstAct(Npc freya) {
        endTheAct(freya);
        spawns.despawn(freya);
        play(freya, Movie.SC_BOSS_FREYA_PHASECH_A);
        runs.timers(freya).after(FILM_OF_HER_FLIGHT, () -> standAtHerSpell(freya));
    }

    private void standAtHerSpell(Npc inside) {
        final Run run = runs.of(inside);
        final Npc freya = bring(inside, FREYA_AT_HER_SPELL, PLACE_OF_HER_SPELL);
        death.prevent(freya);
        ai.letWander(freya, false);
        ai.pause(freya);
        run.freya = freya.getObjectId();
        run.stage = Stage.KNIGHTS;
        showTheClock(inside, BETWEEN_TWO_ACTS, NpcStringId.TIME_REMAINING_UNTIL_NEXT_BATTLE);
        runs.timers(inside).after(BETWEEN_TWO_ACTS, () -> beginTheSecondAct(inside));
    }

    private void beginTheSecondAct(Npc inside) {
        final Run run = runs.of(inside);
        run.beginAct(runs.timers(inside));
        hall.begin(inside);
        runs.show(inside, NpcStringId.BEGIN_STAGE_2);
        if (run.mode == Mode.HARD) {
            run.timeIsUpAt = ClockBridge.gameMillis() + TIME_FOR_GLAKIAS.toMillis();
            run.act().after(TIME_FOR_GLAKIAS, () -> lose(inside));
            showTheClock(inside, TIME_FOR_GLAKIAS, NpcStringId.BATTLE_END_LIMIT_TIME);
        }
    }

    /** Who still stands in the hall stays until the run closes. */
    private void lose(Npc inside) {
        final Run run = runs.of(inside);
        // Glakias has fallen in time: his kill is told later and ends the act.
        if (runs.findAll(inside, run.mode.glakias).stream().anyMatch(Npc::isDead)) {
            return;
        }
        run.endAct();
        play(inside, Movie.SC_BOSS_FREYA_DEFEAT);
        runs.timers(inside).after(FILM_OF_THE_DEFEAT, () -> runs.close(inside));
    }

    private void countTheKnight(Kill kill) {
        final Npc knight = kill.npc();
        final Run run = runs.of(knight);
        if (!run.isInAnAct()) {
            return;
        }
        if (run.stage == Stage.THRONE) {
            leaveTheThrone(run, true);
        } else if (run.stage == Stage.KNIGHTS) {
            run.slainKnights++;
            if (run.slainKnights == KNIGHTS_BEFORE_GLAKIAS) {
                callGlakias(knight, run);
            }
        }
    }

    private void callGlakias(Npc inside, Run run) {
        run.stage = Stage.GLAKIAS;
        playInTheFight(inside, Movie.SC_ICE_HEAVYKNIGHT_SPAWN, FILM_OF_GLAKIAS);
        run.act().after(FILM_OF_GLAKIAS, () -> {
            hall.wakeTheStatuesAbove(inside);
            glakias.appear(bring(inside, run.mode.glakias, PLACE_OF_GLAKIAS));
            if (run.mode == Mode.HARD) {
                run.act().after(UNTIL_THE_CLOCK_IS_BACK, () -> {
                    final Duration rest = Duration.ofMillis(run.timeIsUpAt - ClockBridge.gameMillis());
                    showTheClock(inside, rest, NpcStringId.BATTLE_END_LIMIT_TIME);
                });
            }
        });
    }

    private void endTheSecondAct(Npc captain) {
        if (endTheAct(captain)) {
            showTheClock(captain, BETWEEN_TWO_ACTS, NpcStringId.TIME_REMAINING_UNTIL_NEXT_BATTLE);
            runs.timers(captain).after(BETWEEN_TWO_ACTS, () -> destroyTheHall(captain));
        }
    }

    private void destroyTheHall(Npc inside) {
        dismiss(runs.of(inside).freya);
        play(inside, Movie.SC_BOSS_FREYA_PHASECH_B);
        runs.timers(inside).after(FILM_OF_THE_DESTROYED_HALL, () -> beginTheThirdAct(inside));
    }

    private void beginTheThirdAct(Npc inside) {
        final Run run = runs.of(inside);
        showTheHall(inside, true);
        final Npc freya = bring(inside, run.mode.freya, THRONE);
        run.freya = freya.getObjectId();
        run.stage = Stage.HERSELF;
        run.beginAct(runs.timers(inside));
        hall.begin(inside);
        runs.show(inside, NpcStringId.BEGIN_STAGE_3);
        final TimerScope act = run.act();
        act.after(UNTIL_SHE_LEAVES_THE_THRONE, () -> leaveTheThrone(run, false));
        act.after(UNTIL_THE_FIRST_BLIZZARD, () -> castTheBlizzard(inside));
        if (run.mode == Mode.HARD) {
            casting.cast(freya, RAGE_OF_ICE);
            run.nextBlessingAt = ClockBridge.gameMillis() + BETWEEN_TWO_BLESSINGS.toMillis();
            act.every(BETWEEN_TWO_LOOKS, () -> bless(freya));
        }
    }

    /** Herself, when it is time, and not in place of what she is casting. While she walks the cast does not begin. */
    private void bless(Npc freya) {
        final Run run = runs.of(freya);
        final long now = ClockBridge.gameMillis();
        if (run.isInAnAct()
                && (now >= run.nextBlessingAt)
                && !freya.isCastingNow()
                && casting.cast(freya, FREYAS_BLESS)) {
            run.nextBlessingAt = now + BETWEEN_TWO_BLESSINGS.toMillis();
        }
    }

    private void strikeHerself(Attack blow) {
        final Npc freya = blow.npc();
        final Run run = runs.of(freya);
        // Of the blow that kills her is told after her death.
        if (!run.isInAnAct() || freya.isDead()) {
            return;
        }
        leaveTheThrone(run, false);
        if (!run.hasCalledForHelp && (freya.getCurrentHp() < (freya.getMaxHp() * CALL_FOR_HELP))) {
            run.hasCalledForHelp = true;
            showTheHelpers(freya, run);
        }
        skills.answer(blow);
    }

    private void showTheHelpers(Npc freya, Run run) {
        death.prevent(freya);
        ai.pause(freya);
        playInTheFight(freya, Movie.SC_BOSS_KEGOR_INTRUSION, FILM_OF_THE_HELPERS);
        run.act().after(FILM_OF_THE_HELPERS, () -> {
            death.allow(freya);
            ai.resume(freya);
            runs.show(freya, NpcStringId.BEGIN_STAGE_4);
            run.jinia = bring(freya, run.act(), JINIA).getObjectId();
            run.kegor = bring(freya, run.act(), KEGOR).getObjectId();
        });
    }

    private Npc bring(Npc freya, TimerScope act, Helper helper) {
        final Npc npc = bring(freya, helper.npcId(), helper.place());
        movements.run(npc);
        death.prevent(npc);
        ai.neverReturn(npc);
        act.after(BETWEEN_TWO_TRIES, () -> strike(npc, freya, act, helper.strike()));
        act.every(UNTIL_THE_FIRST_SUPPORT, BETWEEN_TWO_SUPPORTS, () -> casting.cast(npc, helper.blessing()));
        return npc;
    }

    private void strike(Npc helper, Npc freya, TimerScope act, SkillHolder skill) {
        final boolean isNear = helper.isInsideRadius2D(freya, NEAR_HER);
        final boolean strikes = isNear && casting.canCast(helper, skill) && !helper.isCastingNow();
        if (strikes) {
            casting.cast(helper, freya, skill);
        } else if (!isNear) {
            movements.follow(helper, freya);
        }
        act.after(strikes ? AFTER_A_STRIKE : BETWEEN_TWO_TRIES, () -> strike(helper, freya, act, skill));
    }

    /** Whoever struck last: Jinia and Kegor fight her too. */
    private void died(Npc freya) {
        runs.lock(freya);
        final Run run = runs.of(freya);
        if ((run.stage == Stage.HERSELF) && run.isInAnAct()) {
            runs.timers(freya).after(UNTIL_THE_NEWS_OF_HER_DEATH, () -> win(freya));
        }
    }

    private void win(Npc freya) {
        final Run run = runs.of(freya);
        endTheAct(freya);
        play(freya, Movie.SC_BOSS_FREYA_ENDING_A);
        death.keepTheBody(freya);
        runs.timers(freya).after(FILM_OF_HER_DEATH, () -> {
            dismiss(run.jinia);
            final Npc kegor = find(run.kegor);
            // A talk with him right after the film has sent both away.
            if (kegor != null) {
                movements.teleport(freya, PLACE_OF_HER_BODY);
                movements.teleport(kegor, KEGOR.place());
            }
        });
        run.closeAfter(TIME_FOR_KEGOR, runs.timers(freya), () -> close(freya));
    }

    private void askKegor(Talk talk) {
        if (!runs.of(talk.npc()).isInAnAct()) {
            talk.open("18851.html");
        }
    }

    private void sayFarewell(Click click) {
        final Npc kegor = click.npc();
        final Run run = runs.of(kegor);
        if (run.isInAnAct()) {
            return;
        }
        goOn(click.player(), PUNISH_FREYA, CYCLE_OF_TRAGEDY);
        spawns.despawn(kegor);
        dismiss(run.freya);
        play(kegor, Movie.SC_BOSS_FREYA_ENDING_B);
        run.closeAfter(LAST_FILM, runs.timers(kegor), () -> close(kegor));
    }

    private void close(Npc inside) {
        dismiss(runs.of(inside).freya);
        runs.show(inside, new FreyaHallShown(false));
        runs.close(inside);
    }
}
