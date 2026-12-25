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
package app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter.Hunt.Leader;
import app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter.Hunt.Prey;
import app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter.HunterRequest.Rank;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * The Song of the Hunter (335)
 * @author Zoey76
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q00335_TheSongOfTheHunter implements Script {
    // NPCs
    private static final int GREY = 30744;
    private static final int TOR = 30745;
    private static final int CYBELLIN = 30746;

    // Items, all of the quest from the first number to the last one, and the dagger
    private static final int CYBELLINS_DAGGER = 3471;
    private static final int FIRST_ITEM = 3692;
    private static final int LAST_ITEM = 3810;
    private static final int LAUREL_LEAF_PIN = 3694;
    private static final int CYBELLINS_REQUEST = 3697;
    /** By their purity, from 1 to 10. */
    private static final int[] BLOOD_CRYSTALS = {3698, 3699, 3700, 3701, 3702, 3703, 3704, 3705, 3706, 3707};

    private static final int BROKEN_BLOOD_CRYSTAL = 3708;

    // Monsters
    private static final int GREMLIN_FILCHER = 27149;
    /** Whose blood the crystal takes. */
    private static final Set<Integer> LIZARDMEN = Set.of(
            20578, // Leto Lizardman Archer
            20579, // Leto Lizardman Soldier
            20581, // Leto Lizardman Shaman
            20582, // Leto Lizardman Overlord
            20641, // Harit Lizardman Grunt
            20642, // Harit Lizardman Archer
            20643); // Harit Lizardman Warrior

    private static final int HEIGHT_OF_A_LEADER = 20;
    private static final Duration STAY_OF_A_LEADER = Duration.ofMinutes(10);

    // Rewards
    private static final int PINS_FOR_A_FAREWELL_GIFT = 20;
    private static final int FAREWELL_GIFT = 20_000;
    private static final int PAY_FOR_PURITY_2 = 3_400;

    // Misc
    private static final int MIN_LEVEL = 35;
    private static final int LEVEL_OF_THE_SECOND_CIRCLE = 45;
    private static final int TASKS_NEEDED = 3;
    private static final int PERCENT_OF_A_PURER_CRYSTAL = 60;
    private static final int FIRST_LUCKY_PURITY = 7;
    private static final int PINS_FOR_RANK_A = 4;
    private static final int PERCENT_OF_RANK_B = 20;
    private static final int LISTS_FOR_ONE_OF_RANK_A = 20;

    // Steps
    private static final int TEST_OF_THE_GUILD = 1;
    private static final int FIRST_CIRCLE_MEMBER = 2;
    private static final int SECOND_CIRCLE_MEMBER = 3;

    /** The papers of the requests on the list of Tor, 0 before it is drawn. */
    private static final List<QuestCounter> OFFERS = IntStream.rangeClosed(1, 5)
            .mapToObj(place -> QuestCounter.named("offer" + place))
            .toList();

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    /** Kept on each leader: who has brought it on. */
    private final ScriptState<CalledNpc> leaders = ScriptState.of(CalledNpc.class, CalledNpc::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 335).items(questItems());

        registerGrey(quest);
        registerTor(quest);
        registerCybellin(quest);
        registerTheHunts(quest);
    }

    private static int[] questItems() {
        return IntStream.concat(IntStream.of(CYBELLINS_DAGGER), IntStream.rangeClosed(FIRST_ITEM, LAST_ITEM))
                .toArray();
    }

    private void registerGrey(QuestRegistration quest) {
        quest.start(GREY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30744-01.htm")
                .offer("30744-02.htm")
                .accept("30744-03.htm", click -> {
                    items.give(click.player(), LicenseTrial.FIRST.instructions(), 1);
                    click.open("30744-03.htm");
                });
        quest.giveAgain(items, GREY, LicenseTrial.FIRST.instructions(), TEST_OF_THE_GUILD);
        quest.giveAgain(items, GREY, LicenseTrial.FIRST.license(), FIRST_CIRCLE_MEMBER);
        quest.giveAgain(items, GREY, LicenseTrial.SECOND.license(), SECOND_CIRCLE_MEMBER);

        quest.talk(GREY).atStep(TEST_OF_THE_GUILD).run(this::judgeTheFirstTest);
        quest.link(
                        GREY,
                        "30744-04.html",
                        "30744-04a.html",
                        "30744-04b.html",
                        "30744-04c.html",
                        "30744-04d.html",
                        "30744-04e.html",
                        "30744-04f.html")
                .atStep(TEST_OF_THE_GUILD)
                .open();

        quest.talk(GREY).atStep(FIRST_CIRCLE_MEMBER).run(this::welcomeAMemberOfTheFirstCircle);
        quest.link(GREY, "30744-07.html", "30744-07a.html", "30744-07b.html", "30744-08.html", "30744-08a.html")
                .atStep(FIRST_CIRCLE_MEMBER)
                .open();
        quest.link(GREY, "30744-09.html").atStep(FIRST_CIRCLE_MEMBER).run(this::beginTheSecondTest);
        quest.link(
                        GREY,
                        "30744-10.html",
                        "30744-10a.html",
                        "30744-10b.html",
                        "30744-10c.html",
                        "30744-10d.html",
                        "30744-10e.html",
                        "30744-10f.html")
                .atStep(FIRST_CIRCLE_MEMBER)
                .open();

        quest.talk(GREY).atStep(SECOND_CIRCLE_MEMBER).open("30744-14.html");
        quest.link(GREY, "30744-14.html", "30744-14a.html")
                .atStep(SECOND_CIRCLE_MEMBER)
                .open();
        quest.link(GREY, "30744-15.html", "30744-18.html")
                .atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .open();
        quest.link(GREY, "30744-16.html")
                .atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .run(this::leaveTheGuild);
    }

    private void registerTor(QuestRegistration quest) {
        quest.talk(TOR).atStep(TEST_OF_THE_GUILD).open("30745-01a.html");
        quest.talk(TOR).atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER).run(this::reportToTor);
        quest.link(TOR, "30745-02.html")
                .atStep(FIRST_CIRCLE_MEMBER)
                .run(click -> click.open(isTakingTheSecondTest(click.player()) ? "30745-03.html" : "30745-02.html"));
        quest.link(TOR, "30745-04.html").atStep(SECOND_CIRCLE_MEMBER).open();
        quest.link(TOR, "30745-05a.html", "30745-05c.html", "30745-09.html")
                .atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .open();
        quest.link(TOR, "30745-05b.html")
                .atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .run(this::giveTheRequestUp);
        quest.link(TOR, "LIST_1").atStep(FIRST_CIRCLE_MEMBER).run(this::showTheList);
        quest.link(TOR, "LIST_2").atStep(SECOND_CIRCLE_MEMBER).run(this::showTheList);
        for (int i = 0; i < OFFERS.size(); i++) {
            final int place = i;
            quest.link(TOR, "REQUEST_" + (place + 1))
                    .atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                    .run(click -> takeTheRequest(click, place));
        }
    }

    private static List<HunterRequest> circleOf(QuestProgress progress) {
        return progress.isAtStep(FIRST_CIRCLE_MEMBER) ? HunterRequest.FIRST_CIRCLE : HunterRequest.SECOND_CIRCLE;
    }

    private void registerCybellin(QuestRegistration quest) {
        quest.talk(CYBELLIN).atStep(TEST_OF_THE_GUILD).open("30746-01.html");
        quest.talk(CYBELLIN).atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER).run(this::showTheCrystal);
        quest.link(CYBELLIN, "30746-03.html")
                .atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .run(this::takeACrystal);
        quest.link(CYBELLIN, "30746-03a.html")
                .atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .open();
        quest.link(CYBELLIN, "30746-06.html")
                .atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .run(this::sellTheCrystal);
        quest.link(CYBELLIN, "30746-07.html")
                .atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .run(click -> {
                    lendTheDagger(click.player());
                    click.open("30746-07.html");
                });
        quest.link(CYBELLIN, "30746-10.html")
                .atStep(FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .run(this::leaveCybellin);
    }

    private void registerTheHunts(QuestRegistration quest) {
        final Set<Integer> monsters = new TreeSet<>(LIZARDMEN);
        final Set<Integer> called = new TreeSet<>();
        allHunts().forEach(hunt -> {
            hunt.prey().forEach(prey -> monsters.add(prey.monster()));
            if (hunt.leader() != null) {
                monsters.addAll(hunt.leader().followers());
                called.add(hunt.leader().monster());
            }
        });

        monsters.forEach(monster -> quest.kill(monster)
                .atStep(TEST_OF_THE_GUILD, FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .byRandomMember(member -> isAfter(member, monster))
                .run(this::hunt));
        called.forEach(leader -> quest.kill(leader)
                .atStep(TEST_OF_THE_GUILD, FIRST_CIRCLE_MEMBER, SECOND_CIRCLE_MEMBER)
                .byEveryMember()
                .run(this::defeatALeader));
    }

    private static Stream<Hunt> allHunts() {
        return Stream.of(
                        LicenseTrial.FIRST.hunts().stream(),
                        LicenseTrial.SECOND.hunts().stream(),
                        HunterRequest.all().map(HunterRequest::hunt))
                .flatMap(hunts -> hunts);
    }

    private void judgeTheFirstTest(QuestTalk talk) {
        if (!hasPassed(talk.player(), LicenseTrial.FIRST)) {
            talk.open("30744-05.html");
            return;
        }

        award(talk, LicenseTrial.FIRST);
        talk.progress().advanceTo(FIRST_CIRCLE_MEMBER);
        talk.open("30744-06.html");
    }

    private void welcomeAMemberOfTheFirstCircle(QuestTalk talk) {
        final Player player = talk.player();
        if (!isTakingTheSecondTest(player)) {
            talk.open(player.getLevel() < LEVEL_OF_THE_SECOND_CIRCLE ? "30744-07.html" : "30744-08.html");
        } else if (!hasPassed(player, LicenseTrial.SECOND)) {
            talk.open("30744-11.html");
        } else {
            award(talk, LicenseTrial.SECOND);
            items.takeAll(player, LicenseTrial.FIRST.license());
            forgetTheList(talk.progress());
            talk.progress().advanceTo(SECOND_CIRCLE_MEMBER);
            talk.open("30744-12.html");
        }
    }

    private boolean hasPassed(Player player, LicenseTrial trial) {
        return trial.tasks().stream()
                        .filter(task -> task.stream().allMatch(hunt -> isDone(player, hunt)))
                        .count()
                >= TASKS_NEEDED;
    }

    private void award(QuestTalk talk, LicenseTrial trial) {
        final Player player = talk.player();
        items.takeAll(player, trial.hunts().stream().mapToInt(Hunt::trophy).toArray());
        items.takeAll(player, trial.instructions());
        items.give(player, trial.license(), 1);
    }

    private boolean isTakingTheSecondTest(Player player) {
        return items.has(player, LicenseTrial.SECOND.instructions());
    }

    private void beginTheSecondTest(QuestClick click) {
        final Player player = click.player();
        if ((player.getLevel() < LEVEL_OF_THE_SECOND_CIRCLE) || isTakingTheSecondTest(player)) {
            click.openNothingHere();
        } else if (requestOf(player).isPresent()) {
            click.open("30744-09a.html");
        } else {
            items.give(player, LicenseTrial.SECOND.instructions(), 1);
            click.open("30744-09.html");
        }
    }

    private void leaveTheGuild(QuestClick click) {
        final Player player = click.player();
        // The end of the quest takes the pins.
        final boolean hasServedWell = items.count(player, LAUREL_LEAF_PIN) >= PINS_FOR_A_FAREWELL_GIFT;
        click.progress().finishRepeatable();
        if (hasServedWell) {
            items.rewardAdena(player, FAREWELL_GIFT);
            click.open("30744-17.html");
        } else {
            click.open("30744-16.html");
        }
    }

    private Optional<HunterRequest> requestOf(Player player) {
        return HunterRequest.all()
                .filter(request -> items.has(player, request.paper()))
                .findFirst();
    }

    private void reportToTor(QuestTalk talk) {
        final Player player = talk.player();
        final Optional<HunterRequest> request = requestOf(player);
        final boolean isInTheFirstCircle = talk.progress().isAtStep(FIRST_CIRCLE_MEMBER);
        if (request.isPresent()) {
            if (isDone(player, request.get().hunt())) {
                payFor(request.get(), talk);
                talk.open(isInTheFirstCircle ? "30745-06a.html" : "30745-06b.html");
            } else {
                talk.open("30745-05.html");
            }
        } else if (isInTheFirstCircle) {
            talk.open(player.getLevel() < LEVEL_OF_THE_SECOND_CIRCLE ? "30745-01b.html" : "30745-03a.html");
        } else {
            talk.open("30745-03b.html");
        }
    }

    private void payFor(HunterRequest request, QuestTalk talk) {
        final Player player = talk.player();
        items.takeAll(player, request.paper(), request.hunt().trophy());
        items.give(player, LAUREL_LEAF_PIN, 1);
        items.rewardAdena(player, request.adena());
        quests.playMilestone(player);
        forgetTheList(talk.progress());
    }

    private void giveTheRequestUp(QuestClick click) {
        final Player player = click.player();
        if (requestOf(player).isEmpty()) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, LAUREL_LEAF_PIN);
        HunterRequest.all()
                .forEach(request ->
                        items.takeAll(player, request.paper(), request.hunt().trophy()));
        click.open("30745-05b.html");
    }

    private void showTheList(QuestClick click) {
        final Player player = click.player();
        if (isTakingTheSecondTest(player)) {
            click.open("30745-03.html");
            return;
        }
        if (requestOf(player).isPresent()) {
            click.openNothingHere();
            return;
        }

        List<HunterRequest> offered = offeredTo(click.progress());
        if (offered.isEmpty()) {
            offered = drawTheList(circleOf(click.progress()), items.count(player, LAUREL_LEAF_PIN));
            for (int place = 0; place < OFFERS.size(); place++) {
                click.progress().set(OFFERS.get(place), offered.get(place).paper());
            }
        }

        final Map<String, String> places = new HashMap<>();
        for (int place = 0; place < offered.size(); place++) {
            places.put("line" + (place + 1), offered.get(place).line());
        }
        click.open("30745-16.html", places);
    }

    /** Empty until the list is drawn. */
    private static List<HunterRequest> offeredTo(QuestProgress progress) {
        final List<HunterRequest> circle = circleOf(progress);
        return OFFERS.stream()
                .map(progress::get)
                .flatMap(paper -> circle.stream().filter(request -> request.paper() == paper))
                .toList();
    }

    private static void forgetTheList(QuestProgress progress) {
        OFFERS.forEach(offer -> progress.set(offer, 0));
    }

    /** Until no request stands twice on it. */
    private static List<HunterRequest> drawTheList(List<HunterRequest> circle, long pins) {
        List<HunterRequest> drawn;
        do {
            drawn = drawFive(circle, pins);
        } while (new HashSet<>(drawn).size() < drawn.size());
        return drawn;
    }

    private static List<HunterRequest> drawFive(List<HunterRequest> circle, long pins) {
        final List<HunterRequest> ordinary = HunterRequest.ofRank(circle, Rank.C);
        final int half = ordinary.size() / 2;
        final boolean isOneOfRankB = (pins > 0) && happens(PERCENT_OF_RANK_B);
        final boolean isOneOfRankA =
                (pins >= PINS_FOR_RANK_A) && (ClockBridge.random().nextInt(LISTS_FOR_ONE_OF_RANK_A) == 0);
        final boolean isOneOfEachHalf =
                isOneOfRankB || (pins >= PINS_FOR_RANK_A) || (circle == HunterRequest.SECOND_CIRCLE);
        return List.of(
                oneOf(isOneOfRankB ? HunterRequest.ofRank(circle, Rank.B) : ordinary),
                oneOf(isOneOfRankA ? HunterRequest.ofRank(circle, Rank.A) : ordinary),
                oneOf(isOneOfEachHalf ? ordinary.subList(0, half) : ordinary),
                oneOf(isOneOfEachHalf ? ordinary.subList(half, ordinary.size()) : ordinary),
                oneOf(ordinary));
    }

    private static HunterRequest oneOf(List<HunterRequest> requests) {
        return requests.get(ClockBridge.random().nextInt(requests.size()));
    }

    private static boolean happens(int percent) {
        return ClockBridge.random().nextInt(100) < percent;
    }

    private void takeTheRequest(QuestClick click, int place) {
        final Player player = click.player();
        final List<HunterRequest> offered = offeredTo(click.progress());
        if (offered.isEmpty()
                || isTakingTheSecondTest(player)
                || requestOf(player).isPresent()) {
            click.openNothingHere();
            return;
        }

        final HunterRequest request = offered.get(place);
        items.give(player, request.paper(), 1);
        click.open(request.page());
    }

    /** The purity of the crystal the player has, 0 for none. */
    private int purityOf(Player player) {
        return IntStream.rangeClosed(1, BLOOD_CRYSTALS.length)
                .filter(purity -> items.has(player, BLOOD_CRYSTALS[purity - 1]))
                .findFirst()
                .orElse(0);
    }

    private void showTheCrystal(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.has(player, CYBELLINS_REQUEST)) {
            talk.open("30746-02.html");
            return;
        }

        final int purity = purityOf(player);
        if (purity == 1) {
            talk.open("30746-04.html");
        } else if (purity == BLOOD_CRYSTALS.length) {
            payForTheCrystal(player, purity);
            talk.open("30746-05a.html");
        } else if (purity > 1) {
            talk.open("30746-05.html");
        } else if (items.has(player, BROKEN_BLOOD_CRYSTAL)) {
            items.takeAll(player, BROKEN_BLOOD_CRYSTAL);
            talk.open("30746-09.html");
        } else {
            talk.open("30746-08.html");
        }
    }

    private void takeACrystal(QuestClick click) {
        final Player player = click.player();
        lendTheDagger(player);
        if (!items.has(player, CYBELLINS_REQUEST)) {
            items.give(player, CYBELLINS_REQUEST, 1);
        }
        if (purityOf(player) == 0) {
            items.give(player, BLOOD_CRYSTALS[0], 1);
        }
        items.takeAll(player, BROKEN_BLOOD_CRYSTAL);
        click.open("30746-03.html");
    }

    /** No quest item in the data, so that it may lie in the warehouse; nobody can trade, sell or destroy it, though. */
    private void lendTheDagger(Player player) {
        if (!items.owns(player, CYBELLINS_DAGGER)) {
            items.give(player, CYBELLINS_DAGGER, 1);
        }
    }

    private void sellTheCrystal(QuestClick click) {
        final int purity = purityOf(click.player());
        if (purity < 2) {
            click.openNothingHere();
            return;
        }

        payForTheCrystal(click.player(), purity);
        click.open("30746-06.html");
    }

    /** Twice as much for each further level. */
    private void payForTheCrystal(Player player, int purity) {
        items.takeAll(player, BLOOD_CRYSTALS);
        items.rewardAdena(player, (long) PAY_FOR_PURITY_2 << (purity - 2));
    }

    private void leaveCybellin(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, CYBELLINS_REQUEST) || (purityOf(player) > 1)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, BLOOD_CRYSTALS[0], BROKEN_BLOOD_CRYSTAL, CYBELLINS_DAGGER, CYBELLINS_REQUEST);
        click.open("30746-10.html");
    }

    private boolean isDone(Player player, Hunt hunt) {
        return items.count(player, hunt.trophy()) >= hunt.needed();
    }

    /** What the player still lacks trophies for. */
    private List<Hunt> openHuntsOf(Player player) {
        final List<Hunt> hunts = new ArrayList<>();
        if (quests.of(player, getClass()).isAtStep(TEST_OF_THE_GUILD)) {
            hunts.addAll(LicenseTrial.FIRST.hunts());
        } else if (isTakingTheSecondTest(player)) {
            hunts.addAll(LicenseTrial.SECOND.hunts());
        }
        requestOf(player).map(HunterRequest::hunt).ifPresent(hunts::add);
        hunts.removeIf(hunt -> isDone(player, hunt));
        return hunts;
    }

    private boolean isAfter(Player player, int monster) {
        return (LIZARDMEN.contains(monster) && isAfterBlood(player))
                || openHuntsOf(player).stream()
                        .anyMatch(hunt -> hunt.preyOf(monster).isPresent() || hunt.isBroughtOnBy(monster));
    }

    private boolean isAfterBlood(Player player) {
        final Weapon weapon = player.getActiveWeaponItem();
        final int purity = purityOf(player);
        return (weapon != null)
                && (weapon.getId() == CYBELLINS_DAGGER)
                && items.has(player, CYBELLINS_REQUEST)
                && (purity > 0)
                && (purity < BLOOD_CRYSTALS.length);
    }

    private void hunt(QuestKill kill) {
        final Player player = kill.player();
        final int monster = kill.npc().getId();
        for (Hunt hunt : openHuntsOf(player)) {
            hunt.preyOf(monster).ifPresent(prey -> takeATrophy(kill, hunt, prey));
        }
        // Asked anew: who has the last trophy by now meets no leader. Of several leaders the first one missing comes.
        openHuntsOf(player).stream()
                .filter(hunt -> hunt.isBroughtOnBy(monster))
                .findFirst()
                .map(Hunt::leader)
                .filter(leader -> happens(leader.percent()))
                .ifPresent(leader -> bringOn(leader, kill));

        if (LIZARDMEN.contains(monster) && isAfterBlood(player)) {
            giveBloodToTheCrystal(player);
        }
    }

    private void takeATrophy(QuestKill kill, Hunt hunt, Prey prey) {
        final int more = (prey.percentOfOneMore() > 0) && happens(prey.percentOfOneMore()) ? 1 : 0;
        items.collect(kill.player(), kill.npc(), hunt.trophy(), prey.trophies() + more, hunt.needed(), prey.chance());
    }

    private void bringOn(Leader kind, QuestKill kill) {
        final Npc fallen = kill.npc();
        final Location place =
                new Location(fallen.getX(), fallen.getY(), fallen.getZ() + HEIGHT_OF_A_LEADER, fallen.getHeading());
        final Npc leader = spawns.spawn(kind.monster(), place, fallen.getInstanceId(), false, true);
        leaders.of(leader).set(leader, kill.player());
        timers.with(leader).after(STAY_OF_A_LEADER, () -> {
            // The kill is told a while after the death.
            if (!leader.isDead()) {
                spawns.despawn(leader);
            }
        });
        if (kind.monster() == GREMLIN_FILCHER) {
            speech.say(fallen, NpcStringId.SHOW_ME_THE_PRETTY_SPARKLING_THINGS_THEY_RE_ALL_MINE);
        }
    }

    private void defeatALeader(QuestKill kill) {
        final Player player = kill.player();
        final Npc leader = kill.npc();
        if (!leaders.of(leader).isCalledBy(player)) {
            return;
        }

        openHuntsOf(player).stream()
                .filter(hunt -> hunt.isLedBy(leader.getId()))
                .findFirst()
                .ifPresent(hunt -> {
                    items.collect(player, leader, hunt.trophy(), hunt.leader().trophies(), hunt.needed());
                    if (leader.getId() == GREMLIN_FILCHER) {
                        speech.say(leader, NpcStringId.PRETTY_GOOD);
                    }
                });
    }

    private void giveBloodToTheCrystal(Player player) {
        final int purity = purityOf(player);
        items.takeAll(player, BLOOD_CRYSTALS);
        if (!happens(PERCENT_OF_A_PURER_CRYSTAL)) {
            items.give(player, BROKEN_BLOOD_CRYSTAL, 1);
            return;
        }

        items.give(player, BLOOD_CRYSTALS[purity], 1);
        if (purity + 1 >= FIRST_LUCKY_PURITY) {
            player.tell(new SoundPlayed("ItemSound.quest_jackpot"));
        }
    }
}
