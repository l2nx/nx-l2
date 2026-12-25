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
package app.l2nx.highfive.scripts.quests.Q00727_HopeWithinTheDarkness;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.Refusal;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.scripts.quests.Q00727_HopeWithinTheDarkness.Defence.Stage;
import app.l2nx.highfive.scripts.quests.warden.DungeonRow;
import app.l2nx.highfive.scripts.quests.warden.Investigators;
import app.l2nx.highfive.scripts.quests.warden.StubbornResistance;
import app.l2nx.highfive.scripts.quests.warden.WardenDungeons;
import app.l2nx.highfive.siege.FortContracts;
import app.l2nx.highfive.util.LocationUtil;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Hope within the Darkness (727)
 * @author GKR, Mobius
 */
public final class Q00727_HopeWithinTheDarkness implements Script {
    // NPCs
    private static final List<Integer> WARDENS = List.of(36403, 36404, 36405, 36406, 36407, 36408, 36409, 36410, 36411);

    // Monsters
    private static final Map<Integer, NpcStringId> THREATS_OF_THE_BOSSES = Map.of(
            25653, NpcStringId.I_LL_RIP_THE_FLESH_FROM_YOUR_BONES,
            25654, NpcStringId.YOU_LL_FLOUNDER_IN_DELUSION_FOR_THE_REST_OF_YOUR_LIFE,
            25655, NpcStringId.THERE_IS_NO_ESCAPE_FROM_THIS_PLACE);
    private static final int[] BOSSES = {25653, 25654, 25655};
    /** The bosses and those who follow them. */
    private static final int[] INVADERS = {25653, 25654, 25655, 25656, 25657, 25658};

    // Item
    private static final int KNIGHTS_EPAULETTE = 9912;

    /** What the template calls the waves: first their bosses, then those who follow. */
    private static final List<String> BOSSES_OF_THE_WAVES = List.of("bosses_1", "bosses_2", "bosses_3");

    private static final List<String> FOLLOWERS_OF_THE_WAVES =
            List.of("monsters_first_wave", "monsters_second_wave", "monsters_third_wave");

    private static final Location ENTRANCE = new Location(48163, -12195, -9140);
    /** The knight, the ranger, the mage and the warrior. */
    private static final String INVESTIGATORS = "victims";

    // Steps
    private static final int RESCUE_THE_INVESTIGATORS = 1;
    private static final int INSIDE = 2;
    private static final int INVESTIGATORS_ARE_SAFE = 3;

    // Misc
    private static final int FIRST_TEMPLATE = 80;
    private static final int MIN_LEVEL = 80;
    private static final int REACH_OF_THE_LEADER = 1_000;
    private static final int EPAULETTES = 159;
    private static final Duration PAUSE = Duration.ofHours(4);
    private static final Duration UNTIL_THE_FIRST_WAVE = Duration.ofMinutes(2);
    private static final Duration UNTIL_THE_FOLLOWERS = Duration.ofMinutes(3);
    private static final Duration UNTIL_THE_NEXT_WAVE = Duration.ofMinutes(8);
    private static final Duration UNTIL_A_DEATH_COUNTS = Duration.ofMillis(1_500);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(5);

    /** By warden, when the dungeon of its castle opens again. */
    private static final Map<Integer, ServerValue> AGAIN_AT = IntStream.rangeClosed(36_403, 36_411)
            .boxed()
            .collect(Collectors.toMap(
                    Function.identity(),
                    warden -> ServerValue.named("Q00727_HopeWithinTheDarkness", "againAt" + warden)));

    private final Quests quests;
    private final Items items;
    private final Parties parties;
    private final Speech speech;
    private final FortContracts contracts;
    private final Investigators investigators;
    private final StubbornResistance resistance;

    private final WardenDungeons<Defence> dungeons;

    public Q00727_HopeWithinTheDarkness(
            Reflections reflections,
            Quests quests,
            Items items,
            Parties parties,
            Speech speech,
            FortContracts contracts,
            Investigators investigators,
            StubbornResistance resistance) {
        this.quests = quests;
        this.items = items;
        this.parties = parties;
        this.speech = speech;
        this.contracts = contracts;
        this.investigators = investigators;
        this.resistance = resistance;
        final DungeonRow row = DungeonRow.builder()
                .wardens(WARDENS)
                .firstTemplate(FIRST_TEMPLATE)
                .build();
        dungeons = new WardenDungeons<>(reflections, parties, row, Defence.class, Defence::new);
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 727);

        for (int warden : WARDENS) {
            quest.start(warden)
                    .unless(
                            (player, npc) -> holds(player, npc.getCastle()) ? null : Refusal.of("CastleWarden-03.html"),
                            "CastleWarden-03.html")
                    .requires(player -> player.getLevel() >= MIN_LEVEL, "CastleWarden-04.html")
                    .offer("CastleWarden-01.htm")
                    .pages("CastleWarden-02.htm")
                    .accept("CastleWarden-05.htm");
            quest.talk(warden).atAnyStep().run(this::talk);
            quest.link(warden, "CastleWarden-14.html").atAnyStep().open();
            // It stands on the warden's own page too, where everybody can follow it.
            on.npc(warden).link("enter", this::enter);
        }

        investigators.register(
                on, dungeons, fallen -> dungeons.around(fallen).of(fallen).setStage(Stage.LOST));
        dungeons.npc(on, Investigators.ids()).firstTalk(this::greet).talk(this::leave);
        dungeons.npc(on, BOSSES)
                .spawn(boss -> speech.say(boss, THREATS_OF_THE_BOSSES.get(boss.getId())))
                .died(boss -> speech.say(boss, NpcStringId.HOW_DARE_YOU));
        dungeons.npc(on, INVADERS).attack(resistance::answer).died(this::invaderDied);
    }

    /** @param castle {@code null} for a warden who stands at none */
    private static boolean holds(Player player, Castle castle) {
        return (castle != null)
                && (player.getClan() != null)
                && (player.getClan().getCastleId() == castle.getResidenceId());
    }

    private void talk(QuestTalk talk) {
        if (!holds(talk.player(), talk.npc().getCastle())) {
            talk.open("CastleWarden-03.html");
        } else if (talk.progress().isAtStep(INVESTIGATORS_ARE_SAFE)) {
            items.reward(talk.player(), KNIGHTS_EPAULETTE, EPAULETTES);
            talk.progress().finishRepeatable();
            talk.open("CastleWarden-16.html");
        } else {
            talk.open("CastleWarden-15.htm");
        }
    }

    private void enter(Click click) {
        final Player leader = click.player();
        final Npc warden = click.npc();
        final Location outside = new Location(leader);
        if (!dungeons.enter(leader, warden, ENTRANCE, _ -> mayBegin(click))) {
            return;
        }

        AGAIN_AT.get(warden.getId()).set(ClockBridge.wallMillis() + PAUSE.toMillis());
        for (Player member : parties.partyOf(leader)) {
            final QuestProgress progress = quests.of(member, getClass());
            // Who has won before and not been paid yet keeps that.
            if (progress.isAtStep(RESCUE_THE_INVESTIGATORS)) {
                progress.advanceQuietlyTo(INSIDE);
            }
        }

        final ReflectionScope<Defence> dungeon = dungeons.around(leader);
        dungeon.of(leader).setOutside(outside);
        final int run = leader.getInstanceId();
        dungeon.timers(leader).after(UNTIL_THE_FIRST_WAVE, () -> {
            // Nobody may be inside at this moment, so the waves hang on the first who comes.
            final Npc knight = dungeon.spawnGroup(run, INVESTIGATORS).getFirst();
            sendBosses(knight, 0);
        });
        click.open("CastleWarden-13.html", Map.of("clan", leader.getClan().getName()));
    }

    private boolean mayBegin(Click click) {
        final Refusal refusal = refusalAtTheGate(click.player(), click.npc());
        if (refusal != null) {
            click.open(refusal.page(), refusal.values());
        }
        return refusal == null;
    }

    /** @return {@code null} when the party may enter */
    private Refusal refusalAtTheGate(Player player, Npc warden) {
        final Castle castle = warden.getCastle();
        if (castle == null) {
            return Refusal.of("CastleWarden-03.html");
        }
        if (!contracts.hasAny(castle.getResidenceId())) {
            return Refusal.of("CastleWarden-13a.html");
        }
        if (!quests.of(player, getClass()).isStarted()) {
            return refusalWithoutTheQuest(player, castle);
        }
        if (player.getParty() == null) {
            return Refusal.of("CastleWarden-09.html");
        }
        if (!parties.leadsParty(player)) {
            return new Refusal(
                    "CastleWarden-10.html",
                    Map.of("leader", player.getParty().getLeader().getName()));
        }
        for (Player member : parties.partyOf(player)) {
            final String page = pageAgainst(member, player, castle);
            if (page != null) {
                return new Refusal(page, Map.of("player", member.getName()));
            }
        }
        return AGAIN_AT.get(warden.getId()).get() > ClockBridge.wallMillis()
                ? Refusal.of("CastleWarden-18.html")
                : null;
    }

    private static Refusal refusalWithoutTheQuest(Player player, Castle castle) {
        if (!holds(player, castle)) {
            return Refusal.of("CastleWarden-08.html");
        }
        return Refusal.of(player.getLevel() >= MIN_LEVEL ? "CastleWarden-06.htm" : "CastleWarden-07.html");
    }

    /** @return {@code null} for a member who may enter */
    private String pageAgainst(Player member, Player leader, Castle castle) {
        if (!quests.of(member, getClass()).isStarted()) {
            return "CastleWarden-12.html";
        }
        if (!holds(member, castle)) {
            return "CastleWarden-11.html";
        }
        return LocationUtil.checkIfInRange(REACH_OF_THE_LEADER, leader, member, true) ? null : "CastleWarden-17.html";
    }

    private void sendBosses(Npc knight, int wave) {
        final ReflectionScope<Defence> dungeon = dungeons.around(knight);
        if (dungeon.of(knight).getStage() == Stage.LOST) {
            return;
        }

        dungeon.spawnGroup(knight, BOSSES_OF_THE_WAVES.get(wave));
        final TimerScope timers = dungeon.timers(knight);
        timers.after(UNTIL_THE_FOLLOWERS, () -> sendFollowers(knight, wave));
        if (!isLast(wave)) {
            timers.after(UNTIL_THE_NEXT_WAVE, () -> sendBosses(knight, wave + 1));
        }
    }

    private void sendFollowers(Npc knight, int wave) {
        final ReflectionScope<Defence> dungeon = dungeons.around(knight);
        final Defence defence = dungeon.of(knight);
        if (defence.getStage() != Stage.LOST) {
            dungeon.spawnGroup(knight, FOLLOWERS_OF_THE_WAVES.get(wave));
            defence.setStage(isLast(wave) ? Stage.LAST_WAVE : Stage.UNDER_ATTACK);
        }
    }

    private static boolean isLast(int wave) {
        return wave == (BOSSES_OF_THE_WAVES.size() - 1);
    }

    private void invaderDied(Npc invader) {
        dungeons.around(invader).timers(invader).after(UNTIL_A_DEATH_COUNTS, () -> winWhenAllAreDead(invader));
    }

    private void winWhenAllAreDead(Npc invader) {
        final ReflectionScope<Defence> dungeon = dungeons.around(invader);
        final Defence defence = dungeon.of(invader);
        if ((defence.getStage() != Stage.LAST_WAVE) || (dungeon.countAlive(invader, INVADERS) > 0)) {
            return;
        }

        defence.setStage(Stage.WON);
        dungeon.endIn(invader, TIME_TO_LEAVE);
        investigators.thank(invader, dungeon);
        for (Player fighter : dungeons.fightersBeside(invader)) {
            final QuestProgress progress = quests.of(fighter, getClass());
            if (progress.isAtStep(INSIDE)) {
                progress.advanceQuietlyTo(INVESTIGATORS_ARE_SAFE);
            }
        }
    }

    private void greet(Talk talk) {
        final Stage stage = dungeons.around(talk.npc()).of(talk.npc()).getStage();
        switch (stage) {
            case QUIET -> talk.open("Victim-01.html");
            case UNDER_ATTACK, LAST_WAVE, LOST -> talk.open("Victim-02.html");
            case WON -> talk.open("Victim-03.html");
        }
    }

    private void leave(Talk talk) {
        final ReflectionScope<Defence> dungeon = dungeons.around(talk.npc());
        dungeon.leave(talk.player(), dungeon.of(talk.npc()).getOutside());
    }
}
