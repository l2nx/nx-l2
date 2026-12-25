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
package app.l2nx.highfive.scripts.quests.Q00417_PathOfTheScavenger;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.LoneFight;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Path Of The Scavenger (417)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00417_PathOfTheScavenger implements Script {
    // NPCs
    private static final int WAREHOUSE_KEEPER_RAUT = 30316;
    private static final int TRADER_SHARI = 30517;
    private static final int TRADER_MION = 30519;
    private static final int COLLECTOR_PIPI = 30524;
    private static final int HEAD_BLACKSMITH_BRONK = 30525;
    private static final int PRIEST_OF_THE_EARTH_ZIMENF = 30538;
    private static final int MASTER_TOMA = 30556;
    private static final int TORAI = 30557;
    private static final int WAREHOUSE_CHIEF_YASENI = 31958;

    // Items
    private static final int PIPPIS_LETTER_OF_RECOMMENDATION = 1643;
    private static final int ROUTS_TELEPORT_SCROLL = 1644;
    private static final int SUCCUBUS_UNDIES = 1645;
    private static final int MIONS_LETTER = 1646;
    private static final int BRONKS_INGOT = 1647;
    private static final int SHARIS_AXE = 1648;
    private static final int ZIMENFS_POTION = 1649;
    private static final int BRONKS_PAY = 1650;
    private static final int SHARIS_PAY = 1651;
    private static final int ZIMENFS_PAY = 1652;
    private static final int BEAR_PICTURE = 1653;
    private static final int TARANTULA_PICTURE = 1654;
    private static final int HONEY_JAR = 1655;
    private static final int BEAD = 1656;
    private static final int BEAD_PARCEL = 1657;
    private static final int BEAD_PARCEL2 = 8543;

    // Reward
    private static final int RING_OF_RAVEN = 1642;

    // Monsters
    private static final int HUNTER_TARANTULA = 20403;
    private static final int PLUNDER_TARANTULA = 20508;
    private static final int HUNTER_BEAR = 20777;
    private static final int HONEY_BEAR = 27058;

    // Misc
    private static final int MIN_LEVEL = 18;
    private static final int JARS = 5;
    private static final int BEADS = 20;

    /** With this many the customers tell the player that Mion takes advantage of them. */
    private static final int DELIVERIES_OF_A_FOOL = 3;

    /** With this many Mion has heard of her brother. */
    private static final int DELIVERIES_OF_A_SERVANT = 5;

    private static final int REFUSALS_MION_LAUGHS_AT = 2;
    private static final int PERCENT_FOR_EACH_HUNTER_BEAR = 20;
    private static final Duration STAY_OF_A_HONEY_BEAR = Duration.ofMinutes(10);

    // Steps
    private static final int MEET_MION = 1;
    private static final int HELP_MION = 2;
    private static final int STAND_UP_TO_MION = 3;
    private static final int MEET_TOMA = 4;
    private static final int GATHER_HONEY = 5;
    private static final int BRING_THE_HONEY = 6;
    private static final int GATHER_BEADS = 7;
    private static final int BRING_THE_BEADS = 8;
    private static final int PAY_RAUT = 9;
    private static final int FIND_TORAI = 10;
    private static final int RETURN_TO_RAUT = 11;
    private static final int MEET_YASENI = 12;

    private static final QuestCounter DELIVERIES = QuestCounter.named("deliveries");

    /** How often the player has said no to Mion. */
    private static final QuestCounter REFUSALS = QuestCounter.named("refusals");

    /** Hunter bears killed since the last honey bear: each makes the next one more likely. */
    private static final QuestCounter HUNTER_BEARS = QuestCounter.named("hunterBears");

    private static final List<Customer> CUSTOMERS = List.of(
            Customer.builder()
                    .npc(PRIEST_OF_THE_EARTH_ZIMENF)
                    .goods(ZIMENFS_POTION)
                    .pay(ZIMENFS_PAY)
                    .errandPage("30519-02.html")
                    .thanksPage("30538-01.html")
                    .pityPage("30538-02.html")
                    .paidPage("30538-03.html")
                    .build(),
            Customer.builder()
                    .npc(TRADER_SHARI)
                    .goods(SHARIS_AXE)
                    .pay(SHARIS_PAY)
                    .errandPage("30519-03.html")
                    .thanksPage("30517-01.html")
                    .pityPage("30517-02.html")
                    .paidPage("30517-03.html")
                    .build(),
            Customer.builder()
                    .npc(HEAD_BLACKSMITH_BRONK)
                    .goods(BRONKS_INGOT)
                    .pay(BRONKS_PAY)
                    .errandPage("30519-04.html")
                    .thanksPage("30525-01.html")
                    .pityPage("30525-02.html")
                    .paidPage("30525-03.html")
                    .build());

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<LoneFight> bearFights = ScriptState.of(LoneFight.class, LoneFight::new);
    private final ScriptState<FirstBlow> tarantulas = ScriptState.of(FirstBlow.class, FirstBlow::new);

    /** Whose the honey bear is. */
    private final ScriptState<CalledNpc> honeyBears = ScriptState.of(CalledNpc.class, CalledNpc::new);

    /**
     * Mion sends the player to them with goods, and they pay.
     *
     * @param pityPage for a player who has let themselves be used too often
     * @param paidPage for a player who still has their pay
     */
    @Builder(toBuilder = true)
    private record Customer(
            int npc, int goods, int pay, String errandPage, String thanksPage, String pityPage, String paidPage) {}

    /** A tarantula belongs to who strikes it first, others may help. */
    private static final class FirstBlow {
        /** 0 before it. */
        private int strikerId;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 417)
                .items(
                        PIPPIS_LETTER_OF_RECOMMENDATION,
                        ROUTS_TELEPORT_SCROLL,
                        SUCCUBUS_UNDIES,
                        MIONS_LETTER,
                        BRONKS_INGOT,
                        SHARIS_AXE,
                        ZIMENFS_POTION,
                        BRONKS_PAY,
                        SHARIS_PAY,
                        ZIMENFS_PAY,
                        BEAR_PICTURE,
                        TARANTULA_PICTURE,
                        HONEY_JAR,
                        BEAD,
                        BEAD_PARCEL,
                        BEAD_PARCEL2);

        registerPipi(quest);
        registerMion(quest);
        CUSTOMERS.forEach(customer ->
                quest.talk(customer.npc()).atStep(HELP_MION, STAND_UP_TO_MION).run(talk -> deliver(talk, customer)));
        registerToma(quest);
        registerRaut(quest);
        registerTorai(quest);
        registerYaseni(quest);
        registerTheHunts(on, quest);
    }

    private void registerPipi(QuestRegistration quest) {
        quest.start(COLLECTOR_PIPI)
                .offer("30524-01.htm")
                .requires(click -> click.player().getPlayerClass() != PlayerClass.SCAVENGER, "30524-02a.htm")
                .requires(click -> click.player().getPlayerClass() == PlayerClass.DWARVEN_FIGHTER, "30524-08.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30524-02.htm")
                .requires(click -> !items.has(click.player(), RING_OF_RAVEN), "30524-04.htm")
                .pages("30524-03.html")
                .accept("ACCEPT", click -> {
                    items.give(click.player(), PIPPIS_LETTER_OF_RECOMMENDATION, 1);
                    click.open("30524-05.htm");
                });
        quest.talkAfterwards(COLLECTOR_PIPI, player -> items.has(player, RING_OF_RAVEN))
                .open("30524-04.htm");
        quest.talk(COLLECTOR_PIPI)
                .atAnyStep()
                .run(talk -> talk.open(
                        items.has(talk.player(), PIPPIS_LETTER_OF_RECOMMENDATION) ? "30524-06.html" : "30524-07.html"));
        quest.giveAgain(items, COLLECTOR_PIPI, PIPPIS_LETTER_OF_RECOMMENDATION, MEET_MION);
    }

    private void registerMion(QuestRegistration quest) {
        quest.talk(TRADER_MION).atStep(MEET_MION).run(talk -> {
            if (items.has(talk.player(), PIPPIS_LETTER_OF_RECOMMENDATION)) {
                talk.progress().advanceTo(HELP_MION);
                talk.open("30519-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.talk(TRADER_MION).atStep(HELP_MION, STAND_UP_TO_MION).run(this::askMionForHerBrother);
        quest.link(TRADER_MION, "reply_1", "reply_4")
                .atStep(HELP_MION, STAND_UP_TO_MION)
                .run(this::takeAnErrand);
        quest.link(TRADER_MION, "30519-06.html")
                .atStep(HELP_MION, STAND_UP_TO_MION)
                .open();
        quest.link(TRADER_MION, "reply_2")
                .atStep(HELP_MION, STAND_UP_TO_MION)
                .run(click -> click.open(ClockBridge.random().nextInt(2) == 0 ? "30519-06.html" : "30519-11.html"));
        quest.link(TRADER_MION, "30519-07.html", "reply_3")
                .atStep(HELP_MION, STAND_UP_TO_MION)
                .run(this::refuseAnErrand);
        quest.talk(TRADER_MION).atStep(MEET_TOMA).open("30519-13.html");
        quest.giveAgain(items, TRADER_MION, MIONS_LETTER, MEET_TOMA);
        quest.talk(TRADER_MION)
                .atStep(
                        GATHER_HONEY,
                        BRING_THE_HONEY,
                        GATHER_BEADS,
                        BRING_THE_BEADS,
                        PAY_RAUT,
                        FIND_TORAI,
                        RETURN_TO_RAUT,
                        MEET_YASENI)
                .open("30519-14.html");
    }

    private void registerToma(QuestRegistration quest) {
        quest.talk(MASTER_TOMA).atStep(MEET_TOMA).run(talk -> {
            if (items.take(talk.player(), MIONS_LETTER, 1)) {
                items.give(talk.player(), BEAR_PICTURE, 1);
                talk.progress().advanceTo(GATHER_HONEY);
                talk.open("30556-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.talk(MASTER_TOMA).atStep(GATHER_HONEY, BRING_THE_HONEY).run(this::bringTheHoney);
        quest.talk(MASTER_TOMA)
                .atStep(GATHER_BEADS, BRING_THE_BEADS)
                .run(talk -> talk.open(items.count(talk.player(), BEAD) >= BEADS ? "30556-05a.html" : "30556-04.html"));
        quest.link(MASTER_TOMA, "30556-05b.html")
                .atStep(GATHER_BEADS, BRING_THE_BEADS)
                .run(click -> packTheBeads(click, BEAD_PARCEL, PAY_RAUT, "30556-05b.html"));
        quest.link(MASTER_TOMA, "30556-06b.html")
                .atStep(GATHER_BEADS, BRING_THE_BEADS)
                .run(click -> packTheBeads(click, BEAD_PARCEL2, MEET_YASENI, "30556-06b.html"));
        quest.talk(MASTER_TOMA).atStep(PAY_RAUT).open("30556-06a.html");
        quest.giveAgain(items, MASTER_TOMA, BEAD_PARCEL, PAY_RAUT);
        quest.talk(MASTER_TOMA).atStep(FIND_TORAI, RETURN_TO_RAUT).open("30556-07.html");
        quest.talk(MASTER_TOMA).atStep(MEET_YASENI).open("30556-06c.html");
        quest.giveAgain(items, MASTER_TOMA, BEAD_PARCEL2, MEET_YASENI);
    }

    private void registerRaut(QuestRegistration quest) {
        quest.talk(WAREHOUSE_KEEPER_RAUT).atStep(PAY_RAUT).run(talk -> {
            if (items.has(talk.player(), BEAD_PARCEL)) {
                talk.open("30316-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(WAREHOUSE_KEEPER_RAUT, "30316-02.html")
                .atStep(PAY_RAUT)
                .run(click -> hearOfTheNephew(click, "30316-02.html"));
        quest.link(WAREHOUSE_KEEPER_RAUT, "30316-03.html")
                .atStep(PAY_RAUT)
                .run(click -> hearOfTheNephew(click, "30316-03.html"));
        quest.talk(WAREHOUSE_KEEPER_RAUT).atStep(FIND_TORAI).open("30316-04.html");
        quest.giveAgain(items, WAREHOUSE_KEEPER_RAUT, ROUTS_TELEPORT_SCROLL, FIND_TORAI);
        quest.talk(WAREHOUSE_KEEPER_RAUT).atStep(RETURN_TO_RAUT).run(talk -> {
            if (items.has(talk.player(), SUCCUBUS_UNDIES)) {
                rewardByHalf(talk.player(), talk.progress());
                talk.open("30316-05.html");
            } else {
                talk.openNothingHere();
            }
        });
    }

    private void registerTorai(QuestRegistration quest) {
        quest.talk(TORAI).atStep(FIND_TORAI).run(talk -> {
            if (items.has(talk.player(), ROUTS_TELEPORT_SCROLL)) {
                talk.open("30557-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(TORAI, "30557-02.html").atStep(FIND_TORAI).open();
        quest.link(TORAI, "30557-03.html").atStep(FIND_TORAI).run(this::sendTheNephewHome);
        quest.talk(TORAI).atStep(RETURN_TO_RAUT).open("30557-03.html");
        quest.giveAgain(items, TORAI, SUCCUBUS_UNDIES, RETURN_TO_RAUT);
    }

    private void registerYaseni(QuestRegistration quest) {
        quest.talk(WAREHOUSE_CHIEF_YASENI).atStep(MEET_YASENI).run(talk -> {
            if (items.has(talk.player(), BEAD_PARCEL2)) {
                talk.open("31958-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(WAREHOUSE_CHIEF_YASENI, "31958-02.html").atStep(MEET_YASENI).run(click -> {
            if (items.has(click.player(), BEAD_PARCEL2)) {
                rewardInFull(click.player(), click.progress());
                click.open("31958-02.html");
            } else {
                click.openNothingHere();
            }
        });
    }

    private void registerTheHunts(ScriptRegistration on, QuestRegistration quest) {
        on.npc(HUNTER_BEAR).attack(hit -> {
            if (isOnTheQuest(hit)) {
                bearFights.of(hit.npc()).strike(hit.player(), true);
            }
        });
        quest.kill(HUNTER_BEAR).atStep(GATHER_HONEY, BRING_THE_HONEY).byKiller().run(this::attractAHoneyBear);
        quest.kill(HONEY_BEAR)
                .atStep(GATHER_HONEY, BRING_THE_HONEY)
                .byEveryMember()
                .run(this::takeTheHoney);

        on.npc(HUNTER_TARANTULA, PLUNDER_TARANTULA).attack(hit -> {
            final FirstBlow blow = tarantulas.of(hit.npc());
            if ((blow.strikerId == 0) && isOnTheQuest(hit)) {
                blow.strikerId = hit.player().getObjectId();
            }
        });
        quest.kill(HUNTER_TARANTULA, PLUNDER_TARANTULA)
                .atStep(GATHER_BEADS, BRING_THE_BEADS)
                .byKiller()
                .run(this::takeABead);
    }

    private boolean isOnTheQuest(Attack hit) {
        return quests.of(hit.player(), getClass()).isStarted();
    }

    private void askMionForHerBrother(QuestTalk talk) {
        final Player player = talk.player();
        if (goodsOf(player).isPresent()) {
            talk.open(talk.progress().get(REFUSALS) == 0 ? "30519-05.html" : "30519-08.html");
            return;
        }

        final Optional<Integer> pay = CUSTOMERS.stream()
                .map(Customer::pay)
                .filter(each -> items.has(player, each))
                .findFirst();
        if (pay.isEmpty()) {
            // Not yet on an errand, or its goods or the pay are lost.
            talk.open("30519-01.html");
        } else if (talk.progress().get(DELIVERIES) < DELIVERIES_OF_A_SERVANT) {
            talk.open("30519-12.html");
        } else {
            items.takeAll(player, pay.get());
            learnWhereTomaIs(player, talk.progress());
            talk.open("30519-15.html");
        }
    }

    private Optional<Integer> goodsOf(Player player) {
        return CUSTOMERS.stream()
                .map(Customer::goods)
                .filter(each -> items.has(player, each))
                .findFirst();
    }

    private void learnWhereTomaIs(Player player, QuestProgress progress) {
        items.give(player, MIONS_LETTER, 1);
        progress.advanceTo(MEET_TOMA);
    }

    private void takeAnErrand(QuestClick click) {
        final Player player = click.player();
        if (goodsOf(player).isPresent()) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, PIPPIS_LETTER_OF_RECOMMENDATION, ZIMENFS_PAY, SHARIS_PAY, BRONKS_PAY);
        final Customer customer = CUSTOMERS.get(ClockBridge.random().nextInt(CUSTOMERS.size()));
        items.give(player, customer.goods(), 1);
        click.open(customer.errandPage());
    }

    /** Mion gives in once the player knows better and does not let her keep them. */
    private void refuseAnErrand(QuestClick click) {
        final Player player = click.player();
        final QuestProgress progress = click.progress();
        final Optional<Integer> goods = goodsOf(player);
        final int refusals = progress.get(REFUSALS);
        if (goods.isEmpty()) {
            click.openNothingHere();
        } else if (refusals < REFUSALS_MION_LAUGHS_AT) {
            progress.set(REFUSALS, refusals + 1);
            click.open("30519-07.html");
        } else if (!progress.isAtStep(STAND_UP_TO_MION)) {
            click.open("30519-07.html");
        } else if (refusals == REFUSALS_MION_LAUGHS_AT) {
            progress.set(REFUSALS, refusals + 1);
            click.open("30519-09.html");
        } else {
            items.takeAll(player, goods.get());
            learnWhereTomaIs(player, progress);
            click.open("30519-10.html");
        }
    }

    private void deliver(QuestTalk talk, Customer customer) {
        final Player player = talk.player();
        if (!items.take(player, customer.goods(), 1)) {
            if (items.has(player, customer.pay())) {
                talk.open(customer.paidPage());
            } else {
                talk.openNothingHere();
            }
            return;
        }

        items.give(player, customer.pay(), 1);
        final int deliveries = talk.progress().get(DELIVERIES) + 1;
        talk.progress().set(DELIVERIES, deliveries);
        if (deliveries < DELIVERIES_OF_A_FOOL) {
            talk.open(customer.thanksPage());
        } else {
            talk.progress().advanceTo(STAND_UP_TO_MION);
            talk.open(customer.pityPage());
        }
    }

    private void attractAHoneyBear(QuestKill kill) {
        final Player player = kill.player();
        if (!bearFights.of(kill.npc()).isWonBy(player) || (items.count(player, HONEY_JAR) >= JARS)) {
            return;
        }

        final int killed = kill.progress().get(HUNTER_BEARS);
        if (ClockBridge.random().nextInt(100) >= (PERCENT_FOR_EACH_HUNTER_BEAR * killed)) {
            kill.progress().set(HUNTER_BEARS, killed + 1);
            return;
        }

        kill.progress().set(HUNTER_BEARS, 0);
        final Npc bear = spawns.summonNear(HONEY_BEAR, kill.npc().getLocation());
        honeyBears.of(bear).set(bear, player);
        timers.with(bear).after(STAY_OF_A_HONEY_BEAR, () -> {
            // The kill is told a while after the death.
            if (!bear.isDead()) {
                spawns.despawn(bear);
            }
        });
    }

    private void takeTheHoney(QuestKill kill) {
        if (honeyBears.of(kill.npc()).isCalledBy(kill.player())
                && isSpoiledFor(kill)
                && items.collect(kill.player(), kill.npc(), HONEY_JAR, 1, JARS)) {
            kill.progress().advanceQuietlyTo(BRING_THE_HONEY);
        }
    }

    private void takeABead(QuestKill kill) {
        if ((tarantulas.of(kill.npc()).strikerId == kill.player().getObjectId())
                && isSpoiledFor(kill)
                && items.collect(kill.player(), kill.npc(), BEAD, 1, BEADS)) {
            kill.progress().advanceQuietlyTo(BRING_THE_BEADS);
        }
    }

    /** By the player or their party, as for the sweeper. */
    private static boolean isSpoiledFor(QuestKill kill) {
        return (kill.npc() instanceof Attackable monster) && monster.isSpoiledFor(kill.player());
    }

    private void bringTheHoney(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, HONEY_JAR, JARS)) {
            talk.open("30556-02.html");
            return;
        }

        items.takeAll(player, BEAR_PICTURE);
        items.give(player, TARANTULA_PICTURE, 1);
        talk.progress().advanceTo(GATHER_BEADS);
        talk.open("30556-03.html");
    }

    private void packTheBeads(QuestClick click, int parcel, int nextStep, String page) {
        final Player player = click.player();
        if (!items.take(player, BEAD, BEADS)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, TARANTULA_PICTURE);
        items.give(player, parcel, 1);
        click.progress().advanceTo(nextStep);
        click.open(page);
    }

    private void hearOfTheNephew(QuestClick click, String page) {
        if (!items.take(click.player(), BEAD_PARCEL, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), ROUTS_TELEPORT_SCROLL, 1);
        click.progress().advanceTo(FIND_TORAI);
        click.open(page);
    }

    private void sendTheNephewHome(QuestClick click) {
        if (!items.take(click.player(), ROUTS_TELEPORT_SCROLL, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), SUCCUBUS_UNDIES, 1);
        click.progress().advanceTo(RETURN_TO_RAUT);
        click.open("30557-03.html");
        spawns.despawn(click.npc());
    }

    private void rewardInFull(Player player, QuestProgress progress) {
        items.rewardAdena(player, 163_800);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 320_534, 35_412);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 456_128, 42_110);
        } else {
            quests.rewardExperience(player, 591_724, 48_808);
        }
        pass(player, progress);
    }

    private void rewardByHalf(Player player, QuestProgress progress) {
        items.rewardAdena(player, 81_900);
        if (player.getLevel() >= 20) {
            quests.rewardExperience(player, 160_267, 17_706);
        } else if (player.getLevel() == 19) {
            quests.rewardExperience(player, 228_064, 21_055);
        } else {
            quests.rewardExperience(player, 295_862, 24_404);
        }
        pass(player, progress);
    }

    private void pass(Player player, QuestProgress progress) {
        items.give(player, RING_OF_RAVEN, 1);
        progress.finish();
        quests.celebrate(player);
    }
}
