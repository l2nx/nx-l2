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
package app.l2nx.highfive.scripts.ai.bosses.SeerUgoros;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00288_HandleWithCare.Q00288_HandleWithCare;
import app.l2nx.highfive.scripts.quests.Q00423_TakeYourBestShot.Q00423_TakeYourBestShot;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * Seer Ugoros receives one guest at a time, whom Batracos lets in for a pass. During the fight he goes for the abyss weed in his
 * room: eaten, it heals him and spoils his scales; a guest who strikes the weed first keeps him from it.
 *
 * @author RobikBobik
 */
@RequiredArgsConstructor
public final class SeerUgoros implements Script {
    private static final int SEER = 18863;
    private static final int BATRACOS = 32740;
    private static final int ABYSS_WEED = 18867;

    private static final int PASS = 15496;
    private static final int HIGH_GRADE_SCALE = 15497;
    private static final int MIDDLE_GRADE_SCALE = 15498;

    private static final SkillHolder PRIESTS_IRE = new SkillHolder(6426, 1);

    private static final Location HIS_PLACE = new Location(96804, 85604, -3720, 34360);
    private static final Location PLACE_OF_BATRACOS = new Location(96782, 85918, -3720, 34360);
    private static final Location INSIDE = new Location(95984, 85692, -3720);
    private static final Location OUTSIDE = new Location(94763, 83562, -3425);
    private static final int ROOM = 2000;

    private static final Duration ABSENCE = Duration.ofMinutes(1);
    private static final Duration TIME_TO_LEAVE = Duration.ofSeconds(50);
    private static final Duration CALLS_FOR_OFFERINGS = Duration.ofMinutes(2);
    private static final Duration UNTIL_HE_ATTACKS = Duration.ofSeconds(2);
    private static final Duration EATS = Duration.ofSeconds(1);
    private static final Duration THINKS_AGAIN = Duration.ofSeconds(3);
    /** Longer than any weed lives, so that he does not cast at it. */
    private static final Duration WITHOUT_MAGIC = Duration.ofSeconds(100);

    private static final int WEED_CHANCE = 60;
    private static final double HEALED_BY_A_WEED = 0.2;
    private static final int HATE_OF_A_WEED = Integer.MAX_VALUE;
    private static final int HATE_OF_THE_GUEST = 99;

    /** 1 for a player who was let in, until the quest ends; the old script wrote it too. */
    private static final QuestCounter MAY_TAKE_A_SCALE = QuestCounter.named("drop");

    private static final int SLAY_UGOROS = 1;
    private static final int RETURN_WITH_A_MIDDLE_SCALE = 2;
    private static final int RETURN_WITH_A_HIGH_SCALE = 3;

    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Speech speech;
    private final Neighbours neighbours;
    private final Items items;
    private final Quests quests;

    private final ScriptState<Reception> receptions = ScriptState.of(Reception.class, Reception::new);
    private final ScriptState<Room> rooms = ScriptState.of(Room.class, Room::new);
    private final Life world = Lives.begin();

    private static final class Room {
        /** The one who receives here, 0 while he is away. One that a game master has put up is never he. */
        private int seer;
    }

    /** From one appearance of the seer to his death. */
    private static final class Reception {
        /** 0 while he waits for one. */
        private int guest;
        /** The one he is going for, 0 for none. */
        private int weed;
        /** Weeds he could not get to. */
        private final Set<Integer> outOfReach = new HashSet<>();

        private boolean hasEaten;
        private TimerScope thoughts;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(BATRACOS)
                .link("teleportInside", this::askForAnAudience)
                .link("teleport_back", click -> movements.teleport(click.player(), OUTSIDE));
        on.npc(SEER).died(this::died).kill(this::giveAScale);
        on.npc(ABYSS_WEED).attack(this::keepFromTheWeed).died(this::withered);
        on.whenLoaded(this::comeLater);
    }

    private void comeLater() {
        timers.with(world).after(ABSENCE, this::come);
    }

    private void come() {
        final Npc seer = spawns.spawn(SEER, HIS_PLACE);
        rooms.of(world).seer = seer.getObjectId();
        speech.shout(
                seer,
                NpcStringId
                        .LISTEN_OH_TANTAS_I_HAVE_RETURNED_THE_PROPHET_YUGOROS_OF_THE_BLACK_ABYSS_IS_WITH_ME_SO_DO_NOT_BE_AFRAID);
        timers.with(seer).every(CALLS_FOR_OFFERINGS, () -> callForOfferings(seer));
    }

    private void callForOfferings(Npc seer) {
        if (seer.isDead()) {
            return;
        }
        final Reception reception = receptions.of(seer);
        if (reception.guest == 0) {
            speech.shout(seer, NpcStringId.LISTEN_OH_TANTAS_THE_BLACK_ABYSS_IS_FAMISHED_FIND_SOME_FRESH_OFFERINGS);
            return;
        }
        final Player guest = World.getPlayer(reception.guest);
        if ((guest == null) || (guest.calculateDistance2D(seer) > ROOM)) {
            dismiss(reception);
        }
    }

    private void askForAnAudience(Click click) {
        final Player player = click.player();
        final Npc seer = seerOfTheRoom();
        if ((seer == null) || (receptions.of(seer).guest != 0)) {
            click.open("32740-busy.html");
        } else if (items.take(player, PASS, 1)) {
            receive(seer, player);
        } else if (quests.of(player, Q00423_TakeYourBestShot.class).isStarted()) {
            click.open("32740-busy.html");
        } else {
            click.open("32740-03.html");
        }
    }

    /** @return the living one, {@code null} for none */
    private Npc seerOfTheRoom() {
        return (World.findObject(rooms.of(world).seer) instanceof Npc seer) && !seer.isDead() ? seer : null;
    }

    private void receive(Npc seer, Player guest) {
        final Reception reception = receptions.of(seer);
        reception.guest = guest.getObjectId();
        reception.weed = 0;
        reception.hasEaten = false;
        movements.teleport(guest, INSIDE);
        final QuestProgress progress = progressOf(guest);
        if (progress.isStarted()) {
            progress.set(MAY_TAKE_A_SCALE, 1);
        }
        reception.thoughts = timers.with(seer);
        reception.thoughts.after(UNTIL_HE_ATTACKS, () -> welcome(seer, reception));
    }

    private QuestProgress progressOf(Player player) {
        return quests.of(player, Q00288_HandleWithCare.class);
    }

    private void welcome(Npc seer, Reception reception) {
        final Player guest = World.getPlayer(reception.guest);
        if (guest != null) {
            attack(seer, guest);
            speech.say(
                    seer,
                    NpcStringId.WELCOME_S1_LET_US_SEE_IF_YOU_HAVE_BROUGHT_A_WORTHY_OFFERING_FOR_THE_BLACK_ABYSS,
                    guest.getName());
        }
        thinkFrom(Duration.ofSeconds(1), seer, reception);
    }

    private void thinkFrom(Duration first, Npc seer, Reception reception) {
        reception.thoughts.cancelAll();
        reception.thoughts = timers.with(seer);
        reception.thoughts.every(first, THINKS_AGAIN, () -> think(seer, reception));
    }

    private void dismiss(Reception reception) {
        reception.guest = 0;
        reception.weed = 0;
        reception.thoughts.cancelAll();
    }

    private void think(Npc seer, Reception reception) {
        final Player guest = World.getPlayer(reception.guest);
        if ((guest == null) || guest.isDead()) {
            dismiss(reception);
            return;
        }
        if (reception.weed != 0) {
            if (!hasGivenUp(seer, reception.weed)) {
                return;
            }
            reception.outOfReach.add(reception.weed);
            reception.weed = 0;
        }
        final Npc weed = ClockBridge.random().nextInt(100) < WEED_CHANCE ? weedFor(seer, reception) : null;
        if (weed == null) {
            attack(seer, guest);
        } else {
            goFor(seer, reception, weed);
        }
    }

    /** Something stands in his way to it. */
    private boolean hasGivenUp(Npc seer, int weedHandle) {
        return (World.findObject(weedHandle) instanceof Npc weed) && !weed.isDead() && (ai.enemyOf(seer) != weed);
    }

    /** @return {@code null} for none */
    private Npc weedFor(Npc seer, Reception reception) {
        return neighbours.of(seer, ROOM, ABYSS_WEED).stream()
                .filter(weed -> !reception.outOfReach.contains(weed.getObjectId()))
                .findFirst()
                .orElse(null);
    }

    private void goFor(Npc seer, Reception reception, Npc weed) {
        reception.weed = weed.getObjectId();
        ai.forgetHate(seer);
        casting.holdBack(seer, PRIESTS_IRE, WITHOUT_MAGIC);
        ai.attack(seer, weed, HATE_OF_A_WEED);
    }

    /** He walks up to a guest. */
    private void attack(Npc seer, Player guest) {
        ai.forgetHate(seer);
        casting.makeReady(seer, PRIESTS_IRE);
        ai.attack(seer, guest, HATE_OF_THE_GUEST);
        movements.walk(seer);
    }

    /** It withers from the lightest blow of a player. */
    private void keepFromTheWeed(Attack attack) {
        final Npc weed = attack.npc();
        final Npc seer = whoGoesFor(weed);
        if (seer != null) {
            final Reception reception = receptions.of(seer);
            reception.weed = 0;
            speech.say(
                    seer, NpcStringId.NO_HOW_DARE_YOU_STOP_ME_FROM_USING_THE_ABYSS_WEED_DO_YOU_KNOW_WHAT_YOU_HAVE_DONE);
            thinkFrom(Duration.ofMillis(500), seer, reception);
        }
        if (!weed.isDead()) {
            death.kill(weed, attack.player());
        }
    }

    /** Of a blow that kills it the script hears only afterwards. */
    private void withered(Npc weed) {
        final Npc seer = whoGoesFor(weed);
        if (seer != null) {
            timers.with(seer).after(EATS, () -> eat(weed));
        }
    }

    /** No player has struck it, or he would not be going for it any more. */
    private void eat(Npc weed) {
        final Npc seer = whoGoesFor(weed);
        if (seer != null) {
            final Reception reception = receptions.of(seer);
            reception.weed = 0;
            reception.hasEaten = true;
            Health.giveHp(seer, seer.getMaxHp() * HEALED_BY_A_WEED);
            speech.say(
                    seer,
                    NpcStringId
                            .WHAT_A_FORMIDABLE_FOE_BUT_I_HAVE_THE_ABYSS_WEED_GIVEN_TO_ME_BY_THE_BLACK_ABYSS_LET_ME_SEE);
        }
    }

    /** @return the living seer, {@code null} when he is not after this one */
    private Npc whoGoesFor(Npc weed) {
        final Npc seer = seerOfTheRoom();
        return (seer != null) && (receptions.of(seer).weed == weed.getObjectId()) ? seer : null;
    }

    private void died(Npc seer) {
        final Reception reception = receptions.of(seer);
        if (reception.thoughts != null) {
            reception.thoughts.cancelAll();
        }
        speech.shout(seer, NpcStringId.AH_HOW_COULD_I_LOSE_OH_BLACK_ABYSS_RECEIVE_ME);
        final Room room = rooms.of(world);
        if (room.seer != seer.getObjectId()) {
            return;
        }
        room.seer = 0;

        final Npc batracos = spawns.spawn(BATRACOS, PLACE_OF_BATRACOS);
        final TimerScope farewell = timers.with(batracos);
        farewell.after(TIME_TO_LEAVE, () -> showOut(batracos));
        farewell.after(ABSENCE, () -> spawns.despawn(batracos));
        comeLater();
    }

    /** Also who has come back into the room by a new login: that is not the guest any more. */
    private void showOut(Npc batracos) {
        neighbours.forEach(batracos, ROOM, Player.class, player -> movements.teleport(player, OUTSIDE));
    }

    private void giveAScale(Kill kill) {
        final Player player = kill.player();
        final QuestProgress progress = progressOf(player);
        if (!progress.isAtStep(SLAY_UGOROS) || (progress.get(MAY_TAKE_A_SCALE) != 1)) {
            return;
        }
        if (receptions.of(kill.npc()).hasEaten) {
            items.give(player, MIDDLE_GRADE_SCALE, 1);
            progress.advanceTo(RETURN_WITH_A_MIDDLE_SCALE);
        } else {
            items.give(player, HIGH_GRADE_SCALE, 1);
            progress.advanceTo(RETURN_WITH_A_HIGH_SCALE);
        }
    }
}
