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
package app.l2nx.highfive.scripts.quests.Q00503_PursuitOfClanAmbition;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.PartyDraw;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.CalledNpcs;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;

/**
 * Pursuit Of Clan Ambition (503)
 * @author ivantotov, Zoey76
 */
@RequiredArgsConstructor
public final class Q00503_PursuitOfClanAmbition implements Script {
    // NPCs
    private static final int HEAD_BLACKSMITH_KUSTO = 30512;
    private static final int MARTIEN = 30645;
    private static final int WITCH_ATHREA = 30758;
    private static final int WITCH_KALIS = 30759;
    private static final int SIR_GUSTAV_ATHEBALDT = 30760;
    private static final int CORPSE_OF_FRITZ = 30761;
    private static final int CORPSE_OF_LUTZ = 30762;
    private static final int CORPSE_OF_KURTZ = 30763;
    private static final int BALTHAZAR = 30764;
    private static final int IMPERIAL_COFFER = 30765;
    private static final int WITCH_CLEO = 30766;
    private static final int SIR_ERIC_RODEMAI = 30868;

    // Items
    private static final int MIST_DRAKES_EGG = 3839;
    private static final int BLITZ_WYRM_EGG = 3840;
    private static final int DRAKES_EGG = 3841;
    private static final int THUNDER_WYRM_EGG = 3842;
    private static final int BROOCH_OF_THE_MAGPIE = 3843;
    private static final int IMPERIAL_KEY = 3847;
    private static final int GUSTAVS_1ST_LETTER = 3866;
    private static final int GUSTAVS_2ND_LETTER = 3867;
    private static final int GUSTAVS_3RD_LETTER = 3868;
    private static final int SCEPTER_OF_JUDGMENT = 3869;
    private static final int SEAL_OF_ASPIRATION = 3870;
    private static final int BLACK_ANVIL_COIN = 3871;
    private static final int RECIPE_SPITEFUL_SOUL_ENERGY = 14854;
    private static final int SPITEFUL_SOUL_ENERGY = 14855;
    private static final int SPITEFUL_SOUL_VENGEANCE = 14856;

    // Monsters
    private static final int DRAKE = 20137;
    private static final int DRAKE2 = 20285;
    private static final int THUNDER_WYRM = 20243;
    private static final int THUNDER_WYRM2 = 20282;
    private static final int GRAVE_GUARD = 20668;
    private static final int SPITEFUL_SOUL_LEADER = 20974;
    private static final int BLITZ_WYRM = 27178;
    private static final int GRAVE_KEYMASTER = 27179;
    private static final int IMPERIAL_GRAVEKEEPER = 27181;

    // Steps
    private static final int MEET_MARTIEN = 1;
    private static final int COLLECT_THE_EGGS = 2;
    private static final int RETURN_TO_GUSTAV = 3;
    private static final int MEET_BALTHAZAR = 4;
    private static final int BRING_SOUL_ENERGY = 5;
    private static final int REPORT_THE_RESEARCH = 6;
    private static final int MEET_ERIC = 7;
    private static final int FIND_CLEO = 8;
    private static final int ASK_ERIC_ABOUT_THE_RIDDLE = 9;
    private static final int SEARCH_THE_GRAVES = 10;
    private static final int BRING_THE_SCEPTER = 11;
    private static final int DECIDE_ABOUT_THE_SCEPTER = 12;

    // Misc
    private static final int CLAN_LEVEL = 4;
    private static final int EGGS_OF_EACH_KIND = 10;
    private static final int SOUL_ENERGIES = 10;
    private static final int KEYS = 6;
    private static final int FEWEST_GUARDS = 5;
    private static final int MOST_GUARDS = 10;
    private static final int NO_LIMIT = 0;
    private static final List<ItemHolder> ALL_EGGS = List.of(
            Items.item(MIST_DRAKES_EGG, EGGS_OF_EACH_KIND),
            Items.item(BLITZ_WYRM_EGG, EGGS_OF_EACH_KIND),
            Items.item(DRAKES_EGG, EGGS_OF_EACH_KIND),
            Items.item(THUNDER_WYRM_EGG, EGGS_OF_EACH_KIND));
    private static final Location PLACE_OF_ATHREA = new Location(160688, 21296, -3714);
    private static final Location PLACE_OF_KALIS = new Location(160690, 21176, -3712);
    private static final Duration CORPSE_VANISHES_AFTER = Duration.ofSeconds(10);
    private static final Duration SISTERS_COME_AFTER = Duration.ofSeconds(5);
    private static final Duration SHORT_STAY = Duration.ofMinutes(3);
    private static final Duration STAY_OF_THE_KEYMASTER = Duration.ofMinutes(10);

    private static final QuestCounter FRITZ_SEARCHED = QuestCounter.named("fritzSearched");
    private static final QuestCounter LUTZ_SEARCHED = QuestCounter.named("lutzSearched");
    private static final QuestCounter KURTZ_HEARD = QuestCounter.named("kurtzHeard");
    private static final QuestCounter BROOCH_DELIVERED = QuestCounter.named("broochDelivered");

    /** Since the last keymaster came. */
    private static final QuestCounter GUARDS_SLAIN = QuestCounter.named("guardsSlain");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Speech speech;
    private final NpcAi ai;

    /** The leader a wyrm or a keymaster has come for. */
    private final ScriptState<CalledNpc> calls = ScriptState.of(CalledNpc.class, CalledNpc::new);

    /** The wyrms that guard a corpse. */
    private final ScriptState<CalledNpcs> wyrms = ScriptState.of(CalledNpcs.class, CalledNpcs::new);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 503)
                .items(
                        MIST_DRAKES_EGG,
                        BLITZ_WYRM_EGG,
                        DRAKES_EGG,
                        THUNDER_WYRM_EGG,
                        BROOCH_OF_THE_MAGPIE,
                        IMPERIAL_KEY,
                        GUSTAVS_1ST_LETTER,
                        GUSTAVS_2ND_LETTER,
                        GUSTAVS_3RD_LETTER,
                        SCEPTER_OF_JUDGMENT,
                        BLACK_ANVIL_COIN,
                        RECIPE_SPITEFUL_SOUL_ENERGY,
                        SPITEFUL_SOUL_ENERGY,
                        SPITEFUL_SOUL_VENGEANCE);

        registerGustav(quest);
        registerTheEggs(quest);
        registerBalthazar(quest);
        registerTheRiddle(quest);
        on.npc(SIR_ERIC_RODEMAI).pages("30868-06a.html");
        on.npc(IMPERIAL_COFFER).pages("30765-02.html", "30765-05a.html");
        registerTheHunts(on);
    }

    private void registerGustav(QuestRegistration quest) {
        quest.start(SIR_GUSTAV_ATHEBALDT)
                .requires(Player::isClanLeader, "30760-04t.html")
                .requires(player -> player.getClan().getLevel() >= CLAN_LEVEL, "30760-01.html")
                .requires(player -> player.getClan().getLevel() <= CLAN_LEVEL, "30760-02.html")
                .requires(player -> !items.has(player, SEAL_OF_ASPIRATION), "30760-03.html")
                .offer("30760-04.html")
                .pages("30760-05.html", "30760-06.html", "30760-07.html")
                .accept("30760-08.html", click -> {
                    items.give(click.player(), GUSTAVS_1ST_LETTER, 1);
                    click.open("30760-08.html");
                });
        quest.talkAfterwards(SIR_GUSTAV_ATHEBALDT, player -> items.has(player, SEAL_OF_ASPIRATION))
                .open("30760-03.html");
        quest.giveAgain(items, SIR_GUSTAV_ATHEBALDT, GUSTAVS_1ST_LETTER, MEET_MARTIEN);
        quest.giveAgain(items, SIR_GUSTAV_ATHEBALDT, GUSTAVS_2ND_LETTER, MEET_BALTHAZAR);
        quest.giveAgain(items, SIR_GUSTAV_ATHEBALDT, GUSTAVS_3RD_LETTER, MEET_ERIC);
        talk(quest, SIR_GUSTAV_ATHEBALDT, this::reportToGustav, this::gustavToAMember);

        quest.link(SIR_GUSTAV_ATHEBALDT, "30760-12.html")
                .atStep(RETURN_TO_GUSTAV)
                .run(byTheLeader(click -> {
                    items.give(click.player(), GUSTAVS_2ND_LETTER, 1);
                    click.progress().advanceTo(MEET_BALTHAZAR);
                    click.open("30760-12.html");
                }));
        quest.link(SIR_GUSTAV_ATHEBALDT, "30760-16.html")
                .atStep(REPORT_THE_RESEARCH)
                .run(byTheLeader(click -> {
                    items.give(click.player(), GUSTAVS_3RD_LETTER, 1);
                    click.progress().advanceTo(MEET_ERIC);
                    click.open("30760-16.html");
                }));
        quest.link(SIR_GUSTAV_ATHEBALDT, "30760-20.html")
                .atStep(SEARCH_THE_GRAVES, BRING_THE_SCEPTER, DECIDE_ABOUT_THE_SCEPTER)
                .run(byTheLeader(click -> tradeTheScepter(click, "30760-20.html")));
        quest.link(SIR_GUSTAV_ATHEBALDT, "30760-21.html")
                .atStep(SEARCH_THE_GRAVES, BRING_THE_SCEPTER)
                .open();
        quest.link(SIR_GUSTAV_ATHEBALDT, "30760-22.html")
                .atStep(SEARCH_THE_GRAVES, BRING_THE_SCEPTER, DECIDE_ABOUT_THE_SCEPTER)
                .run(byTheLeader(this::keepTheScepter));
        quest.link(SIR_GUSTAV_ATHEBALDT, "30760-23.html")
                .atStep(SEARCH_THE_GRAVES, BRING_THE_SCEPTER, DECIDE_ABOUT_THE_SCEPTER)
                .run(byTheLeader(click -> tradeTheScepter(click, "30760-23.html")));
    }

    private void registerTheEggs(QuestRegistration quest) {
        talk(quest, MARTIEN, this::bringTheEggs, this::martienToAMember);
        quest.link(MARTIEN, "30645-03.html").atStep(MEET_MARTIEN).run(byTheLeader(click -> {
            items.takeAll(click.player(), GUSTAVS_1ST_LETTER);
            click.progress().advanceTo(COLLECT_THE_EGGS);
            click.open("30645-03.html");
        }));
        quest.link(MARTIEN, "30645-06.html").atStep(RETURN_TO_GUSTAV).open();

        quest.talk(CORPSE_OF_FRITZ).atStep(COLLECT_THE_EGGS).open("30761-01.html");
        quest.link(CORPSE_OF_FRITZ, "30761-02.html").atStep(COLLECT_THE_EGGS).run(click -> {
            final boolean full = isFirstSearch(click, FRITZ_SEARCHED);
            if (full) {
                items.give(click.player(), BLITZ_WYRM_EGG, 3);
            }
            drawTheWyrms(click.npc(), click.player());
            click.open(full ? "30761-02.html" : "30761-03.html");
        });
        quest.talk(CORPSE_OF_LUTZ).atStep(COLLECT_THE_EGGS).open("30762-01.html");
        quest.link(CORPSE_OF_LUTZ, "30762-02.html").atStep(COLLECT_THE_EGGS).run(click -> {
            final boolean full = isFirstSearch(click, LUTZ_SEARCHED);
            if (full) {
                items.give(click.player(), BLITZ_WYRM_EGG, 3);
                items.give(click.player(), MIST_DRAKES_EGG, 4);
            }
            drawTheWyrms(click.npc(), click.player());
            click.open(full ? "30762-02.html" : "30762-03.html");
        });
        quest.talk(CORPSE_OF_KURTZ)
                .atStep(COLLECT_THE_EGGS)
                .run(talk -> talk.open(talk.progress().get(KURTZ_HEARD) == 0 ? "30763-01.html" : "30763-03.html"));
        quest.link(CORPSE_OF_KURTZ, "30763-02.html").atStep(COLLECT_THE_EGGS).run(this::hearKurtz);

        talk(quest, HEAD_BLACKSMITH_KUSTO, this::askKusto, _ -> "30512-01a.html");
        quest.giveAgain(
                items,
                HEAD_BLACKSMITH_KUSTO,
                BLACK_ANVIL_COIN,
                progress -> progress.get(BROOCH_DELIVERED) == 1,
                COLLECT_THE_EGGS,
                RETURN_TO_GUSTAV,
                MEET_BALTHAZAR);
        quest.link(HEAD_BLACKSMITH_KUSTO, "30512-03.html").atAnyStep().run(this::deliverTheBrooch);
    }

    private void registerBalthazar(QuestRegistration quest) {
        talk(quest, BALTHAZAR, this::helpBalthazar, this::balthazarToAMember);
        quest.link(BALTHAZAR, "30764-03.html").atStep(MEET_BALTHAZAR).run(byTheLeader(click -> {
            items.takeAll(click.player(), GUSTAVS_2ND_LETTER);
            click.progress().advanceTo(BRING_SOUL_ENERGY);
            click.open("30764-03.html");
        }));
        quest.link(BALTHAZAR, "30764-05.html").atStep(MEET_BALTHAZAR).open();
        quest.link(BALTHAZAR, "30764-06.html").atStep(MEET_BALTHAZAR).run(byTheLeader(this::showTheCoin));
    }

    private void registerTheRiddle(QuestRegistration quest) {
        talk(quest, SIR_ERIC_RODEMAI, this::askEric, this::ericToAMember);
        quest.link(SIR_ERIC_RODEMAI, "30868-03.html").atStep(MEET_ERIC).open();
        quest.link(SIR_ERIC_RODEMAI, "30868-04.html").atStep(MEET_ERIC).run(byTheLeader(click -> {
            items.takeAll(click.player(), GUSTAVS_3RD_LETTER);
            click.progress().advanceTo(FIND_CLEO);
            click.open("30868-04.html");
        }));
        quest.link(SIR_ERIC_RODEMAI, "30868-10.html").atStep(SEARCH_THE_GRAVES).run(byTheLeader(click -> {
            if (items.has(click.player(), SCEPTER_OF_JUDGMENT)) {
                click.progress().advanceTo(BRING_THE_SCEPTER);
                click.open("30868-10.html");
            } else {
                click.openNothingHere();
            }
        }));

        talk(quest, WITCH_CLEO, this::askCleo, _ -> "30766-01.html");
        quest.link(WITCH_CLEO, "30766-03.html").atStep(FIND_CLEO).open();
        quest.link(WITCH_CLEO, "30766-04.html").atStep(FIND_CLEO).run(byTheLeader(this::hearTheRiddle));
        quest.link(WITCH_CLEO, "30766-08.html")
                .atStep(DECIDE_ABOUT_THE_SCEPTER)
                .run(byTheLeader(click -> tradeTheScepter(click, "30766-08.html")));
        talk(quest, WITCH_ATHREA, talk -> talk.open("30758-01.html"), _ -> "30758-01.html");
        talk(quest, WITCH_KALIS, talk -> talk.open("30759-01.html"), _ -> "30759-01.html");

        talk(quest, IMPERIAL_COFFER, this::lookAtTheCoffer, this::cofferToAMember);
        quest.link(IMPERIAL_COFFER, "30765-04.html")
                .atStep(SEARCH_THE_GRAVES, BRING_THE_SCEPTER, DECIDE_ABOUT_THE_SCEPTER)
                .run(byTheLeader(this::openTheCoffer));
    }

    private void registerTheHunts(ScriptRegistration on) {
        on.npc(DRAKE, DRAKE2).kill(forTheLeader(this::isCollectingEggs, (kill, leader) -> {
            items.collect(leader, kill.npc(), MIST_DRAKES_EGG, 1, EGGS_OF_EACH_KIND, 0.1);
            items.collect(leader, kill.npc(), DRAKES_EGG, 1, EGGS_OF_EACH_KIND, 0.5);
        }));
        on.npc(THUNDER_WYRM, THUNDER_WYRM2)
                .kill(forTheLeader(
                        this::isCollectingEggs,
                        (kill, leader) ->
                                items.collect(leader, kill.npc(), THUNDER_WYRM_EGG, 1, EGGS_OF_EACH_KIND, 0.5)));
        on.npc(BLITZ_WYRM).kill(forTheLeader(this::isCollectingEggs, (kill, leader) -> {
            if (calls.of(kill.npc()).isCalledBy(leader)) {
                items.collect(leader, kill.npc(), BLITZ_WYRM_EGG, 1, EGGS_OF_EACH_KIND);
            }
        }));
        on.npc(SPITEFUL_SOUL_LEADER)
                .kill(forTheLeader(
                        leader -> quests.of(leader, getClass()).isAtStep(BRING_SOUL_ENERGY), this::catchTheSoul));
        on.npc(GRAVE_GUARD).kill(forTheLeader(this::isSeekingTheScepter, this::countTheGuard));
        on.npc(GRAVE_KEYMASTER).kill(forTheLeader(this::isSeekingTheScepter, (kill, leader) -> {
            if (calls.of(kill.npc()).isCalledBy(leader)) {
                items.collect(leader, kill.npc(), IMPERIAL_KEY, 1, KEYS);
            }
        }));
        on.npc(IMPERIAL_GRAVEKEEPER).kill(forTheLeader(this::isSeekingTheScepter, (kill, _) -> leaveTheCoffer(kill)));
    }

    /**
     * An NPC the whole clan may speak with: the leader about the quest, the others about what the leader has to do.
     *
     * @param toAMember the page for a member of the clan of this leader, {@code null} for none
     */
    private void talk(
            QuestRegistration quest, int npcId, Consumer<QuestTalk> toTheLeader, Function<Player, String> toAMember) {
        quest.talk(npcId).atAnyStep().run(talk -> {
            if (talk.player().isClanLeader()) {
                toTheLeader.accept(talk);
            } else {
                answerAMember(talk.player(), toAMember, talk::open, talk::openNothingHere);
            }
        });
        quest.talkToHelper(
                npcId,
                member -> leaderOnTheQuest(member) != null,
                talk -> answerAMember(talk.player(), toAMember, talk::open, talk::openNothingHere));
    }

    private void answerAMember(
            Player member, Function<Player, String> toAMember, Consumer<String> open, Runnable openNothingHere) {
        final Player leader = leaderOnTheQuest(member);
        final String page = leader == null ? null : toAMember.apply(leader);
        if (page == null) {
            openNothingHere.run();
        } else {
            open.accept(page);
        }
    }

    /** @return {@code null} when the leader of the clan is not in the game or not on the quest */
    private Player leaderOnTheQuest(Player member) {
        final Player leader = leaderOf(member);
        return quests.ofCompanion(member, leader, getClass()) == null ? null : leader;
    }

    /** @return {@code null} for a player without a clan, and when the leader is not in the game */
    private static Player leaderOf(Player player) {
        final Clan clan = player.getClan();
        return clan == null ? null : clan.getLeaderPlayer();
    }

    /** Who has lost the clan since then has to lead one again to go on. */
    private static Consumer<QuestClick> byTheLeader(Consumer<QuestClick> handler) {
        return click -> {
            if (click.player().isClanLeader()) {
                handler.accept(click);
            } else {
                click.openNothingHere();
            }
        };
    }

    /** Whoever of the clan has killed it, the leader near by gets the credit. */
    private static Consumer<Kill> forTheLeader(Predicate<Player> needsIt, BiConsumer<Kill, Player> handler) {
        return kill -> {
            final Player leader = leaderOf(kill.player());
            if ((leader != null)
                    && leader.isOnline()
                    && PartyDraw.isInReach(leader, kill.player(), kill.npc())
                    && needsIt.test(leader)) {
                handler.accept(kill, leader);
            }
        };
    }

    private boolean isCollectingEggs(Player leader) {
        return quests.of(leader, getClass()).isAtStep(COLLECT_THE_EGGS);
    }

    private boolean isSeekingTheScepter(Player leader) {
        return isAfterTheRiddle(quests.of(leader, getClass())) && !items.has(leader, SCEPTER_OF_JUDGMENT);
    }

    private static boolean isAfterTheRiddle(QuestProgress progress) {
        return progress.isAtStep(SEARCH_THE_GRAVES, BRING_THE_SCEPTER, DECIDE_ABOUT_THE_SCEPTER);
    }

    private void reportToGustav(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (progress.isAtStep(RETURN_TO_GUSTAV)) {
            talk.open("30760-11.html");
        } else if (progress.isAtStep(REPORT_THE_RESEARCH)) {
            talk.open("30760-15.html");
        } else if (isAfterTheRiddle(progress) && items.has(talk.player(), SCEPTER_OF_JUDGMENT)) {
            talk.open(progress.isAtStep(DECIDE_ABOUT_THE_SCEPTER) ? "30760-24.html" : "30760-19.html");
        } else {
            talk.open(gustavToEverybody(progress));
        }
    }

    private String gustavToAMember(Player leader) {
        final QuestProgress progress = quests.of(leader, getClass());
        if (progress.isAtStep(RETURN_TO_GUSTAV)) {
            return "30760-11t.html";
        }
        if (progress.isAtStep(REPORT_THE_RESEARCH)) {
            return "30760-15t.html";
        }
        if (isAfterTheRiddle(progress) && items.has(leader, SCEPTER_OF_JUDGMENT)) {
            return progress.isAtStep(DECIDE_ABOUT_THE_SCEPTER) ? "30760-24t.html" : "30760-19t.html";
        }
        return gustavToEverybody(progress);
    }

    /** While he waits for somebody else to be done with the clan. */
    private static String gustavToEverybody(QuestProgress progress) {
        if (progress.isAtStep(MEET_MARTIEN)) {
            return "30760-09.html";
        }
        if (progress.isAtStep(COLLECT_THE_EGGS)) {
            return "30760-10.html";
        }
        if (progress.isAtStep(MEET_BALTHAZAR)) {
            return "30760-13.html";
        }
        if (progress.isAtStep(BRING_SOUL_ENERGY)) {
            return "30760-14.html";
        }
        return progress.isAtStep(MEET_ERIC) ? "30760-17.html" : "30760-18.html";
    }

    private void keepTheScepter(QuestClick click) {
        if (!items.has(click.player(), SCEPTER_OF_JUDGMENT)) {
            click.openNothingHere();
            return;
        }

        if (!click.progress().isAtStep(DECIDE_ABOUT_THE_SCEPTER)) {
            click.progress().advanceTo(DECIDE_ABOUT_THE_SCEPTER);
        }
        click.open("30760-22.html");
    }

    private void tradeTheScepter(QuestClick click, String page) {
        final Player player = click.player();
        switch (items.exchange(player, Items.item(SCEPTER_OF_JUDGMENT, 1), Items.item(SEAL_OF_ASPIRATION, 1))) {
            case DONE -> {
                quests.rewardExperience(player, 0, 250_000);
                click.progress().finish();
                click.open(page);
            }
            case NOT_ENOUGH -> click.openNothingHere();
            case REFUSED -> {}
        }
    }

    private void bringTheEggs(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (progress.isAtStep(MEET_MARTIEN)) {
            talk.open("30645-02.html");
        } else if (progress.isAtStep(COLLECT_THE_EGGS)) {
            if (items.take(talk.player(), ALL_EGGS)) {
                items.takeAll(talk.player(), MIST_DRAKES_EGG, BLITZ_WYRM_EGG, DRAKES_EGG, THUNDER_WYRM_EGG);
                progress.advanceTo(RETURN_TO_GUSTAV);
                talk.open("30645-05.html");
            } else {
                talk.open("30645-04.html");
            }
        } else {
            talk.open(progress.isAtStep(RETURN_TO_GUSTAV) ? "30645-07.html" : "30645-08.html");
        }
    }

    private String martienToAMember(Player leader) {
        final QuestProgress progress = quests.of(leader, getClass());
        if (progress.isAtStep(MEET_MARTIEN)) {
            return "30645-01.html";
        }
        if (progress.isAtStep(COLLECT_THE_EGGS)) {
            return "30645-04.html";
        }
        return progress.isAtStep(RETURN_TO_GUSTAV) ? "30645-07.html" : "30645-08.html";
    }

    private static boolean isFirstSearch(QuestClick click, QuestCounter searched) {
        if (click.progress().get(searched) == 1) {
            return false;
        }

        click.progress().set(searched, 1);
        return true;
    }

    /** Two of them come at each search, unless those of the last one are still there. */
    private void drawTheWyrms(Npc corpse, Player player) {
        if (!wyrms.of(corpse).isAnyThereFor(player)) {
            callAWyrm(corpse, player);
            callAWyrm(corpse, player);
        }
        timers.with(corpse).after(CORPSE_VANISHES_AFTER, () -> spawns.despawn(corpse));
    }

    private void callAWyrm(Npc corpse, Player player) {
        final Npc wyrm = spawns.spawnNear(BLITZ_WYRM, corpse.getLocation());
        wyrms.of(corpse).add(wyrm, player);
        calls.of(wyrm).set(wyrm, player);
        stayFor(SHORT_STAY, wyrm);
        ai.attack(wyrm, player);
    }

    private void stayFor(Duration stay, Npc npc) {
        timers.with(npc).after(stay, () -> {
            // The kill is told a while after the death.
            if (!npc.isDead()) {
                spawns.despawn(npc);
            }
        });
    }

    private void hearKurtz(QuestClick click) {
        if (click.progress().get(KURTZ_HEARD) == 1) {
            click.openNothingHere();
            return;
        }

        click.progress().set(KURTZ_HEARD, 1);
        items.give(click.player(), BROOCH_OF_THE_MAGPIE, 1);
        items.give(click.player(), MIST_DRAKES_EGG, 6);
        click.open("30763-02.html");
        spawns.despawn(click.npc());
    }

    private void askKusto(QuestTalk talk) {
        if (hasDeliveredTheBrooch(talk.player(), talk.progress())) {
            talk.open("30512-04.html");
        } else if ((talk.progress().get(KURTZ_HEARD) == 1) && items.has(talk.player(), BROOCH_OF_THE_MAGPIE)) {
            talk.open("30512-02.html");
        } else {
            talk.open("30512-01.html");
        }
    }

    private boolean hasDeliveredTheBrooch(Player player, QuestProgress progress) {
        return (progress.get(BROOCH_DELIVERED) == 1) || items.has(player, BLACK_ANVIL_COIN);
    }

    private void deliverTheBrooch(QuestClick click) {
        final Player player = click.player();
        if (hasDeliveredTheBrooch(player, click.progress())) {
            click.open("30512-03.html");
            return;
        }
        if (click.progress().get(KURTZ_HEARD) == 0) {
            click.openNothingHere();
            return;
        }

        switch (items.exchange(player, Items.item(BROOCH_OF_THE_MAGPIE, 1), Items.item(BLACK_ANVIL_COIN, 1))) {
            case DONE -> {
                click.progress().set(BROOCH_DELIVERED, 1);
                click.open("30512-03.html");
            }
            case NOT_ENOUGH -> click.openNothingHere();
            case REFUSED -> {}
        }
    }

    private void helpBalthazar(QuestTalk talk) {
        final Player player = talk.player();
        final QuestProgress progress = talk.progress();
        if (progress.isAtStep(MEET_BALTHAZAR)) {
            talk.open(items.has(player, BLACK_ANVIL_COIN) ? "30764-04.html" : "30764-02.html");
        } else if (progress.isAtStep(BRING_SOUL_ENERGY)) {
            if (items.take(player, SPITEFUL_SOUL_ENERGY, SOUL_ENERGIES)) {
                items.takeAll(player, SPITEFUL_SOUL_ENERGY);
                progress.advanceTo(REPORT_THE_RESEARCH);
                talk.open("30764-08a.html");
            } else {
                talk.open("30764-07a.html");
            }
        } else if (isBeforeBalthazar(progress)) {
            talk.openNothingHere();
        } else {
            talk.open("30764-09.html");
        }
    }

    private String balthazarToAMember(Player leader) {
        final QuestProgress progress = quests.of(leader, getClass());
        if (isBeforeBalthazar(progress)) {
            return null;
        }
        if (progress.isAtStep(MEET_BALTHAZAR)) {
            return "30764-01.html";
        }
        return progress.isAtStep(BRING_SOUL_ENERGY) ? "30764-07a.html" : "30764-09.html";
    }

    private static boolean isBeforeBalthazar(QuestProgress progress) {
        return progress.isAtStep(MEET_MARTIEN, COLLECT_THE_EGGS, RETURN_TO_GUSTAV);
    }

    private void showTheCoin(QuestClick click) {
        final Player player = click.player();
        switch (items.exchange(player, Items.item(BLACK_ANVIL_COIN, 1), Items.item(RECIPE_SPITEFUL_SOUL_ENERGY, 1))) {
            case DONE -> {
                items.takeAll(player, GUSTAVS_2ND_LETTER);
                click.progress().advanceTo(BRING_SOUL_ENERGY);
                click.open("30764-06.html");
            }
            case NOT_ENOUGH -> click.openNothingHere();
            case REFUSED -> {}
        }
    }

    /** Out of 100: 10 energies, 50 souls that a dwarf may turn into energy, 40 times nothing. */
    private void catchTheSoul(Kill kill, Player leader) {
        final int roll = ClockBridge.random().nextInt(100);
        if (roll < 10) {
            items.collect(leader, kill.npc(), SPITEFUL_SOUL_ENERGY, 1, SOUL_ENERGIES);
        } else if (roll < 60) {
            items.collect(leader, kill.npc(), SPITEFUL_SOUL_VENGEANCE, 1, NO_LIMIT);
        }
    }

    private void askEric(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (progress.isAtStep(MEET_ERIC)) {
            talk.open("30868-02.html");
        } else if (progress.isAtStep(FIND_CLEO)) {
            talk.open("30868-05.html");
        } else if (progress.isAtStep(ASK_ERIC_ABOUT_THE_RIDDLE)) {
            progress.advanceTo(SEARCH_THE_GRAVES);
            talk.open("30868-06.html");
        } else if (progress.isAtStep(SEARCH_THE_GRAVES)) {
            talk.open(items.has(talk.player(), SCEPTER_OF_JUDGMENT) ? "30868-09.html" : "30868-08.html");
        } else if (progress.isAtStep(BRING_THE_SCEPTER, DECIDE_ABOUT_THE_SCEPTER)) {
            talk.open("30868-11.html");
        } else {
            talk.openNothingHere();
        }
    }

    private String ericToAMember(Player leader) {
        final QuestProgress progress = quests.of(leader, getClass());
        if (progress.isAtStep(MEET_ERIC)) {
            return "30868-01.html";
        }
        if (progress.isAtStep(FIND_CLEO)) {
            return "30868-05.html";
        }
        if (progress.isAtStep(ASK_ERIC_ABOUT_THE_RIDDLE)) {
            return "30868-07.html";
        }
        if (isAfterTheRiddle(progress)) {
            return isSeekingTheScepter(leader) ? "30868-08.html" : "30868-11.html";
        }
        return null;
    }

    private void askCleo(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (progress.isAtStep(FIND_CLEO)) {
            talk.open("30766-02.html");
        } else if (progress.isAtStep(ASK_ERIC_ABOUT_THE_RIDDLE)) {
            talk.open("30766-05.html");
        } else if (progress.isAtStep(DECIDE_ABOUT_THE_SCEPTER) && items.has(talk.player(), SCEPTER_OF_JUDGMENT)) {
            talk.open("30766-07.html");
        } else if (isAfterTheRiddle(progress)) {
            talk.open("30766-06.html");
        } else {
            talk.openNothingHere();
        }
    }

    private void hearTheRiddle(QuestClick click) {
        final Npc cleo = click.npc();
        click.progress().advanceTo(ASK_ERIC_ABOUT_THE_RIDDLE);
        speech.say(cleo, NpcStringId.BLOOD_AND_HONOR);
        timers.with(cleo).after(SISTERS_COME_AFTER, () -> {
            bringASister(WITCH_ATHREA, PLACE_OF_ATHREA, NpcStringId.WAR_AND_DEATH);
            bringASister(WITCH_KALIS, PLACE_OF_KALIS, NpcStringId.AMBITION_AND_POWER);
        });
        click.open("30766-04.html");
    }

    private void bringASister(int npcId, Location place, NpcStringId line) {
        final Npc sister = spawns.spawn(npcId, place);
        speech.say(sister, line);
        stayFor(SHORT_STAY, sister);
    }

    private void countTheGuard(Kill kill, Player leader) {
        final QuestProgress progress = quests.of(leader, getClass());
        final int slain = progress.get(GUARDS_SLAIN) + 1;
        final boolean comes = (slain >= MOST_GUARDS)
                || ((slain >= FEWEST_GUARDS) && (ClockBridge.random().nextInt(100) < 50));
        progress.set(GUARDS_SLAIN, comes ? 0 : slain);
        if (comes) {
            final Npc keymaster = spawns.spawnNear(GRAVE_KEYMASTER, kill.npc().getLocation());
            calls.of(keymaster).set(keymaster, leader);
            stayFor(STAY_OF_THE_KEYMASTER, keymaster);
        }
    }

    private void leaveTheCoffer(Kill kill) {
        final Npc coffer = spawns.spawnNear(IMPERIAL_COFFER, kill.npc().getLocation());
        speech.say(coffer, NpcStringId.CURSE_OF_THE_GODS_ON_THE_ONE_THAT_DEFILES_THE_PROPERTY_OF_THE_EMPIRE);
        stayFor(SHORT_STAY, coffer);
    }

    private void lookAtTheCoffer(QuestTalk talk) {
        if (!isAfterTheRiddle(talk.progress())) {
            talk.openNothingHere();
        } else if (isSeekingTheScepter(talk.player()) && (items.count(talk.player(), IMPERIAL_KEY) >= KEYS)) {
            talk.open("30765-03.html");
        } else {
            talk.open("30765-05.html");
        }
    }

    private String cofferToAMember(Player leader) {
        if (!isAfterTheRiddle(quests.of(leader, getClass()))) {
            return null;
        }
        return isSeekingTheScepter(leader) ? "30765-01.html" : "30765-05.html";
    }

    private void openTheCoffer(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, SCEPTER_OF_JUDGMENT)) {
            click.openNothingHere();
            return;
        }

        switch (items.exchange(player, Items.item(IMPERIAL_KEY, KEYS), Items.item(SCEPTER_OF_JUDGMENT, 1))) {
            case DONE -> {
                items.takeAll(player, IMPERIAL_KEY);
                click.open("30765-04.html");
            }
            case NOT_ENOUGH -> click.openNothingHere();
            case REFUSED -> {}
        }
    }
}
