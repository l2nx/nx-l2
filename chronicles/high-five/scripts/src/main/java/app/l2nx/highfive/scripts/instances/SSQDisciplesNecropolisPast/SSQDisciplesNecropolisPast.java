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
package app.l2nx.highfive.scripts.instances.SSQDisciplesNecropolisPast;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.Movies;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00196_SevenSignsSealOfTheEmperor.Q00196_SevenSignsSealOfTheEmperor;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * @author Adry_85
 */
public final class SSQDisciplesNecropolisPast implements Script {
    private static final int SEAL_DEVICE = 27384;
    private static final int PROMISE_OF_MAMMON = 32585;
    private static final int SHUNAIMAN = 32586;
    private static final int LEON = 32587;
    private static final int DISCIPLES_GATEKEEPER = 32657;
    private static final int LILITH = 32715;
    private static final int ANAKIM = 32718;

    private static final int SACRED_SWORD_OF_EINHASAD = 15310;
    private static final int SEAL_OF_BINDING = 13846;
    private static final int SEALS = 4;

    private static final int CALL_THE_MERCHANT = 1;
    private static final int RETURN_TO_HEINE = 2;
    private static final int FIND_THE_PROMISE = 3;
    private static final int ACTIVATE_THE_DEVICES = 4;

    private static final List<Lilim> LILIM = List.of(
            Lilim.builder()
                    .npcId(27371)
                    .onSight(NpcStringId.THIS_PLACE_ONCE_BELONGED_TO_LORD_SHILEN)
                    .build(),
            Lilim.builder()
                    .npcId(27372)
                    .onSight(NpcStringId.WHO_DARES_ENTER_THIS_PLACE)
                    .dying(NpcStringId.LORD_SHILEN_SOME_DAY_YOU_WILL_ACCOMPLISH_THIS_MISSION)
                    .build(),
            Lilim.builder()
                    .npcId(27373)
                    .onSight(NpcStringId.THOSE_WHO_ARE_AFRAID_SHOULD_GET_AWAY_AND_THOSE_WHO_ARE_BRAVE_SHOULD_FIGHT)
                    .dying(NpcStringId.WHY_ARE_YOU_GETTING_IN_OUR_WAY)
                    .build(),
            Lilim.builder().npcId(27374).build(),
            Lilim.builder().npcId(27375).build(),
            Lilim.builder()
                    .npcId(27376)
                    .onSight(NpcStringId.THOSE_WHO_ARE_AFRAID_SHOULD_GET_AWAY_AND_THOSE_WHO_ARE_BRAVE_SHOULD_FIGHT)
                    .dying(NpcStringId.WHY_ARE_YOU_GETTING_IN_OUR_WAY)
                    .build(),
            Lilim.builder()
                    .npcId(27377)
                    .onSight(NpcStringId.LEAVE_NOW)
                    .dying(NpcStringId.FOR_SHILEN)
                    .build(),
            Lilim.builder()
                    .npcId(27378)
                    .onSight(NpcStringId.WHO_DARES_ENTER_THIS_PLACE)
                    .dying(NpcStringId.LORD_SHILEN_SOME_DAY_YOU_WILL_ACCOMPLISH_THIS_MISSION)
                    .build(),
            Lilim.builder()
                    .npcId(27379)
                    .onSight(NpcStringId.THIS_PLACE_ONCE_BELONGED_TO_LORD_SHILEN)
                    .dying(NpcStringId.WHY_ARE_YOU_GETTING_IN_OUR_WAY)
                    .build());
    private static final Map<Integer, Integer> DOORS_BY_KILLS =
            Map.of(4, 17240102, 10, 17240104, 18, 17240106, 28, 17240108, 40, 17240110);
    private static final int GATE_TO_THE_BATTLE = 17240111;

    private static final List<Fighter> SIDE_OF_LILITH = List.of(
            new Fighter(LILITH, new SkillHolder(6187, 1)),
            new Fighter(32716, new SkillHolder(6188, 1)),
            new Fighter(32717, new SkillHolder(6190, 1)));
    private static final List<Fighter> SIDE_OF_ANAKIM = List.of(
            new Fighter(ANAKIM, new SkillHolder(6191, 1)),
            new Fighter(32719, new SkillHolder(6192, 1)),
            new Fighter(32720, new SkillHolder(6194, 1)),
            new Fighter(32721, new SkillHolder(6195, 1)));

    private static final NpcStringId FIRST_LINE_OF_LILITH =
            NpcStringId.YOU_SUCH_A_FOOL_THE_VICTORY_OVER_THIS_WAR_BELONGS_TO_SHILIEN;
    private static final List<NpcStringId> LINES_OF_LILITH = List.of(
            NpcStringId.HOW_DARE_YOU_TRY_TO_CONTEND_AGAINST_ME_IN_STRENGTH_RIDICULOUS,
            NpcStringId.ANAKIM_IN_THE_NAME_OF_GREAT_SHILIEN_I_WILL_CUT_YOUR_THROAT,
            NpcStringId.YOU_CANNOT_BE_THE_MATCH_OF_LILITH_I_LL_TEACH_YOU_A_LESSON);
    private static final Appeal FIRST_APPEAL_OF_ANAKIM = Appeal.builder()
            .shout(NpcStringId.FOR_THE_ETERNITY_OF_EINHASAD)
            .whisper(NpcStringId.MY_POWER_S_WEAKENING_HURRY_AND_TURN_ON_THE_SEALING_DEVICE)
            .build();
    private static final List<Appeal> APPEALS_OF_ANAKIM = List.of(
            Appeal.builder()
                    .shout(NpcStringId.DEAR_SHILLIEN_S_OFFSPRINGS_YOU_ARE_NOT_CAPABLE_OF_CONFRONTING_US)
                    .whisper(NpcStringId.ALL_4_SEALING_DEVICES_MUST_BE_TURNED_ON)
                    .build(),
            Appeal.builder()
                    .shout(NpcStringId.I_LL_SHOW_YOU_THE_REAL_POWER_OF_EINHASAD)
                    .whisper(NpcStringId.LILITH_S_ATTACK_IS_GETTING_STRONGER_GO_AHEAD_AND_TURN_IT_ON)
                    .build(),
            Appeal.builder()
                    .shout(NpcStringId.DEAR_MILITARY_FORCE_OF_LIGHT_GO_DESTROY_THE_OFFSPRINGS_OF_SHILLIEN)
                    .whisper(NpcStringId.DEAR_S1_GIVE_ME_MORE_STRENGTH)
                    .build());
    private static final int CHANCE_OF_A_LINE = 10;
    private static final int HEARS_A_WHISPER_WITHIN = 2_000;
    private static final Duration ROUND = Duration.ofSeconds(1);

    private static final SkillHolder SEAL_ISOLATION = new SkillHolder(5980, 3);
    private static final int CHANCE_OF_THE_ISOLATION = 50;
    private static final double TURNS_ON_BELOW = 0.1;
    private static final Duration LOOK_FOR_THE_PLAYER_EVERY = Duration.ofSeconds(1);
    private static final Duration FILM = Duration.ofSeconds(27);

    private static final int TEMPLATE_ID = 112;
    private static final Location ENTRANCE = new Location(-89554, 216078, -7488);
    private static final Location EXIT = new Location(171895, -17501, -4903);

    private final Quests quests;
    private final Items items;
    private final Timers timers;
    private final Movements movements;
    private final Speech speech;
    private final Casting casting;
    private final Death death;
    private final Scenes scenes;

    private final ReflectionScope<Run> necropolis;
    private final ScriptState<Watch> watches = ScriptState.of(Watch.class, Watch::new);
    private final ScriptState<Device> devices = ScriptState.of(Device.class, Device::new);

    @Builder(toBuilder = true)
    private record Lilim(int npcId, NpcStringId onSight, NpcStringId dying) {}

    @Builder(toBuilder = true)
    private record Fighter(int npcId, SkillHolder skill) {}

    @Builder(toBuilder = true)
    private record Appeal(NpcStringId shout, NpcStringId whisper) {}

    private static final class Run {
        private int kills;
        private boolean firstLinesSaid;
        private boolean allTurnedOn;
        /** {@code null} until the gate is opened. */
        private TimerScope battle;
        /** {@code null} until the last film is shown. */
        private TimerScope wayBack;
    }

    private static final class Watch {
        private boolean noticed;
    }

    private static final class Device {
        private boolean turnedOn;
    }

    SSQDisciplesNecropolisPast(
            Reflections reflections,
            Quests quests,
            Items items,
            Timers timers,
            Movements movements,
            Speech speech,
            Casting casting,
            Death death,
            Scenes scenes) {
        necropolis = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        this.quests = quests;
        this.items = items;
        this.timers = timers;
        this.movements = movements;
        this.speech = speech;
        this.casting = casting;
        this.death = death;
        this.scenes = scenes;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(PROMISE_OF_MAMMON).talk(this::letIn);
        necropolis.npc(on, SHUNAIMAN).firstTalk("32586.htm");
        necropolis.npc(on, LEON).firstTalk("32587.htm").talk(this::letOut);
        necropolis.npc(on, DISCIPLES_GATEKEEPER).firstTalk("32657.htm").talk(this::openTheGate);
        for (Lilim kind : LILIM) {
            registerLilim(on, kind);
        }
        necropolis.npc(on, SEAL_DEVICE).spawn(death::survive).attack(this::strikeTheDevice);
    }

    private void registerLilim(ScriptRegistration on, Lilim kind) {
        final NpcHooks lilim = necropolis.npc(on, kind.npcId()).kill(this::countTheKill);
        if (kind.onSight() != null) {
            lilim.aggroRange(approach -> sayOnce(approach.npc(), kind.onSight()));
        }
        if (kind.dying() != null) {
            lilim.kill(kill -> speech.say(kill.npc(), kind.dying()));
        }
    }

    private void letIn(Talk talk) {
        if (quests.of(talk.player(), Q00196_SevenSignsSealOfTheEmperor.class)
                .isAtStep(FIND_THE_PROMISE, ACTIVATE_THE_DEVICES)) {
            necropolis.enter(talk.player(), ENTRANCE);
        } else {
            talk.openNothingHere();
        }
    }

    private void letOut(Talk talk) {
        if (!hasFoundThePromise(talk.player())) {
            talk.openNothingHere();
            return;
        }
        items.takeAll(talk.player(), SACRED_SWORD_OF_EINHASAD);
        final Run run = necropolis.of(talk.npc());
        stop(run.battle);
        stop(run.wayBack);
        necropolis.leave(talk.player(), EXIT);
        talk.open("32587-01.html");
    }

    private void openTheGate(Talk talk) {
        if (hasFoundThePromise(talk.player())) {
            necropolis.openDoor(talk.npc(), GATE_TO_THE_BATTLE);
            scenes.forPlayer(talk.player()).movie(Movie.SSQ_SEALING_EMPEROR_1ST);
            beginTheBattle(talk.npc(), talk.player());
        }
        talk.openNothingHere();
    }

    private boolean hasFoundThePromise(Player player) {
        final QuestProgress quest = quests.of(player, Q00196_SevenSignsSealOfTheEmperor.class);
        return quest.isStarted() && !quest.isAtStep(CALL_THE_MERCHANT, RETURN_TO_HEINE);
    }

    private void sayOnce(Npc lilim, NpcStringId line) {
        final Watch watch = watches.of(lilim);
        if (!watch.noticed) {
            watch.noticed = true;
            speech.say(lilim, line);
        }
    }

    private void countTheKill(Kill kill) {
        final Run run = necropolis.of(kill.npc());
        run.kills++;
        final Integer door = DOORS_BY_KILLS.get(run.kills);
        if (door != null) {
            necropolis.openDoor(kill.npc(), door);
        }
    }

    private void beginTheBattle(Npc gatekeeper, Player player) {
        final Run run = necropolis.of(gatekeeper);
        if (!run.allTurnedOn && !isRunning(run.battle)) {
            run.battle = timers.with(gatekeeper, player);
            run.battle.every(ROUND, () -> fight(gatekeeper, player));
        }
    }

    private void fight(Npc gatekeeper, Player player) {
        final Npc anakim = necropolis.find(gatekeeper, ANAKIM);
        final Npc lilith = necropolis.find(gatekeeper, LILITH);
        // A run that closes loses all its NPCs at once, but the gatekeeper, and this timer, may end some passes later.
        if ((anakim == null) || (lilith == null)) {
            return;
        }
        castAtTheOthers(gatekeeper, SIDE_OF_ANAKIM, SIDE_OF_LILITH);
        castAtTheOthers(gatekeeper, SIDE_OF_LILITH, SIDE_OF_ANAKIM);

        final Run run = necropolis.of(gatekeeper);
        if (!run.firstLinesSaid) {
            run.firstLinesSaid = true;
            appeal(anakim, player, FIRST_APPEAL_OF_ANAKIM);
            speech.shout(lilith, FIRST_LINE_OF_LILITH);
            return;
        }
        if (happens(CHANCE_OF_A_LINE)) {
            appeal(anakim, player, oneOf(APPEALS_OF_ANAKIM));
        }
        if (happens(CHANCE_OF_A_LINE)) {
            speech.shout(lilith, oneOf(LINES_OF_LILITH));
        }
    }

    private void castAtTheOthers(Npc inside, List<Fighter> side, List<Fighter> others) {
        for (Fighter fighter : side) {
            final Npc caster = necropolis.find(inside, fighter.npcId());
            if (!caster.isCastingNow()) {
                casting.cast(caster, necropolis.find(inside, oneOf(others).npcId()), fighter.skill());
            }
        }
    }

    private void appeal(Npc anakim, Player player, Appeal appeal) {
        speech.shout(anakim, appeal.shout());
        if (!LocationUtil.checkIfInRange(HEARS_A_WHISPER_WITHIN, anakim, player, true)) {
            return;
        }
        if (appeal.whisper() == NpcStringId.DEAR_S1_GIVE_ME_MORE_STRENGTH) {
            speech.whisper(anakim, player, appeal.whisper(), player.getName());
        } else {
            speech.whisper(anakim, player, appeal.whisper());
        }
    }

    private void strikeTheDevice(Attack attack) {
        final Npc device = attack.npc();
        final Device state = devices.of(device);
        if (!state.turnedOn && (device.getCurrentHp() < (device.getMaxHp() * TURNS_ON_BELOW))) {
            state.turnedOn = true;
            turnOn(device, attack.player());
        }
        if (happens(CHANCE_OF_THE_ISOLATION)) {
            casting.cast(device, SEAL_ISOLATION);
        }
    }

    private void turnOn(Npc device, Player player) {
        items.give(player, SEAL_OF_BINDING, 1);
        player.tell(MessageKey.THE_SEALING_DEVICE_GLITTERS_AND_MOVES_ACTIVATION_COMPLETE_NORMALLY);
        final Run run = necropolis.of(device);
        if (!run.allTurnedOn && (items.count(player, SEAL_OF_BINDING) >= SEALS)) {
            run.allTurnedOn = true;
            final TimerScope untilTheFilm = necropolis.timers(device);
            untilTheFilm.every(LOOK_FOR_THE_PLAYER_EVERY, () -> awaitThePlayer(device, untilTheFilm));
        }
    }

    private void awaitThePlayer(Npc device, TimerScope untilTheFilm) {
        membersToReach(device)
                .filter(member -> necropolis.isInside(member) && !Movies.isWatching(member))
                .findFirst()
                .ifPresent(player -> {
                    untilTheFilm.cancelAll();
                    showTheLastFilm(device, player);
                });
    }

    private void showTheLastFilm(Npc device, Player player) {
        scenes.forPlayer(player).movie(Movie.SSQ_SEALING_EMPEROR_2ND);
        final Run run = necropolis.of(device);
        stop(run.battle);
        final TimerScope wayBack = necropolis.timers(device);
        run.wayBack = wayBack;
        wayBack.every(FILM, LOOK_FOR_THE_PLAYER_EVERY, () -> leadBack(device, wayBack));
    }

    private void leadBack(Npc device, TimerScope wayBack) {
        membersToReach(device).findFirst().ifPresent(player -> {
            wayBack.cancelAll();
            if (necropolis.isInside(player)) {
                movements.teleport(player, ENTRANCE);
            }
        });
    }

    /** Who has left the game comes back as another object. */
    private Stream<Player> membersToReach(Npc device) {
        return necropolis.members(device).stream()
                .filter(member -> !member.isTeleporting() && !member.isInOfflineMode());
    }

    private static void stop(TimerScope scope) {
        if (scope != null) {
            scope.cancelAll();
        }
    }

    private static boolean isRunning(TimerScope scope) {
        return (scope != null) && scope.isRunning();
    }

    private static boolean happens(int percent) {
        return ClockBridge.random().nextInt(100) < percent;
    }

    private static <T> T oneOf(List<T> all) {
        return all.get(ClockBridge.random().nextInt(all.size()));
    }
}
