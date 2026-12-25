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
package app.l2nx.highfive.scripts.quests.Q00726_LightWithinTheDarkness;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.Refusal;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.FortressDungeonPause;
import app.l2nx.highfive.scripts.quests.Q00727_HopeWithinTheDarkness.Q00727_HopeWithinTheDarkness;
import app.l2nx.highfive.scripts.quests.warden.DungeonRow;
import app.l2nx.highfive.scripts.quests.warden.FortressWardens;
import app.l2nx.highfive.scripts.quests.warden.Investigators;
import app.l2nx.highfive.scripts.quests.warden.WardenDungeons;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.Builder;

public final class Q00726_LightWithinTheDarkness implements Script {
    private static final int KNIGHTS_EPAULETTE = 9912;

    private static final int LAST_GUIDE = 25661;

    private static final List<Wave> WAVES = List.of(
            Wave.builder()
                    .line(NpcStringId.BEGIN_STAGE_1)
                    .guide(25659)
                    .guides(1)
                    .follower(25662)
                    .build(),
            Wave.builder()
                    .line(NpcStringId.BEGIN_STAGE_2)
                    .guide(25660)
                    .guides(1)
                    .follower(25663)
                    .build(),
            Wave.builder()
                    .line(NpcStringId.BEGIN_STAGE_3)
                    .guide(LAST_GUIDE)
                    .guides(Rescue.LAST_GUIDES)
                    .follower(25664)
                    .build());

    private static final int FOLLOWERS = 10;

    private static final Location ENTRANCE = new Location(48200, -12232, -9128);
    private static final Location INVADERS = new Location(50536, -12232, -9384, 32768);
    /** Of the knight, the ranger, the mage and the warrior. */
    private static final List<Location> INVESTIGATORS = List.of(
            new Location(49384, -12232, -9384),
            new Location(49192, -12232, -9384),
            new Location(49192, -12456, -9392),
            new Location(49192, -11992, -9392));

    // Steps
    private static final int RESCUE_THE_INVESTIGATORS = 1;
    private static final int INVESTIGATORS_ARE_SAFE = 2;

    // Misc
    private static final int FIRST_TEMPLATE = 89;
    private static final int MIN_LEVEL = 70;
    private static final int REACH_OF_THE_LEADER = 1_000;
    private static final int REACH_OF_THE_GUIDE = 1_000;
    private static final int EPAULETTES = 152;
    private static final Duration UNTIL_THE_FIRST_WAVE = Duration.ofSeconds(20);
    private static final Duration UNTIL_THE_NEXT_WAVE = Duration.ofMinutes(8);
    private static final Duration UNTIL_THE_VICTORY_COUNTS = Duration.ofMillis(2_500);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(6);
    private static final Duration LINE_STAYS = Duration.ofSeconds(3);

    private static final FortressWardens.Pages PAGES = FortressWardens.Pages.builder()
            .stranger("FortWarden-01a.htm")
            .undecided("FortWarden-07.htm")
            .bound("FortWarden-08.htm")
            .closed("FortWarden-09.htm")
            .alone("FortWarden-10.htm")
            .strangerInTheParty("FortWarden-11.htm")
            .build();

    private final Quests quests;
    private final Items items;
    private final Parties parties;
    private final Spawns spawns;
    private final Scenes scenes;
    private final FortressWardens wardens;
    private final Investigators investigators;

    private final WardenDungeons<Rescue> dungeons;

    @Builder(toBuilder = true)
    private record Wave(NpcStringId line, int guide, int guides, int follower) {}

    public Q00726_LightWithinTheDarkness(
            Reflections reflections,
            Quests quests,
            Items items,
            Parties parties,
            Spawns spawns,
            Scenes scenes,
            FortressWardens wardens,
            Investigators investigators) {
        this.quests = quests;
        this.items = items;
        this.parties = parties;
        this.spawns = spawns;
        this.scenes = scenes;
        this.wardens = wardens;
        this.investigators = investigators;
        final DungeonRow row = DungeonRow.builder()
                .wardens(FortressWardens.ALL)
                .firstTemplate(FIRST_TEMPLATE)
                .build();
        dungeons = new WardenDungeons<>(reflections, parties, row, Rescue.class, Rescue::new);
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 726);

        for (int warden : FortressWardens.ALL) {
            quest.start(warden)
                    .unless(this::refusalOf, PAGES.stranger(), PAGES.undecided(), PAGES.bound())
                    .requires(player -> !isOnTheOtherRescue(player), "FortWarden-01b.htm")
                    .requires(player -> player.getLevel() >= MIN_LEVEL, "FortWarden-00.htm")
                    .offer("FortWarden-01.htm")
                    .pages("FortWarden-02.htm", "FortWarden-03.htm")
                    .accept("FortWarden-04.htm");
            // The only page that leads into the dungeon, and back into it.
            quest.talk(warden).atStep(RESCUE_THE_INVESTIGATORS).run(talk -> openFor(talk, "FortWarden-04.htm"));
            quest.talk(warden).atStep(INVESTIGATORS_ARE_SAFE).run(talk -> openFor(talk, "FortWarden-06.htm"));
            quest.link(warden, "reward").atStep(INVESTIGATORS_ARE_SAFE).run(this::reward);
            on.npc(warden).link("Enter", this::enter);
        }

        investigators.register(on, dungeons, _ -> {});
        dungeons.npc(on, LAST_GUIDE).died(this::guideDied);
    }

    private Refusal refusalOf(Player player, Npc warden) {
        return wardens.refusalOf(player, warden, PAGES);
    }

    private boolean isOnTheOtherRescue(Player player) {
        return quests.of(player, Q00727_HopeWithinTheDarkness.class).isStarted();
    }

    private void openFor(QuestTalk talk, String page) {
        final Refusal refusal = refusalOf(talk.player(), talk.npc());
        if (refusal == null) {
            talk.open(page);
        } else {
            talk.open(refusal.page(), refusal.values());
        }
    }

    private void reward(QuestClick click) {
        final Refusal refusal = refusalOf(click.player(), click.npc());
        if (refusal == null) {
            items.give(click.player(), KNIGHTS_EPAULETTE, EPAULETTES);
            click.progress().finishRepeatable();
        } else {
            click.open(refusal.page(), refusal.values());
        }
    }

    private void enter(Click click) {
        final Player leader = click.player();
        if (!quests.of(leader, getClass()).isStarted()) {
            click.openNothingHere();
            return;
        }

        final boolean begun = dungeons.enter(
                leader,
                click.npc(),
                ENTRANCE,
                _ -> mayBegin(click),
                EntryRule.near(REACH_OF_THE_LEADER),
                EntryRule.fromLevel(MIN_LEVEL));
        if (begun) {
            FortressDungeonPause.begin(dungeons.templateOf(click.npc()));
            final int run = leader.getInstanceId();
            dungeons.around(leader).timers(leader).after(UNTIL_THE_FIRST_WAVE, () -> {
                final List<Npc> four = investigators.bring(INVESTIGATORS, run);
                four.forEach(investigator ->
                        dungeons.around(investigator).of(investigator).add(investigator));
                sendWave(run, 0);
            });
        }
    }

    private boolean mayBegin(Click click) {
        final Player player = click.player();
        final Refusal refusal = wardens.refusalAtTheGate(player, click.npc(), dungeons.templateOf(click.npc()), PAGES);
        if (refusal != null) {
            click.open(refusal.page(), refusal.values());
            return false;
        }
        if (!parties.leadsParty(player)) {
            player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            return false;
        }
        return true;
    }

    private void sendWave(int run, int number) {
        final Wave wave = WAVES.get(number);
        final Npc guide = send(wave.guide(), wave.guides(), run);
        send(wave.follower(), FOLLOWERS, run);

        final ReflectionScope<Rescue> dungeon = dungeons.around(guide);
        scenes.forPlayers(dungeon.playersInside(guide)).screenLine(wave.line(), LINE_STAYS);
        final int next = number + 1;
        if (next < WAVES.size()) {
            dungeon.timers(guide).after(UNTIL_THE_NEXT_WAVE, () -> sendWave(run, next));
        }
    }

    /** @return the last of them */
    private Npc send(int npcId, int count, int run) {
        Npc last = null;
        for (int i = 0; i < count; i++) {
            last = spawns.spawn(npcId, INVADERS, run);
            dungeons.around(last).of(last).add(last);
        }
        return last;
    }

    private void guideDied(Npc guide) {
        final ReflectionScope<Rescue> dungeon = dungeons.around(guide);
        final Rescue rescue = dungeon.of(guide);
        if (rescue.guideDied()) {
            dungeon.timers(guide).after(UNTIL_THE_VICTORY_COUNTS, () -> win(guide, rescue));
        }
    }

    private void win(Npc guide, Rescue rescue) {
        for (Player fighter : dungeons.fightersBeside(guide)) {
            final QuestProgress progress = quests.of(fighter, getClass());
            if (progress.isAtStep(RESCUE_THE_INVESTIGATORS)
                    && !fighter.isDead()
                    && fighter.isInsideRadius3D(guide, REACH_OF_THE_GUIDE)) {
                progress.advanceTo(INVESTIGATORS_ARE_SAFE);
            }
        }
        dungeons.around(guide).endIn(guide, TIME_TO_LEAVE);
        for (int handle : rescue.npcs()) {
            if ((World.findObject(handle) instanceof Npc npc) && !npc.isDead()) {
                spawns.despawn(npc);
            }
        }
    }
}
