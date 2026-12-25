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
package app.l2nx.highfive.scripts.quests.Q00501_ProofOfClanAlliance;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.PartyDraw;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Proof of Clan Alliance (501)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00501_ProofOfClanAlliance implements Script {
    // NPCs
    private static final int SIR_KRISTOF_RODEMAI = 30756;
    private static final int STATUE_OF_OFFERING = 30757;
    private static final int ATHREA = 30758;
    private static final int KALIS = 30759;

    // Monsters
    private static final int OEL_MAHUM_WITCH_DOCTOR = 20576;
    private static final int HARIT_LIZARDMAN_SHAMAN = 20644;
    private static final int VANOR_SILENOS_SHAMAN = 20685;
    private static final int BOX_OF_ATHREA_1 = 27173;
    private static final int BOX_OF_ATHREA_2 = 27174;
    private static final int BOX_OF_ATHREA_3 = 27175;
    private static final int BOX_OF_ATHREA_4 = 27176;
    private static final int BOX_OF_ATHREA_5 = 27177;

    // Items
    private static final int HERB_OF_HARIT = 3832;
    private static final int HERB_OF_VANOR = 3833;
    private static final int HERB_OF_OEL_MAHUM = 3834;
    private static final int BLOOD_OF_EVA = 3835;
    private static final int ATHREAS_COIN = 3836;
    private static final int SYMBOL_OF_LOYALTY = 3837;
    private static final int ANTIDOTE_RECIPE_LIST = 3872;
    private static final int VOUCHER_OF_FAITH = 3873;
    private static final int ALLIANCE_MANIFESTO = 3874;
    private static final int POTION_OF_RECOVERY = 3889;

    // Skills
    private static final SkillHolder POISON_OF_DEATH = new SkillHolder(4082, 1);
    private static final SkillHolder DIE_YOU_FOOL = new SkillHolder(4083, 1);

    // Steps
    private static final int MEET_THE_WITCH = 1;
    private static final int PROVE_LOYALTY = 2;
    private static final int SURVIVE_THE_POISON = 3;
    private static final int BRING_THE_VOUCHER = 4;

    // @formatter:off
    private static final List<Location> PLACES_OF_THE_BOXES = List.of(
            new Location(102273, 103433, -3512),
            new Location(102190, 103379, -3524),
            new Location(102107, 103325, -3533),
            new Location(102024, 103271, -3500),
            new Location(102327, 103350, -3511),
            new Location(102244, 103296, -3518),
            new Location(102161, 103242, -3529),
            new Location(102078, 103188, -3500),
            new Location(102381, 103267, -3538),
            new Location(102298, 103213, -3532),
            new Location(102215, 103159, -3520),
            new Location(102132, 103105, -3513),
            new Location(102435, 103184, -3515),
            new Location(102352, 103130, -3522),
            new Location(102269, 103076, -3533),
            new Location(102186, 103022, -3541));
    // @formatter:on

    // Misc
    private static final int CLAN_LEVEL = 3;
    private static final int MEMBER_MIN_LEVEL = 40;
    private static final int SYMBOLS = 3;
    private static final int NO_LIMIT = 0;
    private static final double HERB_CHANCE = 0.1;
    private static final int PRICE_OF_A_GAME = 10_000;
    private static final int BINGOS_TO_WIN = 4;
    /** So many boxes of one game keep the next one waiting. */
    private static final int BOXES_IN_THE_WAY = 4;

    private static final Duration DYING = Duration.ofSeconds(4);
    private static final Duration STAY_OF_THE_BOXES = Duration.ofMinutes(5);
    private static final List<ItemHolder> INGREDIENTS = List.of(
            Items.item(BLOOD_OF_EVA, 1),
            Items.item(HERB_OF_VANOR, 1),
            Items.item(HERB_OF_HARIT, 1),
            Items.item(HERB_OF_OEL_MAHUM, 1));

    /** Another number each time the leader is sent for sacrifices: a new try may ask the same members again. */
    private static final QuestCounter CALL_FOR_SACRIFICE = QuestCounter.named("callForSacrifice");

    /** The call this member has made their offering for. */
    private static final CharacterValue ANSWERED_CALL =
            CharacterValue.named("Q00501_ProofOfClanAlliance", "answeredCall");

    private static final QuestCounter GAMES_BEGUN = QuestCounter.named("gamesBegun");
    /** The first game is free. */
    private static final QuestCounter GAMES_PAID = QuestCounter.named("gamesPaid");

    /** In the last game. */
    private static final QuestCounter BINGOS = QuestCounter.named("bingos");

    private static final QuestCounter BLOOD_HANDED_OUT = QuestCounter.named("bloodHandedOut");

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Speech speech;
    private final NpcAi ai;
    private final Casting casting;

    /** What stands around Athrea. */
    private final ScriptState<BoxesOut> boxesOut = ScriptState.of(BoxesOut.class, BoxesOut::new);

    private final ScriptState<Box> boxes = ScriptState.of(Box.class, Box::new);

    private static final class BoxesOut {
        private final List<CalledNpc> out = new ArrayList<>();

        private void add(Npc box, Player caller) {
            out.removeIf(other -> !other.isThere());
            final CalledNpc called = new CalledNpc();
            called.set(box, caller);
            out.add(called);
        }

        private boolean areInTheWay() {
            return out.stream().filter(CalledNpc::isThere).count() >= BOXES_IN_THE_WAY;
        }
    }

    private static final class Box {
        /** {@code null} for a box that belongs to no game. */
        private Game game;
    }

    /** @param number which of the games of this leader it is */
    @Builder(toBuilder = true)
    private record GameId(int leaderId, int number) {}

    /** One game with all its boxes. */
    @RequiredArgsConstructor
    private static final class Game {
        private final GameId id;
        private int unbroken = PLACES_OF_THE_BOXES.size();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 501)
                .items(
                        ANTIDOTE_RECIPE_LIST,
                        VOUCHER_OF_FAITH,
                        HERB_OF_HARIT,
                        HERB_OF_VANOR,
                        HERB_OF_OEL_MAHUM,
                        BLOOD_OF_EVA,
                        ATHREAS_COIN,
                        SYMBOL_OF_LOYALTY);

        registerKristof(quest);
        registerKalis(quest);
        registerTheStatue(on, quest);
        registerAthrea(on, quest);

        on.npc(OEL_MAHUM_WITCH_DOCTOR).kill(kill -> findAHerb(kill, HERB_OF_OEL_MAHUM));
        on.npc(HARIT_LIZARDMAN_SHAMAN).kill(kill -> findAHerb(kill, HERB_OF_HARIT));
        on.npc(VANOR_SILENOS_SHAMAN).kill(kill -> findAHerb(kill, HERB_OF_VANOR));
        on.npc(BOX_OF_ATHREA_1, BOX_OF_ATHREA_2, BOX_OF_ATHREA_3, BOX_OF_ATHREA_4, BOX_OF_ATHREA_5)
                .kill(this::breakABox);
    }

    private void registerKristof(QuestRegistration quest) {
        quest.start(SIR_KRISTOF_RODEMAI)
                .requires(Player::isClanLeader, "30756-05.html")
                .requires(player -> player.getClan().getLevel() >= CLAN_LEVEL, "30756-01.html")
                .requires(player -> player.getClan().getLevel() <= CLAN_LEVEL, "30756-02.html")
                .requires(player -> !items.has(player, ALLIANCE_MANIFESTO), "30756-03.html")
                .offer("30756-04.html")
                .pages("30756-06.html", "30756-08.html")
                .accept("30756-07.html");
        quest.talk(SIR_KRISTOF_RODEMAI)
                .atStep(MEET_THE_WITCH, PROVE_LOYALTY, SURVIVE_THE_POISON)
                .open("30756-10.html");
        quest.talk(SIR_KRISTOF_RODEMAI).atStep(BRING_THE_VOUCHER).run(this::reward);
        quest.talkAfterwards(SIR_KRISTOF_RODEMAI, player -> items.has(player, ALLIANCE_MANIFESTO))
                .open("30756-03.html");
    }

    private void registerKalis(QuestRegistration quest) {
        quest.talk(KALIS).atStep(MEET_THE_WITCH).open("30759-01.html");
        quest.link(KALIS, "30759-02.html").atStep(MEET_THE_WITCH).open();
        quest.link(KALIS, "30759-03.html").atStep(MEET_THE_WITCH).run(click -> {
            callForSacrifices(click.progress());
            click.progress().advanceTo(PROVE_LOYALTY);
            click.open("30759-03.html");
        });
        quest.link(KALIS, "30759-04.html").atStep(MEET_THE_WITCH, PROVE_LOYALTY).open();
        quest.talk(KALIS)
                .atStep(PROVE_LOYALTY)
                .run(talk -> talk.open(
                        items.count(talk.player(), SYMBOL_OF_LOYALTY) < SYMBOLS ? "30759-05.html" : "30759-06.html"));
        quest.link(KALIS, "30759-07.html").atStep(PROVE_LOYALTY).run(this::drinkThePoison);
        quest.talk(KALIS).atStep(SURVIVE_THE_POISON).run(this::askForTheAntidote);
        quest.talk(KALIS).atStep(BRING_THE_VOUCHER).open("30759-11.html");
        quest.giveAgain(items, KALIS, VOUCHER_OF_FAITH, BRING_THE_VOUCHER);
        quest.talkToHelper(KALIS, member -> progressOfTheLeader(member) != null, talk -> talk.open("30759-12.html"));
    }

    private void registerTheStatue(ScriptRegistration on, QuestRegistration quest) {
        quest.start(STATUE_OF_OFFERING).closed("30757-06.html");
        quest.talk(STATUE_OF_OFFERING).atAnyStep().run(talk -> talk.open(pageOfTheStatue(talk.player())));
        quest.talkToHelper(
                STATUE_OF_OFFERING,
                member -> leaderAtStep(member, PROVE_LOYALTY) != null,
                talk -> talk.open(pageOfTheStatue(talk.player())));
        on.npc(STATUE_OF_OFFERING).pages("30757-05.html");
        on.npc(STATUE_OF_OFFERING).link("30757-04.html", this::makeTheOffering);
    }

    private void registerAthrea(ScriptRegistration on, QuestRegistration quest) {
        quest.talk(ATHREA).atAnyStep().run(talk -> askAthrea(talk.player(), talk::open, talk::openNothingHere));
        quest.talkToHelper(
                ATHREA,
                member -> leaderAtStep(member, SURVIVE_THE_POISON) != null,
                talk -> askAthrea(talk.player(), talk::open, talk::openNothingHere));
        on.npc(ATHREA).pages("30758-02.html", "30758-04.html");
        on.npc(ATHREA).link("30758-03.html", this::beginAGame);
        on.npc(ATHREA).link("30758-07.html", this::payForAGame);
    }

    /** @return {@code null} when the leader of the clan is not in the game or not on the quest */
    private QuestProgress progressOfTheLeader(Player member) {
        final Clan clan = member.getClan();
        final Player leader = clan == null ? null : clan.getLeaderPlayer();
        if ((leader == null) || !leader.isOnline()) {
            return null;
        }

        final QuestProgress progress = quests.of(leader, getClass());
        return progress.isStarted() ? progress : null;
    }

    /** @return as {@link #progressOfTheLeader}, {@code null} also for a leader at another step */
    private QuestProgress leaderAtStep(Player member, int step) {
        final QuestProgress progress = progressOfTheLeader(member);
        return (progress != null) && progress.isAtStep(step) ? progress : null;
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, VOUCHER_OF_FAITH, 1)) {
            talk.open("30756-10.html");
            return;
        }

        items.give(player, ALLIANCE_MANIFESTO, 1);
        quests.rewardExperience(player, 0, 120_000);
        talk.progress().finish();
        talk.open("30756-09.html");
    }

    private void drinkThePoison(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, SYMBOL_OF_LOYALTY, SYMBOLS)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, SYMBOL_OF_LOYALTY);
        items.give(player, ANTIDOTE_RECIPE_LIST, 1);
        final QuestProgress progress = click.progress();
        progress.set(GAMES_BEGUN, 0);
        progress.set(GAMES_PAID, 0);
        progress.set(BINGOS, 0);
        progress.set(BLOOD_HANDED_OUT, 0);
        progress.advanceTo(SURVIVE_THE_POISON);
        casting.cast(click.npc(), player, POISON_OF_DEATH);
        click.open("30759-07.html");
    }

    private void askForTheAntidote(QuestTalk talk) {
        final Player player = talk.player();
        if (casting.levelOn(player, POISON_OF_DEATH.getSkillId()) == 0) {
            items.takeAll(player, ANTIDOTE_RECIPE_LIST);
            talk.progress().advanceQuietlyTo(MEET_THE_WITCH);
            talk.open("30759-09.html");
        } else if ((talk.progress().get(BLOOD_HANDED_OUT) == 1) && items.take(player, INGREDIENTS)) {
            items.takeAll(player, BLOOD_OF_EVA, HERB_OF_VANOR, HERB_OF_HARIT, HERB_OF_OEL_MAHUM, ANTIDOTE_RECIPE_LIST);
            items.give(player, VOUCHER_OF_FAITH, 1);
            items.give(player, POTION_OF_RECOVERY, 1);
            talk.progress().advanceTo(BRING_THE_VOUCHER);
            talk.open("30759-08.html");
        } else {
            talk.open("30759-10.html");
        }
    }

    private String pageOfTheStatue(Player visitor) {
        final String refusal = refusalOfTheStatue(visitor);
        return refusal == null ? "30757-01.html" : refusal;
    }

    /** @return {@code null} for a member who may make their offering */
    private String refusalOfTheStatue(Player visitor) {
        final QuestProgress progress = leaderAtStep(visitor, PROVE_LOYALTY);
        if (progress == null) {
            return "30757-06.html";
        }
        if (visitor.isClanLeader()) {
            return "30757-01a.html";
        }
        if (visitor.getLevel() < MEMBER_MIN_LEVEL) {
            return "30757-02.html";
        }
        return hasAnswered(visitor, progress.get(CALL_FOR_SACRIFICE)) ? "30757-01b.html" : null;
    }

    private static void callForSacrifices(QuestProgress progress) {
        progress.set(CALL_FOR_SACRIFICE, ClockBridge.random().nextInt(1, Integer.MAX_VALUE));
    }

    private static boolean hasAnswered(Player member, int call) {
        return (call != 0) && (ANSWERED_CALL.of(member) == call);
    }

    /** Four of ten are believed at once, the others have to die for it. */
    private void makeTheOffering(Click click) {
        final Player member = click.player();
        final String refusal = refusalOfTheStatue(member);
        if (refusal != null) {
            click.open(refusal);
            return;
        }

        final QuestProgress progress = progressOfTheLeader(member);
        if (progress.get(CALL_FOR_SACRIFICE) == 0) {
            // The leader was sent for them before the calls had numbers.
            callForSacrifices(progress);
        }
        final int call = progress.get(CALL_FOR_SACRIFICE);
        if (ClockBridge.random().nextInt(10) < 4) {
            giveTheSymbol(member, call);
            click.open("30757-04.html");
            return;
        }

        final Npc statue = click.npc();
        casting.cast(statue, member, DIE_YOU_FOOL);
        timers.with(statue, member).after(DYING, () -> {
            if (member.isDead() && !hasAnswered(member, call)) {
                giveTheSymbol(member, call);
            }
        });
        click.open("30757-03.html");
    }

    private void giveTheSymbol(Player member, int call) {
        ANSWERED_CALL.set(member, call);
        items.give(member, SYMBOL_OF_LOYALTY, 1);
    }

    private void askAthrea(Player visitor, Consumer<String> open, Runnable openNothingHere) {
        final QuestProgress progress = leaderAtStep(visitor, SURVIVE_THE_POISON);
        if (progress == null) {
            openNothingHere.run();
        } else if (progress.get(BLOOD_HANDED_OUT) == 1) {
            open.accept("30758-09.html");
        } else if (progress.get(BINGOS) >= BINGOS_TO_WIN) {
            progress.set(BLOOD_HANDED_OUT, 1);
            items.give(visitor, BLOOD_OF_EVA, 1);
            open.accept("30758-08.html");
        } else if (progress.get(GAMES_BEGUN) == 0) {
            open.accept("30758-01.html");
        } else {
            open.accept(isAGameOpen(progress) ? "30758-07.html" : "30758-05.html");
        }
    }

    /** The first one, or one that is paid. */
    private static boolean isAGameOpen(QuestProgress progress) {
        return progress.get(GAMES_BEGUN) <= progress.get(GAMES_PAID);
    }

    private void beginAGame(Click click) {
        final Player visitor = click.player();
        final QuestProgress progress = leaderAtStep(visitor, SURVIVE_THE_POISON);
        if ((progress == null) || !isAGameOpen(progress)) {
            askAthrea(visitor, click::open, click::openNothingHere);
        } else if (boxesOut.of(click.npc()).areInTheWay()) {
            click.open("30758-03a.html");
        } else {
            final int number = progress.get(GAMES_BEGUN) + 1;
            progress.set(GAMES_BEGUN, number);
            progress.set(BINGOS, 0);
            putOutTheBoxes(click.npc(), visitor, number);
            click.open("30758-03.html");
        }
    }

    private void putOutTheBoxes(Npc athrea, Player caller, int number) {
        final Game game = new Game(GameId.builder()
                .leaderId(caller.getClan().getLeaderPlayer().getObjectId())
                .number(number)
                .build());
        for (Location place : PLACES_OF_THE_BOXES) {
            final int kind = ClockBridge.random().nextInt(BOX_OF_ATHREA_1, BOX_OF_ATHREA_5 + 1);
            final Npc box = spawns.spawn(kind, place);
            ai.pause(box);
            ai.letWander(box, false);
            boxes.of(box).game = game;
            boxesOut.of(athrea).add(box, caller);
            timers.with(box).after(STAY_OF_THE_BOXES, () -> {
                // The kill is told a while after the death.
                if (!box.isDead()) {
                    spawns.despawn(box);
                }
            });
        }
    }

    private void payForAGame(Click click) {
        final Player visitor = click.player();
        final QuestProgress progress = leaderAtStep(visitor, SURVIVE_THE_POISON);
        if ((progress == null) || isAGameOpen(progress) || (progress.get(BINGOS) >= BINGOS_TO_WIN)) {
            askAthrea(visitor, click::open, click::openNothingHere);
        } else if (boxesOut.of(click.npc()).areInTheWay()) {
            click.open("30758-03a.html");
        } else if (items.take(visitor, Inventory.ADENA_ID, PRICE_OF_A_GAME)) {
            progress.set(GAMES_PAID, progress.get(GAMES_BEGUN));
            click.open("30758-07.html");
        } else {
            click.open("30758-06.html");
        }
    }

    /** One of four is a hit, and each one as soon as all that are left are needed: who breaks all boxes wins. */
    private void breakABox(Kill kill) {
        final Npc box = kill.npc();
        final Game game = boxes.of(box).game;
        if (game == null) {
            return;
        }

        final int left = game.unbroken--;
        final Player leader = World.getPlayer(game.id.leaderId());
        final QuestProgress progress = leader == null ? null : quests.of(leader, getClass());
        if ((progress == null)
                || !progress.isAtStep(SURVIVE_THE_POISON)
                || (progress.get(GAMES_BEGUN) != game.id.number())) {
            return;
        }

        final int bingos = progress.get(BINGOS);
        final int missing = BINGOS_TO_WIN - bingos;
        if ((missing > 0) && ((left <= missing) || (ClockBridge.random().nextInt(4) == 0))) {
            progress.set(BINGOS, bingos + 1);
            speech.say(box, NpcStringId.BINGO);
        }
    }

    /** For one of the party whose leader is waiting for the antidote. */
    private void findAHerb(Kill kill, int herb) {
        final Player finder = PartyDraw.draw(
                kill.player(),
                kill.npc(),
                member -> member.isOnline() && (leaderAtStep(member, SURVIVE_THE_POISON) != null));
        if (finder != null) {
            items.collect(finder, kill.npc(), herb, 1, NO_LIMIT, HERB_CHANCE);
        }
    }
}
