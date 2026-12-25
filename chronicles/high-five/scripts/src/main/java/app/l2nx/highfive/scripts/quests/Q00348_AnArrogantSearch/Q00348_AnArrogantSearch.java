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
package app.l2nx.highfive.scripts.quests.Q00348_AnArrogantSearch;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.quest.PartyDraw;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.CalledNpcs;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * An Arrogant Search (348)
 * @author Adry_85
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q00348_AnArrogantSearch implements Script {
    // NPCs
    private static final int SIR_GUSTAV_ATHEBALDT = 30760;
    private static final int HARDIN = 30832;
    private static final int HANELLIN = 30864;
    private static final int IASON_HEINE = 30969;

    // Items
    private static final int GREATER_HEALING_POTION = 1061;
    private static final int ANTIDOTE = 1831;
    private static final int TITANS_POWERSTONE = 4287;
    private static final int WHITE_FABRIC = 4294;
    private static final int BLOODED_FABRIC = 4295;
    private static final int WHITE_FABRIC_OF_COMPANIONS = 4400;
    private static final int SHELL_OF_MONSTERS = 14857;

    // Monsters
    private static final int YINTZU = 20647;
    private static final int PALIOTE = 20648;
    private static final int PLATINUM_TRIBE_SHAMAN = 20828;
    private static final int PLATINUM_TRIBE_OVERLORD = 20829;
    private static final int GUARDIAN_ANGEL = 20830;
    private static final int SEAL_ANGEL_1 = 20831;
    private static final int SEAL_ANGEL_2 = 20860;

    // Misc
    private static final int MIN_LEVEL = 60;
    private static final int ANTIDOTES = 5;
    private static final int CLOTHS = 10;
    private static final double ANGEL_KILLER_FLEES = 0.3;
    private static final Duration GUARDIAN_STAYS = Duration.ofMinutes(10);

    // Blood for one cloth, and how much of it a monster has
    private static final int BLOOD_TO_MEET_THE_EMPEROR = 60_000;
    private static final int BLOOD_TO_MAKE_MONEY = 80_000;
    private static final int BLOOD_OF_AN_OVERLORD = 700;
    private static final int BLOOD_OF_A_SHAMAN = 600;
    /** A blow gives a tenth of what the death gives. */
    private static final int BLOWS_FOR_ONE_DEATH = 10;

    private static final int BLOOD_OF_ANGELS = 375;
    private static final int LEAST_BLOOD_OF_AN_ANGEL = 100;

    // Payments
    private static final int ADENA_TO_MEET_THE_EMPEROR = 49_000;
    private static final int ADENA_FOR_A_DELIVERY = 12_000;
    private static final int ADENA_FOR_TOO_FEW_CLOTHS = 4_000;
    private static final int ADENA_FOR_A_CLOTH = 1_000;

    private static final int HUNT_OF_LESSER_GIANTS = 2;
    private static final int SEARCH_BY_YOURSELF = 4;
    private static final int THREE_SACRED_RELICS = 5;
    private static final int RELICS_FOUND = 21;
    private static final int TIME_FOR_INVESTIGATION = 22;
    private static final int BLOOD_FOR_THE_EMPEROR = 24;
    private static final int BLOOD_FOR_MONEY = 25;
    private static final int ANGELS_BLOOD = 26;
    private static final int DELIVERY_OF_BLOOD = 27;
    private static final int WILL_NEW_BLOOD_BE_SPILLED = 28;
    private static final int BLOOD_CONTINUES_TO_BE_SPILT = 29;

    /** 1 once Hanellin has taken the proof of the hunt. */
    private static final QuestCounter STRENGTH_PROVEN = QuestCounter.named("strengthProven");

    /** Of {@link #TIME_FOR_INVESTIGATION}. */
    private static final QuestCounter INVESTIGATION = QuestCounter.named("investigation");

    private static final int FABRIC_IS_WOVEN = 1;
    private static final int PLATINUM_TRIBE_IS_EXPLAINED = 2;

    /** On the one cloth for the Angelic Vortex. */
    private static final QuestCounter PLATINUM_BLOOD = QuestCounter.named("platinumBlood");

    /** What Hanellin tells after {@link #BLOOD_FOR_MONEY}. */
    private static final QuestCounter SECRET = QuestCounter.named("hanellinsSecret");

    private static final int FABRIC_IS_SOAKED = 1;
    private static final int WORK_IS_PAID = 2;
    private static final int ANGELS_ARE_EXPLAINED = 3;

    /** On the cloth that is being soaked. */
    private static final QuestCounter ANGEL_BLOOD = QuestCounter.named("angelBlood");

    /** Who has ordered the blood of angels, served in any order. */
    private enum Buyer {
        GUSTAV(SIR_GUSTAV_ATHEBALDT, 3, "gustavIsServed", "30760-01.html", "30760-02.html", "30760-03.html"),
        HARDIN(Q00348_AnArrogantSearch.HARDIN, 1, "hardinIsServed", "30832-01.html", "30832-02.html", "30832-03.html"),
        IASON(IASON_HEINE, 6, "iasonIsServed", "30969-01.html", "30969-02.html", "30969-03.html");

        private final int npcId;
        private final int cloths;
        private final QuestCounter isServed;
        private final String thanks;
        private final String tooFew;
        private final String afterwards;

        Buyer(int npcId, int cloths, String counter, String thanks, String tooFew, String afterwards) {
            this.npcId = npcId;
            this.cloths = cloths;
            isServed = QuestCounter.named(counter);
            this.thanks = thanks;
            this.tooFew = tooFew;
            this.afterwards = afterwards;
        }

        private static List<Buyer> waiting(QuestProgress progress) {
            return Arrays.stream(values())
                    .filter(buyer -> progress.get(buyer.isServed) == 0)
                    .toList();
        }
    }

    /** A guardian speaks at the first blow only. */
    private static final class Voice {
        private boolean used;
    }

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Speech speech;

    /** Who has called a guardian. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    /** The guardians that have come to an ark or to the corpse. */
    private final ScriptState<CalledNpcs> guardians = ScriptState.of(CalledNpcs.class, CalledNpcs::new);

    private final ScriptState<Voice> voices = ScriptState.of(Voice.class, Voice::new);

    @Override
    public void register(ScriptRegistration on) {
        // The blooded fabric is not among them: the player keeps it for the Angelic Vortex.
        final QuestRegistration quest = quests.define(on, 348)
                .items(
                        SHELL_OF_MONSTERS,
                        TITANS_POWERSTONE,
                        Relic.BLOOD.letter(),
                        Relic.BOOK.letter(),
                        Relic.BOUGH.letter(),
                        Relic.BLOOD.key(),
                        Relic.BOOK.key(),
                        Relic.BOUGH.key(),
                        WHITE_FABRIC,
                        Relic.BOOK.itemId(),
                        Relic.BLOOD.itemId(),
                        Relic.BOUGH.itemId(),
                        WHITE_FABRIC_OF_COMPANIONS);

        registerTheProofOfStrength(quest);
        registerTheRelics(on, quest);
        registerTheInvestigation(quest);
        registerTheBloodOfThePlatinumTribe(on, quest);
        registerTheBloodOfAngels(quest);
        registerTheDelivery(quest);
    }

    private void registerTheProofOfStrength(QuestRegistration quest) {
        quest.start(HANELLIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30864-05.html")
                .offer("30864-01.htm")
                .pages("30864-02.htm", "30864-03.htm")
                .accept("30864-04.htm", click -> {
                    click.progress().advanceQuietlyTo(HUNT_OF_LESSER_GIANTS);
                    click.open("30864-04.htm");
                });
        quest.kill(YINTZU, PALIOTE)
                .atStep(HUNT_OF_LESSER_GIANTS)
                .byRandomMember(this::needsAProof)
                .run(kill -> items.giveQuestItem(kill.player(), SHELL_OF_MONSTERS, 1));
        quest.talk(HANELLIN).atStep(HUNT_OF_LESSER_GIANTS).run(this::showTheProof);
        quest.link(HANELLIN, "30864-08.html").atStep(HUNT_OF_LESSER_GIANTS).run(this::decideToSearchAlone);
    }

    private void registerTheRelics(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(HANELLIN).atStep(SEARCH_BY_YOURSELF).run(talk -> {
            takeTheLetters(talk.player());
            talk.progress().advanceTo(THREE_SACRED_RELICS);
            talk.open("30864-09.html");
        });
        quest.link(HANELLIN, "30864-09.html").atStep(SEARCH_BY_YOURSELF).run(click -> {
            takeTheLetters(click.player());
            click.progress().advanceQuietlyTo(THREE_SACRED_RELICS);
            click.open("30864-09.html");
        });
        quest.link(HANELLIN, "30864-10.html", "30864-11.html", "30864-12.html")
                .atStep(THREE_SACRED_RELICS)
                .open();
        quest.talk(HANELLIN)
                .atStep(THREE_SACRED_RELICS)
                .run(talk -> talk.open(Relic.arksOpened(talk.progress()) == 0 ? "30864-16.html" : "30864-20.html"));
        quest.talk(HANELLIN).atStep(RELICS_FOUND).run(this::bringTheRelics);

        for (Relic relic : Relic.ALL) {
            quest.giveAgain(
                    items,
                    HANELLIN,
                    relic.letter(),
                    progress -> progress.get(relic.search()) == Relic.LETTER_NOT_READ,
                    THREE_SACRED_RELICS);
            quest.talk(relic.keeper()).atStep(THREE_SACRED_RELICS).run(talk -> visitTheKeeper(talk, relic));
            quest.talk(relic.keeper()).atStep(RELICS_FOUND).open(relic.thanks());
            quest.talk(relic.ark()).atStep(THREE_SACRED_RELICS).run(talk -> tryTheArk(talk, relic));
            quest.talk(relic.ark()).atStep(RELICS_FOUND).open(relic.arkIsEmpty());
        }
        quest.link(Relic.BLOOD.keeper(), "30144-02.html")
                .atStep(THREE_SACRED_RELICS)
                .open();
        quest.link(Relic.BOOK.keeper(), "31001-02.html")
                .atStep(THREE_SACRED_RELICS)
                .open();
        quest.link(Relic.BOUGH.keeper(), "30645-02.html")
                .atStep(THREE_SACRED_RELICS)
                .open();

        for (Relic relic : List.of(Relic.BOOK, Relic.BOUGH)) {
            on.npc(relic.guardian()).attack(hit -> cryOut(hit.npc(), relic.whenStruck()));
            quest.kill(relic.guardian())
                    .atStep(THREE_SACRED_RELICS)
                    .byEveryMember()
                    .run(kill -> takeTheKey(kill, relic));
        }

        quest.talk(Relic.BLOOD.lair()).atStep(THREE_SACRED_RELICS).run(this::searchTheCorpse);
        quest.talk(Relic.BLOOD.lair()).atStep(RELICS_FOUND).open("30980-01.html");
        on.npc(Relic.BLOOD.guardian()).attack(this::strikeTheAngelKiller);
    }

    private void registerTheInvestigation(QuestRegistration quest) {
        quest.talk(HANELLIN).atStep(TIME_FOR_INVESTIGATION).run(this::askForTheResult);
        quest.link(HANELLIN, "30864-25.html").atStep(TIME_FOR_INVESTIGATION).open();
        quest.link(HANELLIN, "30864-26.html").atStep(TIME_FOR_INVESTIGATION).run(this::hearOfThePlatinumTribe);
        quest.link(HANELLIN, "30864-27.html")
                .atStep(TIME_FOR_INVESTIGATION)
                .run(click -> whenThePlatinumTribeIsExplained(click, () -> click.open("30864-28.html")));
        quest.link(HANELLIN, "30864-29.html")
                .atStep(TIME_FOR_INVESTIGATION)
                .run(click -> whenThePlatinumTribeIsExplained(click, () -> {
                    items.rewardAdena(click.player(), ADENA_TO_MEET_THE_EMPEROR);
                    click.progress().advanceQuietlyTo(BLOOD_FOR_THE_EMPEROR);
                    click.open("30864-29.html");
                }));
        quest.link(HANELLIN, "30864-30.html")
                .atStep(TIME_FOR_INVESTIGATION)
                .run(click -> whenThePlatinumTribeIsExplained(click, () -> {
                    click.progress().advanceQuietlyTo(BLOOD_FOR_MONEY);
                    click.open("30864-30.html");
                }));
        quest.giveAgain(
                items,
                HANELLIN,
                WHITE_FABRIC,
                Q00348_AnArrogantSearch::hasACleanCloth,
                TIME_FOR_INVESTIGATION,
                BLOOD_FOR_THE_EMPEROR,
                BLOOD_FOR_MONEY);
    }

    private void registerTheBloodOfThePlatinumTribe(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(HANELLIN).atStep(BLOOD_FOR_THE_EMPEROR).open("30864-31.html");
        quest.talk(HANELLIN).atStep(BLOOD_FOR_MONEY).run(this::askForTheSecret);
        quest.link(HANELLIN, "30864-43.html").atStep(BLOOD_FOR_MONEY).run(this::hearOfTheAngels);
        quest.link(HANELLIN, "30864-44.html").atStep(BLOOD_FOR_MONEY).run(this::agreeToHuntAngels);

        registerAPlatinumMonster(on, quest, PLATINUM_TRIBE_SHAMAN, BLOOD_OF_A_SHAMAN);
        registerAPlatinumMonster(on, quest, PLATINUM_TRIBE_OVERLORD, BLOOD_OF_AN_OVERLORD);
    }

    /** Each blow counts as well, for one of the party like the death. */
    private void registerAPlatinumMonster(ScriptRegistration on, QuestRegistration quest, int monster, int blood) {
        on.npc(monster).attack(hit -> {
            final Player drawn = PartyDraw.draw(hit.player(), hit.npc(), this::isSoakingInPlatinumBlood);
            if (drawn != null) {
                soakInPlatinumBlood(drawn, blood / BLOWS_FOR_ONE_DEATH);
            }
        });
        quest.kill(monster)
                .atStep(BLOOD_FOR_THE_EMPEROR, BLOOD_FOR_MONEY)
                .byRandomMember(this::isSoakingInPlatinumBlood)
                .run(kill -> soakInPlatinumBlood(kill.player(), blood));
    }

    private void registerTheBloodOfAngels(QuestRegistration quest) {
        quest.kill(GUARDIAN_ANGEL, SEAL_ANGEL_1, SEAL_ANGEL_2)
                .atStep(ANGELS_BLOOD, BLOOD_CONTINUES_TO_BE_SPILT)
                .byRandomMember(player -> items.has(player, WHITE_FABRIC))
                .run(this::soakInAngelBlood);
        quest.talk(HANELLIN).atStep(ANGELS_BLOOD, BLOOD_CONTINUES_TO_BE_SPILT).run(this::showTheCloths);
        quest.link(HANELLIN, "30864-47.html")
                .atStep(ANGELS_BLOOD, BLOOD_CONTINUES_TO_BE_SPILT)
                .run(this::agreeToDeliver);
    }

    private void registerTheDelivery(QuestRegistration quest) {
        for (Buyer buyer : Buyer.values()) {
            quest.talk(buyer.npcId).atStep(DELIVERY_OF_BLOOD).run(talk -> serve(talk, buyer));
            quest.talk(buyer.npcId).atStep(WILL_NEW_BLOOD_BE_SPILLED).open(buyer.afterwards);
        }
        quest.talk(HANELLIN).atStep(DELIVERY_OF_BLOOD).run(this::reportTheDelivery);
        quest.talk(HANELLIN).atStep(WILL_NEW_BLOOD_BE_SPILLED).open("30864-49.html");
        quest.link(HANELLIN, "30864-50.html").atStep(WILL_NEW_BLOOD_BE_SPILLED).run(this::goOn);
        quest.link(HANELLIN, "30864-51.html").atStep(WILL_NEW_BLOOD_BE_SPILLED).run(click -> {
            click.progress().finishRepeatable();
            click.open("30864-51.html");
        });
    }

    private boolean needsAProof(Player player) {
        return (quests.of(player, getClass()).get(STRENGTH_PROVEN) == 0) && !items.has(player, SHELL_OF_MONSTERS);
    }

    private void showTheProof(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, SHELL_OF_MONSTERS) || items.has(player, TITANS_POWERSTONE)) {
            items.takeAll(player, SHELL_OF_MONSTERS, TITANS_POWERSTONE);
            talk.progress().set(STRENGTH_PROVEN, 1);
        }
        talk.open(talk.progress().get(STRENGTH_PROVEN) == 0 ? "30864-06.html" : "30864-07.html");
    }

    private void decideToSearchAlone(QuestClick click) {
        if (click.progress().get(STRENGTH_PROVEN) == 0) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceQuietlyTo(SEARCH_BY_YOURSELF);
        click.open("30864-08.html");
    }

    private void takeTheLetters(Player player) {
        Relic.ALL.forEach(relic -> items.give(player, relic.letter(), 1));
    }

    private void visitTheKeeper(QuestTalk talk, Relic relic) {
        final Player player = talk.player();
        final QuestProgress progress = talk.progress();
        if (progress.get(relic.search()) == Relic.ARK_OPENED) {
            talk.open(relic.thanks());
        } else if (relic.isSought(progress)) {
            final boolean hasKey = items.has(player, relic.key());
            mark(player, hasKey ? relic.arkPlace() : relic.lairPlace());
            talk.open(hasKey ? relic.keyIsThere() : relic.stillSought());
        } else if (items.take(player, relic.letter(), 1)) {
            progress.set(relic.search(), Relic.GUARDIAN_SOUGHT);
            mark(player, relic.lairPlace());
            talk.open(relic.whereItIs());
        } else {
            talk.openNothingHere();
        }
    }

    private void tryTheArk(QuestTalk talk, Relic relic) {
        final Player player = talk.player();
        final QuestProgress progress = talk.progress();
        if (items.take(player, relic.key(), 1)) {
            items.give(player, relic.itemId(), 1);
            Radar.clear(player);
            progress.set(relic.search(), Relic.ARK_OPENED);
            if (Relic.arksOpened(progress) == Relic.ALL.size()) {
                progress.advanceTo(RELICS_FOUND);
            }
            talk.open(relic.arkOpens());
        } else if (progress.get(relic.search()) == Relic.ARK_OPENED) {
            talk.open(relic.arkIsEmpty());
        } else if (relic.isSought(progress)) {
            if (relic.isKeptByItsGuardian()) {
                callTheGuardian(talk, relic);
            }
            talk.open(relic.arkIsLocked());
        } else {
            talk.openNothingHere();
        }
    }

    private void searchTheCorpse(QuestTalk talk) {
        final Player player = talk.player();
        switch (talk.progress().get(Relic.BLOOD.search())) {
            case Relic.LETTER_NOT_READ -> talk.openNothingHere();
            case Relic.GUARDIAN_SOUGHT -> {
                Radar.clear(player);
                callTheGuardian(talk, Relic.BLOOD);
                talk.open("30980-02.html");
            }
            case Relic.GUARDIAN_BEATEN -> {
                if (items.has(player, Relic.BLOOD.key())) {
                    talk.open("30980-01.html");
                    return;
                }
                items.give(player, Relic.BLOOD.key(), 1);
                mark(player, Relic.BLOOD.arkPlace());
                talk.open("30980-03.html");
            }
            default -> talk.open("30980-01.html");
        }
    }

    private void callTheGuardian(QuestTalk talk, Relic relic) {
        final Player player = talk.player();
        final CalledNpcs called = guardians.of(talk.npc());
        if (called.isAnyThereFor(player)) {
            return;
        }

        quests.playMilestone(player);
        final Npc guardian = spawns.spawn(relic.guardian(), player.getLocation());
        called.add(guardian, player);
        calls.of(guardian).set(guardian, player);
        speech.say(guardian, relic.whenCalled());
        timers.with(guardian).after(GUARDIAN_STAYS, () -> leave(guardian));
    }

    /** The kill of a dead one is told a while after the death. */
    private void leave(Npc guardian) {
        if (!guardian.isDead()) {
            spawns.despawn(guardian);
        }
    }

    private void cryOut(Npc guardian, NpcStringId line) {
        final Voice voice = voices.of(guardian);
        if (!voice.used) {
            voice.used = true;
            speech.say(guardian, line);
        }
    }

    private void takeTheKey(QuestKill kill, Relic relic) {
        final Player player = kill.player();
        if (!calls.of(kill.npc()).isCalledBy(player)
                || !relic.isSought(kill.progress())
                || items.has(player, relic.key())) {
            return;
        }

        kill.progress().set(relic.search(), Relic.GUARDIAN_BEATEN);
        items.giveQuestItem(player, relic.key(), 1);
        speech.say(kill.npc(), relic.whenDead());
    }

    /** It flees from its caller, whoever of the party strikes it. */
    private void strikeTheAngelKiller(Attack hit) {
        final Npc angelKiller = hit.npc();
        if (angelKiller.getCurrentHp() >= (angelKiller.getMaxHp() * ANGEL_KILLER_FLEES)) {
            return;
        }

        final Player caller = PartyDraw.draw(hit.player(), angelKiller, calls.of(angelKiller)::isCalledBy);
        if (caller == null) {
            return;
        }

        final QuestProgress progress = quests.of(caller, getClass());
        if (!progress.isAtStep(THREE_SACRED_RELICS)
                || (progress.get(Relic.BLOOD.search()) != Relic.GUARDIAN_SOUGHT)) {
            return;
        }

        progress.set(Relic.BLOOD.search(), Relic.GUARDIAN_BEATEN);
        mark(caller, Relic.BLOOD.lairPlace());
        if (!angelKiller.isDead()) {
            speech.say(angelKiller, NpcStringId.HA_THAT_WAS_FUN_IF_YOU_WISH_TO_FIND_THE_KEY_SEARCH_THE_CORPSE);
            leave(angelKiller);
        }
    }

    private static void mark(Player player, Location place) {
        Radar.mark(player, place.getX(), place.getY(), place.getZ());
    }

    /** The step proves that the arks were opened. The relics can be traded, so they are not asked for. */
    private void bringTheRelics(QuestTalk talk) {
        Relic.ALL.forEach(relic -> items.takeAll(talk.player(), relic.itemId()));
        talk.progress().advanceTo(TIME_FOR_INVESTIGATION);
        talk.open("30864-21.html");
    }

    private void askForTheResult(QuestTalk talk) {
        switch (talk.progress().get(INVESTIGATION)) {
            case FABRIC_IS_WOVEN -> talk.open("30864-25.html");
            case PLATINUM_TRIBE_IS_EXPLAINED -> talk.open("30864-28.html");
            default -> bringTheAntidotes(talk);
        }
    }

    private void bringTheAntidotes(QuestTalk talk) {
        switch (items.exchange(
                talk.player(),
                List.of(Items.item(ANTIDOTE, ANTIDOTES), Items.item(GREATER_HEALING_POTION, 1)),
                List.of(Items.item(WHITE_FABRIC, 1)))) {
            case DONE -> {
                talk.progress().set(INVESTIGATION, FABRIC_IS_WOVEN);
                talk.open("30864-24.html");
            }
            case NOT_ENOUGH -> talk.open("30864-23.html");
            case REFUSED -> {}
        }
    }

    private void hearOfThePlatinumTribe(QuestClick click) {
        if (click.progress().get(INVESTIGATION) == 0) {
            click.openNothingHere();
            return;
        }

        click.progress().set(INVESTIGATION, PLATINUM_TRIBE_IS_EXPLAINED);
        click.open("30864-26.html");
    }

    private void whenThePlatinumTribeIsExplained(QuestClick click, Runnable answer) {
        if (click.progress().get(INVESTIGATION) == PLATINUM_TRIBE_IS_EXPLAINED) {
            answer.run();
        } else {
            click.openNothingHere();
        }
    }

    private static boolean hasACleanCloth(QuestProgress progress) {
        return progress.isAtStep(TIME_FOR_INVESTIGATION)
                ? progress.get(INVESTIGATION) != 0
                : progress.get(SECRET) == 0;
    }

    private boolean isSoakingInPlatinumBlood(Player player) {
        return quests.of(player, getClass()).isAtStep(BLOOD_FOR_THE_EMPEROR, BLOOD_FOR_MONEY)
                && items.has(player, WHITE_FABRIC);
    }

    /** The cloth is soaked when one more portion would be too much. */
    private void soakInPlatinumBlood(Player player, int portion) {
        final QuestProgress progress = quests.of(player, getClass());
        final boolean meetsTheEmperor = progress.isAtStep(BLOOD_FOR_THE_EMPEROR);
        final int blood = progress.get(PLATINUM_BLOOD) + portion;
        progress.set(PLATINUM_BLOOD, blood);
        if ((blood + portion) <= (meetsTheEmperor ? BLOOD_TO_MEET_THE_EMPEROR : BLOOD_TO_MAKE_MONEY)) {
            return;
        }

        soakACloth(player);
        if (meetsTheEmperor) {
            progress.finishRepeatable();
        } else {
            progress.set(SECRET, FABRIC_IS_SOAKED);
            quests.playMilestone(player);
        }
    }

    private void soakACloth(Player player) {
        items.take(player, WHITE_FABRIC, 1);
        items.give(player, BLOODED_FABRIC, 1);
    }

    private void askForTheSecret(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        switch (progress.get(SECRET)) {
            case FABRIC_IS_SOAKED -> {
                progress.set(SECRET, WORK_IS_PAID);
                HanellinsReward.pay(items, talk.player());
                talk.open("30864-42.html");
            }
            case WORK_IS_PAID -> talk.open("30864-43.html");
            case ANGELS_ARE_EXPLAINED -> {
                takeTheFirstCloths(talk.player());
                progress.advanceTo(ANGELS_BLOOD);
                talk.open("30864-44.html");
            }
            default -> talk.open("30864-32.html");
        }
    }

    private void hearOfTheAngels(QuestClick click) {
        if (click.progress().get(SECRET) < WORK_IS_PAID) {
            click.openNothingHere();
            return;
        }

        click.progress().set(SECRET, ANGELS_ARE_EXPLAINED);
        click.open("30864-43.html");
    }

    private void agreeToHuntAngels(QuestClick click) {
        if (click.progress().get(SECRET) < WORK_IS_PAID) {
            click.openNothingHere();
            return;
        }

        takeTheFirstCloths(click.player());
        click.progress().advanceQuietlyTo(ANGELS_BLOOD);
        click.open("30864-44.html");
    }

    /** The one in the blood of the platinum tribe makes ten with them. */
    private void takeTheFirstCloths(Player player) {
        items.give(player, WHITE_FABRIC, items.has(player, BLOODED_FABRIC) ? CLOTHS - 1 : CLOTHS);
    }

    private void soakInAngelBlood(QuestKill kill) {
        final QuestProgress progress = kill.progress();
        final int blood = progress.get(ANGEL_BLOOD)
                + LEAST_BLOOD_OF_AN_ANGEL
                + ClockBridge.random().nextInt(LEAST_BLOOD_OF_AN_ANGEL);
        if (blood <= BLOOD_OF_ANGELS) {
            progress.set(ANGEL_BLOOD, blood);
            return;
        }

        progress.set(ANGEL_BLOOD, 0);
        soakACloth(kill.player());
        quests.playMilestone(kill.player());
    }

    private void showTheCloths(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, WHITE_FABRIC)) {
            talk.open("30864-45.html");
            return;
        }

        final long cloths = items.count(player, BLOODED_FABRIC);
        if (cloths >= CLOTHS) {
            talk.open("30864-46.html");
            return;
        }

        items.takeAll(player, BLOODED_FABRIC);
        items.rewardAdena(player, ADENA_FOR_TOO_FEW_CLOTHS + (cloths * ADENA_FOR_A_CLOTH));
        talk.progress().finishRepeatable();
        talk.open("30864-48.html");
    }

    private void agreeToDeliver(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, WHITE_FABRIC) || (items.count(player, BLOODED_FABRIC) < CLOTHS)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceQuietlyTo(DELIVERY_OF_BLOOD);
        click.open("30864-47.html");
    }

    private void serve(QuestTalk talk, Buyer buyer) {
        if (talk.progress().get(buyer.isServed) == 1) {
            talk.open(buyer.afterwards);
        } else if (items.take(talk.player(), BLOODED_FABRIC, buyer.cloths)) {
            talk.progress().set(buyer.isServed, 1);
            talk.open(buyer.thanks);
        } else {
            talk.open(buyer.tooFew);
        }
    }

    private void reportTheDelivery(QuestTalk talk) {
        final Player player = talk.player();
        final List<Buyer> waiting = Buyer.waiting(talk.progress());
        if (waiting.isEmpty()) {
            talk.progress().advanceTo(WILL_NEW_BLOOD_BE_SPILLED);
            HanellinsReward.pay(items, player);
            talk.open("30864-54.html");
            return;
        }

        final int clothsToDeliver =
                waiting.stream().mapToInt(buyer -> buyer.cloths).sum();
        if (items.count(player, BLOODED_FABRIC) >= clothsToDeliver) {
            talk.open("30864-52.html");
            return;
        }

        final int served = Buyer.values().length - waiting.size();
        if (served > 0) {
            items.rewardAdena(player, served * ADENA_FOR_A_DELIVERY);
        }
        talk.progress().finishRepeatable();
        talk.open("30864-53.html");
    }

    private void goOn(QuestClick click) {
        for (Buyer buyer : Buyer.values()) {
            click.progress().set(buyer.isServed, 0);
        }
        click.progress().set(ANGEL_BLOOD, 0);
        items.give(click.player(), WHITE_FABRIC, CLOTHS);
        click.progress().advanceQuietlyTo(BLOOD_CONTINUES_TO_BE_SPILT);
        click.open("30864-50.html");
    }
}
