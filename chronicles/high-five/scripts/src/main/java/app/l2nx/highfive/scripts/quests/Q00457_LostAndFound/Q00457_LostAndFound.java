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
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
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

    private final ScriptState<Escort> escorts = ScriptState.of(Escort.class, Escort::new);

    /** Whom Gumiel follows. */
    private static final class Escort {
        private int playerId;
        private int warnings;
        private TimerScope timers;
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

        on.npc(SOLINA_CLAN).kill(this::findGumiel);
    }

    private void greet(Talk talk) {
        final int playerId = escorts.of(talk.npc()).playerId;
        if (playerId == 0) {
            talk.open("32759.html");
        } else {
            talk.open(playerId == talk.player().getObjectId() ? "32759-08.html" : "32759-01a.html");
        }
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
        movements.walk(gumiel);
        movements.follow(gumiel, player);

        // Not those of the player: when they leave the world, Gumiel has to become free for somebody else.
        escort.timers = timers.with(gumiel);
        escort.timers.every(Duration.ofSeconds(1), () -> check(gumiel, escort));
        escort.timers.after(LONGEST_ESCORT, () -> lose(gumiel, escort));
        say(gumiel, escort, 30, NpcStringId.WHAT_WERE_YOU_DOING_HERE);
        say(gumiel, escort, 40, NpcStringId.I_GUESS_YOU_RE_THE_SILENT_TYPE_THEN_ARE_YOU_LOOKING_FOR_TREASURE_LIKE_ME);
        say(gumiel, escort, 120, NpcStringId.AH_I_THINK_I_REMEMBER_THIS_PLACE);
    }

    private void say(Npc gumiel, Escort escort, int seconds, NpcStringId line) {
        escort.timers.after(Duration.ofSeconds(seconds), () -> speech.say(gumiel, line));
    }

    private void check(Npc gumiel, Escort escort) {
        final Player player = World.getPlayer(escort.playerId);
        if ((player == null) || !quests.of(player, getClass()).isAtStep(LEAD_GUMIEL_OUT)) {
            stop(gumiel, escort);
            return;
        }

        final double distance = gumiel.calculateDistance3D(player);
        if (distance > LOST) {
            lose(gumiel, escort);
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

    private void warn(Npc gumiel, Player player, Escort escort) {
        switch (escort.warnings) {
            case 0 -> speech.whisper(gumiel, player, NpcStringId.HEY_DON_T_GO_SO_FAST);
            case 1 -> speech.whisper(gumiel, player, NpcStringId.IT_S_HARD_TO_FOLLOW);
            default -> lose(gumiel, escort);
        }
        escort.warnings++;
    }

    private void arrive(Npc gumiel, Player player, Escort escort) {
        speech.say(gumiel, NpcStringId.AH_FRESH_AIR);
        items.give(player, PACKAGED_BOOK, 1);
        quests.of(player, getClass()).finish();
        escort.timers.cancelAll();
        movements.stay(gumiel);
        timers.with(gumiel).after(Duration.ofSeconds(3), () -> spawns.despawn(gumiel));
    }

    private void lose(Npc gumiel, Escort escort) {
        final Player player = World.getPlayer(escort.playerId);
        if ((player != null) && quests.of(player, getClass()).isAtStep(LEAD_GUMIEL_OUT)) {
            quests.of(player, getClass()).fail();
        }
        stop(gumiel, escort);
    }

    private void stop(Npc gumiel, Escort escort) {
        escort.timers.cancelAll();
        escort.playerId = 0;
        movements.stay(gumiel);
    }
}
