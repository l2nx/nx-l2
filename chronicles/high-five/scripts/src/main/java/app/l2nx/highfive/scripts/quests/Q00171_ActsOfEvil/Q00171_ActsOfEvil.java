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
package app.l2nx.highfive.scripts.quests.Q00171_ActsOfEvil;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Acts Of Evil (171)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00171_ActsOfEvil implements Script {
    // NPCs
    private static final int TRADER_ARODIN = 30207;
    private static final int GUARD_ALVAH = 30381;
    private static final int TYRA = 30420;
    private static final int NETI = 30425;
    private static final int TRADER_ROLENTO = 30437;
    private static final int TUREK_CHIEF_BURAI = 30617;

    // Items
    private static final int BLADE_MOLD = 4239;
    private static final int TYRAS_BILL = 4240;
    /** In the order in which they are found. */
    private static final int[] RANGERS_REPORTS = {4241, 4242, 4243, 4244};

    private static final int WEAPONS_TRADE_CONTRACT = 4245;
    private static final int ATTACK_DIRECTIVES = 4246;
    private static final int CERTIFICATE_OF_THE_SILVER_GUILD = 4247;
    private static final int ROLENTOS_CARGOBOX = 4248;
    private static final int OL_MAHUM_CAPTAINS_HEAD = 4249;
    private static final int MOLDS_NEEDED = 20;
    private static final int HEADS_NEEDED = 30;

    // Monsters
    /** The chance of a blade mold. */
    private static final Map<Integer, Double> TUREK_ORCS = Map.of(
            20496, 0.53, // Turek Orc Archer
            20497, 0.55, // Turek Orc Skirmisher
            20498, 0.51, // Turek Orc Supplier
            20499, 0.50); // Turek Orc Footman

    private static final int TUMRAN_BUGBEAR = 20062;
    private static final int TUMRAN_BUGBEAR_WARRIOR = 20064;
    private static final int OL_MAHUM_CAPTAIN = 20066;
    private static final int OL_MAHUM_GENERAL = 20438;

    // Quest Monster
    private static final int OL_MAHUM_SUPPORT_TROOP = 27190;
    private static final Duration TROOP_STAYS = Duration.ofSeconds(200);
    private static final int MOLDS_THAT_CALL_A_TROOP = 5;
    private static final int MOLDS_THAT_MAY_CALL_MORE = 10;
    private static final int PERCENT_OF_ANOTHER_TROOP = 25;

    // Misc
    private static final int MIN_LEVEL = 27;

    private static final int STOLEN_CARGO = 1;
    private static final int RECOVER_THE_CARGO = 2;
    private static final int BRING_THE_BILL = 3;
    private static final int REQUEST_FULFILLED = 4;
    private static final int FIND_THE_PATROL = 5;
    private static final int PROOF_OF_THE_ALLIANCE = 6;
    private static final int WHO_PULLS_THE_STRINGS = 7;
    private static final int IDENTITY_OF_THE_BETRAYER = 8;
    private static final int INVASION_PLAN = 9;
    private static final int PUNISH_THE_OL_MAHUMS = 10;
    private static final int INVASION_AVERTED = 11;

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Speech speech;
    private final NpcAi ai;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 171)
                .items(
                        BLADE_MOLD,
                        TYRAS_BILL,
                        RANGERS_REPORTS[0],
                        RANGERS_REPORTS[1],
                        RANGERS_REPORTS[2],
                        RANGERS_REPORTS[3],
                        WEAPONS_TRADE_CONTRACT,
                        ATTACK_DIRECTIVES,
                        CERTIFICATE_OF_THE_SILVER_GUILD,
                        ROLENTOS_CARGOBOX,
                        OL_MAHUM_CAPTAINS_HEAD);

        registerTheStolenCargo(quest);
        registerTheAlliance(quest);
        registerRolento(quest);
        registerBurai(quest);
        registerTheHunts(quest);
    }

    private void registerTheStolenCargo(QuestRegistration quest) {
        quest.start(GUARD_ALVAH)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30381-01.htm")
                .offer("30381-02.htm")
                .accept("30381-03.htm");
        quest.talk(GUARD_ALVAH).atStep(STOLEN_CARGO).open("30381-04.html");
        quest.talk(GUARD_ALVAH).atStep(RECOVER_THE_CARGO, BRING_THE_BILL).open("30381-05.html");

        quest.talk(TRADER_ARODIN).atStep(STOLEN_CARGO).run(talk -> {
            talk.progress().advanceTo(RECOVER_THE_CARGO);
            talk.open("30207-01.html");
        });
        quest.link(TRADER_ARODIN, "30207-01a.html").atStep(RECOVER_THE_CARGO).open();
        quest.talk(TRADER_ARODIN)
                .atStep(RECOVER_THE_CARGO)
                .run(talk -> talk.open(hasAllMolds(talk.player()) ? "30207-03.html" : "30207-02.html"));
        quest.talk(TRADER_ARODIN).atStep(BRING_THE_BILL).run(this::bringTheBill);
        quest.talk(TRADER_ARODIN)
                .atStep(
                        REQUEST_FULFILLED,
                        FIND_THE_PATROL,
                        PROOF_OF_THE_ALLIANCE,
                        WHO_PULLS_THE_STRINGS,
                        IDENTITY_OF_THE_BETRAYER,
                        INVASION_PLAN,
                        PUNISH_THE_OL_MAHUMS,
                        INVASION_AVERTED)
                .open("30207-05.html");

        quest.talk(TYRA).atStep(RECOVER_THE_CARGO).run(this::deliverTheMolds);
        quest.talk(TYRA).atStep(BRING_THE_BILL).open("30420-03.html");
        quest.giveAgain(items, TYRA, TYRAS_BILL, BRING_THE_BILL);
        quest.talk(TYRA)
                .atStep(
                        REQUEST_FULFILLED,
                        FIND_THE_PATROL,
                        PROOF_OF_THE_ALLIANCE,
                        WHO_PULLS_THE_STRINGS,
                        IDENTITY_OF_THE_BETRAYER,
                        INVASION_PLAN,
                        PUNISH_THE_OL_MAHUMS,
                        INVASION_AVERTED)
                .open("30420-04.html");
    }

    private void registerTheAlliance(QuestRegistration quest) {
        quest.talk(GUARD_ALVAH).atStep(REQUEST_FULFILLED).open("30381-06.html");
        quest.link(GUARD_ALVAH, "30381-07.html").atStep(REQUEST_FULFILLED).run(click -> {
            click.progress().advanceTo(FIND_THE_PATROL);
            click.open("30381-07.html");
        });
        quest.talk(GUARD_ALVAH).atStep(FIND_THE_PATROL).run(this::bringTheReports);
        quest.talk(GUARD_ALVAH)
                .atStep(PROOF_OF_THE_ALLIANCE)
                .run(talk -> talk.open(hasTheProof(talk.player()) ? "30381-11.html" : "30381-10.html"));
        quest.link(GUARD_ALVAH, "30381-12.html").atStep(PROOF_OF_THE_ALLIANCE).run(this::showTheContract);
        quest.talk(GUARD_ALVAH).atStep(WHO_PULLS_THE_STRINGS).open("30381-13.html");
        quest.talk(GUARD_ALVAH).atStep(IDENTITY_OF_THE_BETRAYER).open("30381-14.html");
        quest.talk(GUARD_ALVAH).atStep(INVASION_PLAN).open("30381-15.html");
        quest.talk(GUARD_ALVAH).atStep(PUNISH_THE_OL_MAHUMS).open("30381-16.html");
        quest.talk(GUARD_ALVAH).atStep(INVASION_AVERTED).run(this::reward);

        quest.talk(NETI).atStep(WHO_PULLS_THE_STRINGS).run(talk -> {
            talk.progress().advanceTo(IDENTITY_OF_THE_BETRAYER);
            talk.open("30425-01.html");
        });
        quest.talk(NETI).atStep(IDENTITY_OF_THE_BETRAYER).open("30425-02.html");
        quest.talk(NETI)
                .atStep(INVASION_PLAN, PUNISH_THE_OL_MAHUMS, INVASION_AVERTED)
                .open("30425-03.html");
    }

    private void registerRolento(QuestRegistration quest) {
        quest.talk(TRADER_ROLENTO).atStep(IDENTITY_OF_THE_BETRAYER).run(talk -> {
            if (items.has(talk.player(), WEAPONS_TRADE_CONTRACT)) {
                talk.open("30437-02.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(TRADER_ROLENTO, "30437-03.html")
                .atStep(IDENTITY_OF_THE_BETRAYER)
                .open();
        quest.link(TRADER_ROLENTO, "30437-04.html")
                .atStep(IDENTITY_OF_THE_BETRAYER)
                .run(this::hearThePlan);
        quest.talk(TRADER_ROLENTO).atStep(INVASION_PLAN).open("30437-05.html");
        quest.giveAgain(items, TRADER_ROLENTO, CERTIFICATE_OF_THE_SILVER_GUILD, INVASION_PLAN);
        quest.giveAgain(items, TRADER_ROLENTO, ROLENTOS_CARGOBOX, INVASION_PLAN);
        quest.talk(TRADER_ROLENTO)
                .atStep(PUNISH_THE_OL_MAHUMS, INVASION_AVERTED)
                .open("30437-06.html");
    }

    private void registerBurai(QuestRegistration quest) {
        quest.talk(TUREK_CHIEF_BURAI)
                .atStep(
                        STOLEN_CARGO,
                        RECOVER_THE_CARGO,
                        BRING_THE_BILL,
                        REQUEST_FULFILLED,
                        FIND_THE_PATROL,
                        PROOF_OF_THE_ALLIANCE,
                        WHO_PULLS_THE_STRINGS,
                        IDENTITY_OF_THE_BETRAYER)
                .open("30617-01.html");
        quest.talk(TUREK_CHIEF_BURAI)
                .atStep(INVASION_PLAN)
                .run(talk -> talk.open(isReadyForBurai(talk.player()) ? "30617-02.html" : "30617-01.html"));
        quest.link(TUREK_CHIEF_BURAI, "30617-03.html", "30617-04.html")
                .atStep(INVASION_PLAN)
                .open();
        quest.link(TUREK_CHIEF_BURAI, "30617-05.html").atStep(INVASION_PLAN).run(this::revealTheBetrayal);
        quest.talk(TUREK_CHIEF_BURAI).atStep(PUNISH_THE_OL_MAHUMS).run(this::bringTheHeads);
        quest.talk(TUREK_CHIEF_BURAI).atStep(INVASION_AVERTED).open("30617-08.html");
    }

    private void registerTheHunts(QuestRegistration quest) {
        TUREK_ORCS.forEach((orc, chance) ->
                quest.kill(orc).atStep(RECOVER_THE_CARGO).byKiller().run(kill -> recoverAMold(kill, chance)));
        quest.kill(TUMRAN_BUGBEAR, TUMRAN_BUGBEAR_WARRIOR)
                .atStep(FIND_THE_PATROL)
                .byKiller()
                .run(this::findAReport);
        // Also after the proof was shown, for who has lost a paper before it is handed over.
        quest.kill(OL_MAHUM_GENERAL)
                .atStep(PROOF_OF_THE_ALLIANCE, WHO_PULLS_THE_STRINGS, IDENTITY_OF_THE_BETRAYER, INVASION_PLAN)
                .byKiller()
                .run(this::findTheProof);
        quest.kill(OL_MAHUM_CAPTAIN)
                .atStep(PUNISH_THE_OL_MAHUMS)
                .byKiller()
                .run(kill -> items.collect(kill.player(), kill.npc(), OL_MAHUM_CAPTAINS_HEAD, 1, HEADS_NEEDED, 0.5));
    }

    private boolean hasAllMolds(Player player) {
        return items.count(player, BLADE_MOLD) >= MOLDS_NEEDED;
    }

    private boolean hasTheProof(Player player) {
        return items.hasAll(player, WEAPONS_TRADE_CONTRACT, ATTACK_DIRECTIVES);
    }

    private boolean isReadyForBurai(Player player) {
        return items.hasAll(player, ATTACK_DIRECTIVES, CERTIFICATE_OF_THE_SILVER_GUILD, ROLENTOS_CARGOBOX);
    }

    private void recoverAMold(QuestKill kill, double chance) {
        final Player player = kill.player();
        if (hasAllMolds(player)) {
            return;
        }

        items.collect(player, kill.npc(), BLADE_MOLD, 1, MOLDS_NEEDED, chance);
        final long molds = items.count(player, BLADE_MOLD);
        if ((molds == MOLDS_THAT_CALL_A_TROOP)
                || ((molds >= MOLDS_THAT_MAY_CALL_MORE)
                        && (ClockBridge.random().nextInt(100) < PERCENT_OF_ANOTHER_TROOP))) {
            callATroop(player, kill.npc());
        }
    }

    private void callATroop(Player player, Npc near) {
        final Npc troop = spawns.spawnNear(OL_MAHUM_SUPPORT_TROOP, near.getLocation());
        ai.attack(troop, player);
        timers.with(troop).after(TROOP_STAYS, () -> {
            if (!troop.isDead()) {
                speech.say(troop, NpcStringId.YOU_SHOULD_CONSIDER_GOING_BACK);
                spawns.despawn(troop);
            }
        });
    }

    /** The first one is certain, the others come one after the other. */
    private void findAReport(QuestKill kill) {
        final Player player = kill.player();
        Arrays.stream(RANGERS_REPORTS)
                .filter(report -> !items.has(player, report))
                .findFirst()
                .ifPresent(report ->
                        items.collect(player, kill.npc(), report, 1, 1, report == RANGERS_REPORTS[0] ? 1 : 0.2));
    }

    /** Both papers lie together. */
    private void findTheProof(QuestKill kill) {
        final Player player = kill.player();
        if (kill.progress().isAtStep(INVASION_PLAN) || items.has(player, WEAPONS_TRADE_CONTRACT)) {
            items.collect(player, kill.npc(), ATTACK_DIRECTIVES, 1, 1, 0.1);
        } else if (items.collect(player, kill.npc(), WEAPONS_TRADE_CONTRACT, 1, 1, 0.1)) {
            items.collect(player, kill.npc(), ATTACK_DIRECTIVES, 1, 1, 1, 1, false);
        }
    }

    private void deliverTheMolds(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasAllMolds(player)) {
            talk.open("30420-01.html");
            return;
        }

        items.takeAll(player, BLADE_MOLD);
        items.give(player, TYRAS_BILL, 1);
        talk.progress().advanceTo(BRING_THE_BILL);
        talk.open("30420-02.html");
    }

    private void bringTheBill(QuestTalk talk) {
        if (!items.take(talk.player(), TYRAS_BILL, 1)) {
            // It sends the player to Tyra, who writes another one.
            talk.open("30207-03.html");
            return;
        }

        talk.progress().advanceTo(REQUEST_FULFILLED);
        talk.open("30207-04.html");
    }

    private void bringTheReports(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.hasAll(player, RANGERS_REPORTS)) {
            talk.open("30381-08.html");
            return;
        }

        items.takeAll(player, RANGERS_REPORTS);
        talk.progress().advanceTo(PROOF_OF_THE_ALLIANCE);
        talk.open("30381-09.html");
    }

    private void showTheContract(QuestClick click) {
        if (!hasTheProof(click.player())) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(WHO_PULLS_THE_STRINGS);
        click.open("30381-12.html");
    }

    private void hearThePlan(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, WEAPONS_TRADE_CONTRACT, 1)) {
            click.openNothingHere();
            return;
        }

        items.give(player, CERTIFICATE_OF_THE_SILVER_GUILD, 1);
        items.give(player, ROLENTOS_CARGOBOX, 1);
        click.progress().advanceTo(INVASION_PLAN);
        click.open("30437-04.html");
    }

    private void revealTheBetrayal(QuestClick click) {
        final Player player = click.player();
        if (!isReadyForBurai(player)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, ATTACK_DIRECTIVES, CERTIFICATE_OF_THE_SILVER_GUILD, ROLENTOS_CARGOBOX);
        click.progress().advanceTo(PUNISH_THE_OL_MAHUMS);
        click.open("30617-05.html");
    }

    private void bringTheHeads(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, OL_MAHUM_CAPTAINS_HEAD) < HEADS_NEEDED) {
            talk.open("30617-06.html");
            return;
        }

        items.takeAll(player, OL_MAHUM_CAPTAINS_HEAD);
        items.rewardAdena(player, 8_000);
        talk.progress().advanceTo(INVASION_AVERTED);
        talk.open("30617-07.html");
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 95_000);
        quests.rewardExperience(talk.player(), 159_820, 9_182);
        talk.progress().finish();
        talk.open("30381-17.html");
    }
}
