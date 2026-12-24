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
package app.l2nx.highfive.scripts.quests.Q00457_LostAndFound;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Lost and Found (457)
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00457_LostAndFound implements Script {
    // NPCs
    private static final int GUMIEL = 32759;
    private static final int ESCORT_CHECKER = 32764;
    private static final int[] SOLINA_CLAN = {
        22789, // Guide Solina
        22790, // Seeker Solina
        22791, // Savior Solina
        22793, // Ascetic Solina
    };

    // Misc
    private static final int PACKAGED_BOOK = 15716;
    private static final int CHANCE_OF_GUMIEL = 1; // 1%
    private static final int MIN_LV = 82;
    private static final Duration LONGEST_ESCORT = Duration.ofMinutes(10);
    private static final int AT_THE_EXIT = 1_000;
    private static final int FAR = 1_000;
    private static final int LOST = 5_000;

    private static final int LEAD_GUMIEL_OUT = 1;
    private static final int HEAR_HIM_OUT = 2;

    /** The one the player leads, so that no other pays or fails them. */
    private static final QuestCounter THEIR_GUMIEL = QuestCounter.named("gumiel");

    private final ScriptState<Escort> escorts = ScriptState.of(Escort.class, Escort::new);

    /** Whom Gumiel follows. */
    private static final class Escort {
        private int playerId;
        private int warnings;
        private boolean isOut;
        private TimerScope timersOfTheWay;
        /** Also while he waits at the exit for the talk. */
        private TimerScope limit;
    }

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Movements movements;
    private final Speech speech;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 457);

        on.npc(GUMIEL).firstTalk(this::greet);
        quest.start(GUMIEL)
                .daily("32759-02.html")
                .requires(player -> player.getLevel() >= MIN_LV, "32759-03.html")
                .offer("32759-01.htm")
                .requires(click -> escorts.of(click.npc()).playerId == 0, "32759-01a.html")
                .pages("32759-04.html", "32759-05.html", "32759-07.html")
                .accept("32759-06.html", this::begin);
        quest.talk(GUMIEL).atAnyStep().run(this::offerAgain);

        on.npc(SOLINA_CLAN).kill(this::findGumiel);
    }

    private void greet(Talk talk) {
        final int playerId = escorts.of(talk.npc()).playerId;
        if (playerId == 0) {
            talk.open("32759.html");
        } else if (playerId != talk.player().getObjectId()) {
            talk.open("32759-01a.html");
        } else if (escorts.of(talk.npc()).isOut) {
            thank(talk);
        } else {
            talk.open("32759-08.html");
        }
    }

    private void thank(Talk talk) {
        final Npc gumiel = talk.npc();
        final QuestProgress progress = quests.of(talk.player(), getClass());
        if (progress.isAtStep(HEAR_HIM_OUT) && isTheirs(gumiel, progress)) {
            items.give(talk.player(), PACKAGED_BOOK, 1);
            progress.finish();
            escorts.of(gumiel).limit.cancelAll();
            timers.with(gumiel).after(Duration.ofSeconds(3), () -> spawns.despawn(gumiel));
        }
        // Who gave the quest up on the way gets nothing.
        talk.open(progress.isCompleted() ? "32759-09.html" : "32759-01a.html");
    }

    /** Who has left the game on the way, or came too late to the exit, has lost theirs and may begin with another. */
    private void offerAgain(QuestTalk talk) {
        if (World.findObject(talk.progress().get(THEIR_GUMIEL)) instanceof Npc theirs
                && (escorts.of(theirs).playerId == talk.player().getObjectId())) {
            talk.openNothingHere();
            return;
        }

        talk.progress().drop();
        talk.open("32759-01.htm");
    }

    private static boolean isTheirs(Npc gumiel, QuestProgress progress) {
        return progress.get(THEIR_GUMIEL) == gumiel.getObjectId();
    }

    /** Also who leads one already may find another, for somebody of the party. */
    private void findGumiel(Kill kill) {
        final QuestProgress progress = quests.of(kill.player(), getClass());
        if ((ClockBridge.random().nextInt(100) < CHANCE_OF_GUMIEL)
                && (kill.player().getLevel() >= MIN_LV)
                && (progress.isStarted() || progress.mayBegin())) {
            spawns.spawn(GUMIEL, kill.npc().getLocation());
        }
    }

    private void begin(QuestClick click) {
        final Npc gumiel = click.npc();
        final Player player = click.player();
        final Escort escort = escorts.of(gumiel);
        escort.playerId = player.getObjectId();
        escort.warnings = 0;
        click.progress().set(THEIR_GUMIEL, gumiel.getObjectId());
        movements.walk(gumiel);
        movements.follow(gumiel, player);

        // Not those of the player: when they leave the world, Gumiel has to become free for somebody else.
        escort.timersOfTheWay = timers.with(gumiel);
        escort.timersOfTheWay.every(Duration.ofSeconds(1), () -> check(gumiel, escort));
        escort.limit = timers.with(gumiel);
        escort.limit.after(
                LONGEST_ESCORT,
                () -> lose(gumiel, escort, NpcStringId.TIME_IS_UP_AND_YOU_HAVE_FAILED_ANY_MORE_WILL_BE_DIFFICULT));
        say(gumiel, escort, 30, NpcStringId.WHAT_WERE_YOU_DOING_HERE);
        say(gumiel, escort, 40, NpcStringId.I_GUESS_YOU_RE_THE_SILENT_TYPE_THEN_ARE_YOU_LOOKING_FOR_TREASURE_LIKE_ME);
        say(gumiel, escort, 120, NpcStringId.AH_I_THINK_I_REMEMBER_THIS_PLACE);
    }

    private void say(Npc gumiel, Escort escort, int seconds, NpcStringId line) {
        escort.timersOfTheWay.after(Duration.ofSeconds(seconds), () -> speech.say(gumiel, line));
    }

    private void check(Npc gumiel, Escort escort) {
        final Player player = World.getPlayer(escort.playerId);
        if ((player == null) || !leads(player, gumiel)) {
            stop(gumiel, escort);
            return;
        }

        final double distance = gumiel.calculateDistance3D(player);
        if (distance > LOST) {
            lose(gumiel, escort, NpcStringId.TOO_FAST_TO_FOLLOW);
            return;
        }
        if (distance > FAR) {
            warn(gumiel, player, escort);
        }
        if (escort.playerId != 0) {
            World.forFirstVisibleObjectInRange(
                    gumiel,
                    Npc.class,
                    AT_THE_EXIT,
                    npc -> npc.getId() == ESCORT_CHECKER,
                    _ -> arrive(gumiel, player, escort));
        }
    }

    private boolean leads(Player player, Npc gumiel) {
        final QuestProgress progress = quests.of(player, getClass());
        return progress.isAtStep(LEAD_GUMIEL_OUT) && isTheirs(gumiel, progress);
    }

    private void warn(Npc gumiel, Player player, Escort escort) {
        switch (escort.warnings) {
            case 0 -> speech.whisper(gumiel, player, NpcStringId.HEY_DON_T_GO_SO_FAST);
            case 1 -> speech.whisper(gumiel, player, NpcStringId.IT_S_HARD_TO_FOLLOW);
            default -> lose(gumiel, escort, NpcStringId.TOO_FAST_TO_FOLLOW);
        }
        escort.warnings++;
    }

    private void arrive(Npc gumiel, Player player, Escort escort) {
        speech.say(gumiel, NpcStringId.AH_FRESH_AIR);
        quests.of(player, getClass()).advanceTo(HEAR_HIM_OUT);
        System.err.println("DBG arrive");
        escort.isOut = true;
        escort.timersOfTheWay.cancelAll();
        movements.stay(gumiel);
    }

    private void lose(Npc gumiel, Escort escort, NpcStringId line) {
        final Player player = World.getPlayer(escort.playerId);
        System.err.println("DBG lose id=" + escort.playerId + " player=" + player + " out=" + escort.isOut
                + (player == null ? "" : " started=" + quests.of(player, getClass()).isStarted() + " theirs="
                + quests.of(player, getClass()).get(THEIR_GUMIEL) + " gumiel=" + gumiel.getObjectId()));
        if (player != null) {
            final QuestProgress progress = quests.of(player, getClass());
            if (progress.isStarted() && isTheirs(gumiel, progress)) {
                speech.whisper(gumiel, player, line);
                progress.fail();
            }
        }

        if (escort.isOut) {
            spawns.despawn(gumiel);
        } else {
            stop(gumiel, escort);
        }
    }

    private void stop(Npc gumiel, Escort escort) {
        System.err.println("DBG stop out=" + escort.isOut);
        escort.timersOfTheWay.cancelAll();
        escort.limit.cancelAll();
        escort.playerId = 0;
        movements.stay(gumiel);
    }
}
