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
package app.l2nx.highfive.scripts.quests.Q00230_TestOfTheSummoner;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SummonDeath;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.SecondClassDiamonds;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * Test Of The Summoner (230)
 * @author ivantotov, Zoey76
 */
@RequiredArgsConstructor
public final class Q00230_TestOfTheSummoner implements Script {
    // NPCs
    private static final int GROCER_LARA = 30063;
    private static final int HIGH_SUMMONER_GALATEA = 30634;
    private static final int SUMMONER_ALMORS = 30635;
    private static final int SUMMONER_CAMONIELL = 30636;
    private static final int SUMMONER_BELTHUS = 30637;
    private static final int SUMMONER_BASILLA = 30638;
    private static final int SUMMONER_CELESTIEL = 30639;
    private static final int SUMMONER_BRYNTHEA = 30640;

    // Items
    private static final int LETOLIZARDMAN_AMULET = 3337;
    private static final int SAC_OF_REDSPORES = 3338;
    private static final int KARULBUGBEAR_TOTEM = 3339;
    private static final int SHARDS_OF_MANASHEN = 3340;
    private static final int BREKAORC_TOTEM = 3341;
    private static final int CRIMSON_BLOODSTONE = 3342;
    private static final int TALONS_OF_TYRANT = 3343;
    private static final int WINGS_OF_DRONEANT = 3344;
    private static final int TUSK_OF_WINDSUS = 3345;
    private static final int FANGS_OF_WYRM = 3346;
    private static final int GALATEAS_LETTER = 3352;
    private static final int BEGINNERS_ARCANA = 3353;
    private static final int ALMORS_ARCANA = 3354;
    private static final int CAMONIELL_ARCANA = 3355;
    private static final int BELTHUS_ARCANA = 3356;
    private static final int BASILLIA_ARCANA = 3357;
    private static final int CELESTIEL_ARCANA = 3358;
    private static final int BRYNTHEA_ARCANA = 3359;

    // Reward
    private static final int MARK_OF_SUMMONER = 3336;
    private static final int DIMENSIONAL_DIAMOND = 7562;

    // Monster
    private static final int NOBLE_ANT = 20089;
    private static final int NOBLE_ANT_LEADER = 20090;
    private static final int WYRM = 20176;
    private static final int TYRANT = 20192;
    private static final int TYRANT_KINGPIN = 20193;
    private static final int BREKA_ORC = 20267;
    private static final int BREKA_ORC_ARCHER = 20268;
    private static final int BREKA_ORC_SHAMAN = 20269;
    private static final int BREKA_ORC_OVERLORD = 20270;
    private static final int BREKA_ORC_WARRIOR = 20271;
    private static final int FETTERED_SOUL = 20552;
    private static final int WINDSUS = 20553;
    private static final int GIANT_FUNGUS = 20555;
    private static final int MANASHEN_GARGOYLE = 20563;
    private static final int LETO_LIZARDMAN = 20577;
    private static final int LETO_LIZARDMAN_ARCHER = 20578;
    private static final int LETO_LIZARDMAN_SOLDIER = 20579;
    private static final int LETO_LIZARDMAN_WARRIOR = 20580;
    private static final int LETO_LIZARDMAN_SHAMAN = 20581;
    private static final int LETO_LIZARDMAN_OVERLORD = 20582;
    private static final int KARUL_BUGBEAR = 20600;

    // Quest Monster
    private static final int PAKO_THE_CAT = 27102;
    private static final int UNICORN_RACER = 27103;
    private static final int SHADOW_TUREN = 27104;
    private static final int MIMI_THE_CAT = 27105;
    private static final int UNICORN_PHANTASM = 27106;
    private static final int SILHOUETTE_TILFO = 27107;

    // Skill
    private static final SkillHolder REDUCTION_IN_RECOVERY_TIME = new SkillHolder(4126, 1);

    // Misc
    private static final int MIN_LEVEL = 39;

    private static final Set<PlayerClass> CLASSES =
            Set.of(PlayerClass.WIZARD, PlayerClass.ELVEN_WIZARD, PlayerClass.DARK_WIZARD);

    private static final int DELIVER_THE_LETTER = 1;
    private static final int HUNT = 2;
    private static final int DUELS = 3;
    private static final int RETURN = 4;

    private static final int TROPHIES = 30;
    private static final int ARCANA_FOR_A_LIST = 2;
    private static final List<Errand> ERRANDS = List.of(
            new Errand(3347, LETOLIZARDMAN_AMULET, SAC_OF_REDSPORES, "30063-05.html", "30063-06.html"),
            new Errand(3348, KARULBUGBEAR_TOTEM, SHARDS_OF_MANASHEN, "30063-07.html", "30063-08.html"),
            new Errand(3349, BREKAORC_TOTEM, CRIMSON_BLOODSTONE, "30063-09.html", "30063-10.html"),
            new Errand(3350, TALONS_OF_TYRANT, TUSK_OF_WINDSUS, "30063-11.html", "30063-12.html"),
            new Errand(3351, WINGS_OF_DRONEANT, FANGS_OF_WYRM, "30063-13.html", "30063-14.html"));

    private static final int DETERMINED = 100_000;
    private static final List<Duel> DUELISTS = List.of(
            new Duel(
                    SUMMONER_ALMORS,
                    PAKO_THE_CAT,
                    ALMORS_ARCANA,
                    Crystals.from(3360),
                    NpcStringId.WHHIISSHH,
                    NpcStringId.I_M_SORRY_LORD),
            new Duel(
                    SUMMONER_BASILLA,
                    MIMI_THE_CAT,
                    BASILLIA_ARCANA,
                    Crystals.from(3365),
                    NpcStringId.WHISH_FIGHT,
                    NpcStringId.LOST_SORRY_LORD),
            new Duel(
                    SUMMONER_CAMONIELL,
                    UNICORN_RACER,
                    CAMONIELL_ARCANA,
                    Crystals.from(3370),
                    NpcStringId.START_DUEL,
                    NpcStringId.I_LOSE),
            new Duel(
                    SUMMONER_CELESTIEL,
                    UNICORN_PHANTASM,
                    CELESTIEL_ARCANA,
                    Crystals.from(3375),
                    NpcStringId.START_DUEL,
                    NpcStringId.I_LOSE),
            new Duel(
                    SUMMONER_BELTHUS,
                    SHADOW_TUREN,
                    BELTHUS_ARCANA,
                    Crystals.from(3380),
                    NpcStringId.SO_SHALL_WE_START,
                    NpcStringId.UGH_I_LOST),
            new Duel(
                    SUMMONER_BRYNTHEA,
                    SILHOUETTE_TILFO,
                    BRYNTHEA_ARCANA,
                    Crystals.from(3385),
                    NpcStringId.I_LL_WALK_ALL_OVER_YOU,
                    NpcStringId.UGH_CAN_THIS_BE_HAPPENING));
    private static final int[] ALL_ARCANA =
            DUELISTS.stream().mapToInt(Duel::arcana).toArray();

    private static final int[] SERVITORS_OF_A_FIRST_CLASS = {
        14111, 14112, 14113, 14114, // Kat the Cat
        14159, 14160, 14161, 14162, // Mew the Cat
        14295, 14296, 14297, 14298, // Boxer the Unicorn
        14343, 14344, 14345, 14346, // Mirage the Unicorn
        14479, 14480, 14481, 14482, // Shadow
        14527, 14528, 14529, 14530, // Silhouette
    };

    private static final int REACH_OF_A_DUEL = 1500;

    private final Quests quests;
    private final Items items;
    private final Timers timers;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Speech speech;

    private final ScriptState<Bout> bouts = ScriptState.of(Bout.class, Bout::new);

    private record Errand(int list, int firstTrophy, int secondTrophy, String unfinished, String finished) {
        boolean asksFor(int trophy) {
            return (firstTrophy == trophy) || (secondTrophy == trophy);
        }
    }

    private record Duel(
            int summoner, int opponent, int arcana, Crystals crystals, NpcStringId greeting, NpcStringId farewell) {
        String page(String number) {
            return summoner + "-" + number + ".html";
        }
    }

    /** What the player holds tells how far the duel with one summoner is. */
    private record Crystals(int starting, int inProgress, int foul, int defeat, int victory) {
        static Crystals from(int first) {
            return new Crystals(first, first + 1, first + 2, first + 3, first + 4);
        }
    }

    private static final class Bout {
        /** Object ids of the players who struck by hand before a summon did. */
        private final Set<Integer> strikers = new HashSet<>();

        /** Object id of the summon that struck first, 0 while none has. */
        private int challenger;
        /** Object id of the player who owns the challenger, 0 while there is none. */
        private int owner;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 230).items(questItems());

        quest.start(HIGH_SUMMONER_GALATEA)
                .requires(player -> CLASSES.contains(player.getPlayerClass()), "30634-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30634-02.html")
                .offer("30634-03.htm")
                .pages("30634-04.htm", "30634-05.htm", "30634-06.htm", "30634-07.htm")
                .accept("ACCEPT", this::begin);
        quest.link(
                        HIGH_SUMMONER_GALATEA,
                        "30634-11.html",
                        "30634-11a.html",
                        "30634-11b.html",
                        "30634-11c.html",
                        "30634-11d.html")
                .atAnyStep()
                .open();
        quest.talk(HIGH_SUMMONER_GALATEA).atStep(DELIVER_THE_LETTER).open("30634-09.html");
        quest.talk(HIGH_SUMMONER_GALATEA).atStep(HUNT, DUELS, RETURN).run(this::judge);

        quest.talk(GROCER_LARA).atStep(DELIVER_THE_LETTER).open("30063-01.html");
        quest.link(GROCER_LARA, "30063-02.html").atStep(DELIVER_THE_LETTER).run(this::deliverTheLetter);
        quest.talk(GROCER_LARA).atStep(HUNT, DUELS, RETURN).run(this::showTheTrophies);
        quest.link(GROCER_LARA, "30063-04.html").atStep(HUNT, DUELS, RETURN).run(this::askForAnotherList);
        registerTheHunt(quest);

        for (Duel duel : DUELISTS) {
            quest.talk(duel.summoner()).atAnyStep().run(talk -> talkAboutTheDuel(talk, duel));
            quest.link(duel.summoner(), duel.page("03")).atAnyStep().run(click -> explain(click, duel));
            quest.link(duel.summoner(), duel.page("04")).atAnyStep().run(click -> challenge(click, duel));
            on.npc(duel.opponent()).attack(hit -> struck(hit, duel));
            quest.kill(duel.opponent()).atAnyStep().byKiller().run(kill -> won(kill, duel));
        }
        on.summon(SERVITORS_OF_A_FIRST_CLASS).died(this::lost);
    }

    private void registerTheHunt(QuestRegistration quest) {
        hunt(
                quest,
                LETOLIZARDMAN_AMULET,
                1,
                LETO_LIZARDMAN,
                LETO_LIZARDMAN_ARCHER,
                LETO_LIZARDMAN_SOLDIER,
                LETO_LIZARDMAN_WARRIOR);
        hunt(quest, LETOLIZARDMAN_AMULET, 2, LETO_LIZARDMAN_SHAMAN, LETO_LIZARDMAN_OVERLORD);
        hunt(quest, SAC_OF_REDSPORES, 2, GIANT_FUNGUS);
        hunt(quest, KARULBUGBEAR_TOTEM, 2, KARUL_BUGBEAR);
        hunt(quest, SHARDS_OF_MANASHEN, 2, MANASHEN_GARGOYLE);
        hunt(quest, BREKAORC_TOTEM, 1, BREKA_ORC, BREKA_ORC_ARCHER, BREKA_ORC_WARRIOR);
        hunt(quest, BREKAORC_TOTEM, 2, BREKA_ORC_SHAMAN, BREKA_ORC_OVERLORD);
        hunt(quest, CRIMSON_BLOODSTONE, 6, FETTERED_SOUL);
        hunt(quest, TALONS_OF_TYRANT, 3, TYRANT, TYRANT_KINGPIN);
        hunt(quest, TUSK_OF_WINDSUS, 3, WINDSUS);
        hunt(quest, WINGS_OF_DRONEANT, 2, NOBLE_ANT, NOBLE_ANT_LEADER);
        hunt(quest, FANGS_OF_WYRM, 3, WYRM);
    }

    private void hunt(QuestRegistration quest, int trophy, int count, int... prey) {
        quest.kill(prey).atStep(HUNT, DUELS, RETURN).byKiller().run(kill -> {
            if (errandOf(kill.player()).filter(errand -> errand.asksFor(trophy)).isPresent()) {
                items.collect(kill.player(), kill.npc(), trophy, count, TROPHIES);
            }
        });
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        quests.playMilestone(player);
        items.give(player, GALATEAS_LETTER, 1);
        if (SecondClassDiamonds.areDueTo(player)) {
            SecondClassDiamonds.given(player);
            items.give(player, DIMENSIONAL_DIAMOND, 122);
            click.open("30634-08a.htm");
        } else {
            click.open("30634-08.htm");
        }
    }

    private void deliverTheLetter(QuestClick click) {
        if (items.take(click.player(), GALATEAS_LETTER, 1)) {
            giveAList(click.player());
            click.progress().advanceTo(HUNT);
            click.open("30063-02.html");
        }
    }

    private void askForAnotherList(QuestClick click) {
        if (errandOf(click.player()).isEmpty()) {
            giveAList(click.player());
            click.open("30063-04.html");
        }
    }

    private void giveAList(Player player) {
        items.give(
                player,
                ERRANDS.get(ClockBridge.random().nextInt(ERRANDS.size())).list(),
                1);
    }

    private void showTheTrophies(QuestTalk talk) {
        final Player player = talk.player();
        final Errand errand = errandOf(player).orElse(null);
        if (errand == null) {
            talk.open("30063-03.html");
            return;
        }
        if ((items.count(player, errand.firstTrophy()) < TROPHIES)
                || (items.count(player, errand.secondTrophy()) < TROPHIES)) {
            talk.open(errand.unfinished());
            return;
        }

        items.takeAll(player, errand.firstTrophy(), errand.secondTrophy(), errand.list());
        items.give(player, BEGINNERS_ARCANA, ARCANA_FOR_A_LIST);
        // A list may also be finished after the last duel.
        if (!items.hasAll(player, ALL_ARCANA)) {
            talk.progress().advanceTo(DUELS);
        }
        talk.open(errand.finished());
    }

    private Optional<Errand> errandOf(Player player) {
        return ERRANDS.stream()
                .filter(errand -> items.has(player, errand.list()))
                .findFirst();
    }

    private void talkAboutTheDuel(QuestTalk talk, Duel duel) {
        final Player player = talk.player();
        final Crystals crystals = duel.crystals();
        if (items.has(player, duel.arcana())) {
            talk.open(duel.page("10"));
        } else if (items.exchange(player, Items.item(crystals.victory(), 1), Items.item(duel.arcana(), 1))
                .isDone()) {
            if (items.hasAll(player, ALL_ARCANA)) {
                talk.progress().advanceTo(RETURN);
            }
            talk.open(duel.page("07"));
        } else if (items.has(player, crystals.defeat())) {
            talk.open(duel.page("05"));
        } else if (items.has(player, crystals.foul())) {
            talk.open(duel.page("06"));
        } else if (items.has(player, crystals.starting())) {
            talk.open(duel.page("08"));
        } else if (items.has(player, crystals.inProgress())) {
            talk.open(duel.page("09"));
        } else {
            talk.open(duel.page("01"));
        }
    }

    private void explain(QuestClick click, Duel duel) {
        click.open(duel.page(items.has(click.player(), BEGINNERS_ARCANA) ? "03" : "02"));
    }

    private void challenge(QuestClick click, Duel duel) {
        final Player player = click.player();
        final Crystals crystals = duel.crystals();
        if (items.exchange(player, Items.item(BEGINNERS_ARCANA, 1), Items.item(crystals.starting(), 1))
                .isDone()) {
            items.takeAll(player, crystals.foul(), crystals.defeat());
            ai.cast(click.npc(), player, REDUCTION_IN_RECOVERY_TIME, 0);
            click.open(duel.page("04"));
        }
    }

    private void struck(Attack hit, Duel duel) {
        final Npc opponent = hit.npc();
        final Bout bout = bouts.of(opponent);
        final Summon summon = hit.summon();
        if (hit.bySummon() && (summon == null)) {
            // Told a moment after the blow, and the summon has gone meanwhile.
            return;
        }
        if (bout.challenger != 0) {
            if (!hit.isBySummon(bout.challenger)) {
                foul(hit, duel);
            }
            return;
        }
        final int owner = hit.player().getObjectId();
        if (!hit.bySummon()) {
            bout.strikers.add(owner);
            return;
        }
        // Of the blow that kills it is told with the opponent dead already: no bout begins then.
        if (opponent.isDead()) {
            return;
        }
        if (bout.strikers.contains(owner)) {
            leave(opponent);
            return;
        }

        bout.challenger = summon.getObjectId();
        bout.owner = owner;
        Health.fillHpMp(opponent);
        final TimerScope untilItLeaves = timers.with(opponent);
        untilItLeaves.after(Duration.ofMinutes(2), () -> leave(opponent));
        untilItLeaves.every(Duration.ofSeconds(5), () -> leaveWhenAlone(opponent, bout));
        if (hasTheQuest(hit.player()) && items.has(hit.player(), duel.crystals().starting())) {
            speech.say(opponent, duel.greeting());
            items.takeAll(hit.player(), duel.crystals().starting());
            items.give(hit.player(), duel.crystals().inProgress(), 1);
            ai.attack(opponent, summon, DETERMINED);
        }
    }

    private void leaveWhenAlone(Npc opponent, Bout bout) {
        if (!(World.findObject(bout.challenger) instanceof Summon challenger) || challenger.isDead()) {
            leave(opponent);
        }
    }

    /** A dead one stays: the bout goes with the body, and the kill that is told a while after the death asks for it. */
    private void leave(Npc opponent) {
        if (!opponent.isDead()) {
            spawns.despawn(opponent);
        }
    }

    private void foul(Attack hit, Duel duel) {
        final Player player = hit.player();
        if (hasTheQuest(player) && items.has(player, duel.crystals().inProgress())) {
            speech.say(hit.npc(), NpcStringId.RULE_VIOLATION);
            items.takeAll(player, duel.crystals().inProgress());
            items.give(player, duel.crystals().foul(), 1);
        }
        leave(hit.npc());
    }

    private void won(QuestKill kill, Duel duel) {
        final Player player = kill.player();
        if ((bouts.of(kill.npc()).owner == player.getObjectId())
                && items.take(player, duel.crystals().inProgress(), 1)) {
            speech.say(kill.npc(), duel.farewell());
            items.give(player, duel.crystals().victory(), 1);
            quests.playMilestone(player);
        }
    }

    private void lost(SummonDeath death) {
        final Player player = death.summon().getOwner();
        if (!LocationUtil.checkIfInRange(REACH_OF_A_DUEL, death.killer(), death.summon(), true)
                || !hasTheQuest(player)) {
            return;
        }
        final int killer = death.killer().getId();
        DUELISTS.stream()
                .filter(duel -> duel.opponent() == killer)
                .map(Duel::crystals)
                .filter(crystals -> items.has(player, crystals.inProgress()))
                .findFirst()
                .ifPresent(crystals -> {
                    items.giveQuestItem(player, crystals.defeat(), 1);
                    items.takeAll(player, crystals.inProgress(), crystals.starting());
                });
    }

    /** Decides by the arcana, not the step: a saved character may hold all of them and still be at the duels. */
    private void judge(QuestTalk talk) {
        if (items.hasAll(talk.player(), ALL_ARCANA)) {
            reward(talk);
        } else {
            talk.open(items.has(talk.player(), BEGINNERS_ARCANA) ? "30634-11.html" : "30634-10.html");
        }
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 300_960);
        items.give(player, MARK_OF_SUMMONER, 1);
        quests.rewardExperience(player, 1_664_494, 114_220);
        talk.progress().finish();
        quests.celebrate(player);
        talk.open("30634-12.html");
    }

    private boolean hasTheQuest(Player player) {
        return quests.of(player, getClass()).isStarted();
    }

    private static int[] questItems() {
        final Stream<Integer> ofErrands = ERRANDS.stream()
                .flatMap(errand -> Stream.of(errand.list(), errand.firstTrophy(), errand.secondTrophy()));
        final Stream<Integer> ofDuels = DUELISTS.stream()
                .flatMap(duel -> Stream.of(
                        duel.arcana(),
                        duel.crystals().starting(),
                        duel.crystals().inProgress(),
                        duel.crystals().foul(),
                        duel.crystals().defeat(),
                        duel.crystals().victory()));
        return IntStream.concat(
                        IntStream.of(GALATEAS_LETTER, BEGINNERS_ARCANA),
                        Stream.concat(ofErrands, ofDuels).mapToInt(Integer::intValue))
                .toArray();
    }
}
