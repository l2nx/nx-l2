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
package app.l2nx.highfive.scripts.events.SavingSanta;

import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.event.EventRegistration;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.AccountValues;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Fighters;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;

/**
 * Saving Santa: trees and hats at Santa's helpers, and Santa, whom Thomas D. Turkey has caught.<br>
 * http://legacy.lineage2.com/archive/2008/12/saving_santa_ev.html
 *
 * @author Zoey76, Mobius
 */
@RequiredArgsConstructor
public final class SavingSanta implements Script {
    private static final int SANTAS_HELPER = 31863;
    private static final int SPECIAL_CHRISTMAS_TREE = 13007;
    private static final int THOMAS_D_TURKEY = 13183;
    private static final int SANTA = 104;
    private static final int SLED = 105;

    private static final int CHRISTMAS_TREE = 5560;

    private static final int WEAPON_TICKET = 20107;
    private static final int BETTER_WEAPON_TICKET = 20108;
    private static final String NO_TICKET = "savingsanta-noweapon.htm";
    private static final int ENCHANT_OF_THE_BETTER = 10;
    private static final int LEAST_ENCHANT = 4;
    private static final int MOST_ENCHANT = 16;

    /** In the order of the numbers in the links. */
    private static final List<Integer> WEAPONS =
            List.of(14621, 14622, 14625, 14623, 14624, 14630, 14631, 14628, 14627, 14626, 14674, 14632, 14634, 14633);

    private static final int CHRISTMAS_FESTIVAL = 23017;
    private static final int LOOK_MILLIS = 2000;

    private static final int GIFT = 20101;
    private static final int BETTER_GIFT = 20102;
    private static final int BETTER_GIFT_PERCENT = 9;

    private static final SkillHolder OF_THE_TREE = new SkillHolder(2139, 1);
    private static final Duration BETWEEN_BLESSINGS_OF_THE_TREE = Duration.ofSeconds(9);
    /** Along both axes, at any height. */
    private static final int FROM_THE_TREE = 60;

    private static final int AROUND_THE_TREE = 1000;

    private static final Location PLACE_OF_THOMAS = new Location(117935, -126003, -2585, 54625);
    private static final Duration UNTIL_THOMAS_COMES = Duration.ofSeconds(1);
    private static final Duration BETWEEN_VISITS_OF_THOMAS = Duration.ofHours(4);
    private static final Duration A_VISIT_OF_THOMAS = Duration.ofMinutes(30);

    private static final SkillHolder CALL = new SkillHolder(6116, 1);
    /** Its level is scissors, rock or paper: each beats the one before it, and the first beats the last. */
    private static final int CHOICE = 6100;
    /** As {@link #CHOICE}; the hat lays it on the player. */
    private static final int CHOICE_OF_A_PLAYER = 23019;

    private static final int CHOICES = 3;
    private static final Duration UNTIL_THE_FIRST_CALL = Duration.ofSeconds(15);
    private static final Duration FROM_THE_CALL_TO_THE_CHOICE = Duration.ofSeconds(4);
    private static final Duration FROM_THE_CHOICE_TO_THE_CALL = Duration.ofSeconds(13);
    private static final Duration A_CHOICE = Duration.ofSeconds(3);
    private static final int AROUND_THOMAS = 600;

    /** Its level is the number of wins in a row. */
    private static final int WIN = 23022;

    private static final Duration A_WIN_COUNTS = Duration.ofMinutes(2);
    private static final int WINS_FOR_SANTA = 4;

    private static final int LOSS = 23023;
    private static final int LOOK_OF_AN_ANSWER_MILLIS = 3000;
    private static final SkillHolder MISTAKE_OF_THE_TURKEY = new SkillHolder(23018, 1);

    private static final Duration A_SLED = Duration.ofSeconds(12);
    private static final Duration UNTIL_THE_GESTURE_OF_THE_SLED = Duration.ofSeconds(7);

    private static final CharacterValue REWARDED_AT = CharacterValue.named("SavingSanta", "rewardedAt");
    private static final Duration BETWEEN_LOOKS_FOR_FIGHTERS = Duration.ofMinutes(2);
    private static final Duration BETWEEN_VISITS_OF_SANTA = Duration.ofHours(12);
    private static final Duration A_VISIT_OF_SANTA = Duration.ofSeconds(30);
    private static final int MIN_LEVEL_FOR_SANTA = 20;
    /** From the player, along each axis. */
    private static final int BESIDE_THE_PLAYER = 50;

    private static final List<NpcStringId> BOASTS = List.of(
            NpcStringId.IT_S_HURTING_I_M_IN_PAIN_WHAT_CAN_I_DO_FOR_THE_PAIN,
            NpcStringId.NO_WHEN_I_LOSE_THAT_ONE_I_LL_BE_IN_MORE_PAIN,
            NpcStringId.HAHAHAH_I_CAPTURED_SANTA_CLAUS_THERE_WILL_BE_NO_GIFTS_THIS_YEAR,
            NpcStringId.NOW_WHY_DON_T_YOU_TAKE_UP_THE_CHALLENGE,
            NpcStringId.COME_ON_I_LL_TAKE_ALL_OF_YOU_ON,
            NpcStringId.HOW_ABOUT_IT_I_THINK_I_WON);

    private static final List<NpcStringId> TO_THE_LOSERS =
            List.of(NpcStringId.NOW_THOSE_OF_YOU_WHO_LOST_GO_AWAY, NpcStringId.WHAT_A_BUNCH_OF_LOSERS);

    private static final List<NpcStringId> AFTER_A_WIN =
            List.of(NpcStringId.AH_OKAY, NpcStringId.AGH_I_WASN_T_GOING_TO_DO_THAT, NpcStringId.YOU_RE_CURSED_OH_WHAT);

    private static final List<NpcStringId> FAREWELLS =
            List.of(NpcStringId.I_HAVE_TO_RELEASE_SANTA_HOW_INFURIATING, NpcStringId.I_HATE_HAPPY_MERRY_CHRISTMAS);

    private record Part(int itemId, String name, long count) {}

    /**
     * @param icon as the client names it
     * @param button its words
     * @param purchase the link of the button
     * @param currency what is missing, in words
     */
    private record Offer(
            String link,
            String title,
            String icon,
            List<Part> cost,
            int goods,
            String button,
            String purchase,
            String currency,
            MessageKey notEnough) {}

    private static final String ICON_OF_A_HAT = "Icon.Accessory_santas_cap_i00";

    private static final List<Offer> OFFERS = List.of(
            new Offer(
                    "Tree",
                    "Christmas Tree",
                    "Icon.etc_x_mas_tree_i00",
                    List.of(
                            new Part(5556, "Star Ornament", 4),
                            new Part(5557, "Bead Ornament", 4),
                            new Part(5558, "Fir Tree Branch", 10),
                            new Part(5559, "Flower Pot", 1)),
                    CHRISTMAS_TREE,
                    "Get the tree",
                    "buyTree",
                    "items",
                    MessageKey.INCORRECT_ITEM_COUNT),
            new Offer(
                    "SantaHat",
                    "Santa's Hat",
                    ICON_OF_A_HAT,
                    List.of(new Part(CHRISTMAS_TREE, "Christmas Tree", 10)),
                    7836,
                    "Get the hat",
                    "buyHat",
                    "items",
                    MessageKey.INCORRECT_ITEM_COUNT),
            new Offer(
                    "SavingSantaHat",
                    "Saving Santa's Hat",
                    ICON_OF_A_HAT,
                    List.of(new Part(Inventory.ADENA_ID, "Adena", 50000)),
                    20100,
                    "Get the hat",
                    "buySavingHat",
                    "Adena",
                    MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA));

    private static final ScriptState<Captivity> SANTAS_CAPTIVITY = ScriptState.of(Captivity.class, Captivity::new);
    private static final ScriptState<Visit> VISITS_OF_THOMAS = ScriptState.of(Visit.class, Visit::new);

    private final AccountValues accountValues;
    private final Events events;
    private final Fighters fighters;
    private final Items items;
    private final Casting casting;
    private final Messages messages;
    private final Neighbours neighbours;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    /** On the life of the event. */
    private static final class Captivity {
        /** Until Thomas comes for the first time, and after each rescue. */
        private boolean santaIsFree = true;

        /** Runs from a rescue on; {@code null} before the first. */
        private TimerScope visits;

        /** The next visit brings one. */
        private boolean betterGiftDue;

        /** What the store has answered, and each visit since. */
        private final Map<UUID, Long> lastVisitsByAccountId = new HashMap<>();

        /** Pieces that join the queue after Thomas has come run all the same. */
        private boolean isVisiting() {
            return santaIsFree && (visits != null) && visits.isRunning();
        }
    }

    /** On Thomas: the wins in a row belong to one visit of his. What the player shows of them is only for the eye. */
    private static final class Visit {
        private final Map<Integer, Streak> streaksByPlayerHandle = new HashMap<>();
    }

    /** @param end of the wins when no other follows */
    private record Streak(int wins, TimerScope end) {}

    /** Who shows what when Thomas begins his choice. */
    private record Challenge(int playerHandle, int choice) {}

    @Override
    public void register(ScriptRegistration on) {
        final EventRegistration event = events.define(on);
        event.begun(() -> timers.with(event.life())
                .every(UNTIL_THOMAS_COMES, BETWEEN_VISITS_OF_THOMAS, () -> bringThomas(event)));
        event.npc(SPECIAL_CHRISTMAS_TREE).spawn(this::letItBless);
        event.npc(THOMAS_D_TURKEY, SANTA, SLED).firstTalk(_ -> {});

        final NpcHooks helper = event.npc(SANTAS_HELPER)
                .firstTalk("savingsanta.htm")
                .link("HolidayFestival", click -> blessWhileSantaIsFree(click, event))
                .link("getWeapon", this::offerWeapons);
        for (Offer offer : OFFERS) {
            helper.link(offer.link(), click -> open(click, offer)).link(offer.purchase(), click -> sell(click, offer));
        }
        for (int i = 0; i < WEAPONS.size(); i++) {
            final int weapon = WEAPONS.get(i);
            helper.link("weapon_" + (i + 1), click -> exchangeTicket(click, weapon));
        }
    }

    private void open(Click click, Offer offer) {
        final Player player = click.player();
        final boolean enough =
                offer.cost().stream().allMatch(part -> items.count(player, part.itemId()) >= part.count());
        final String cost = offer.cost().stream()
                .map(part -> rowOf(part, items.count(player, part.itemId())))
                .collect(Collectors.joining());
        click.open(
                "savingsanta-offer.htm",
                Map.of("title", offer.title(), "icon", offer.icon()),
                Map.of(
                        "cost",
                        cost,
                        "deal",
                        enough ? buttonOf(offer) : "<br><br>You do not have enough " + offer.currency() + "."));
    }

    private static String rowOf(Part part, long held) {
        final String mark = held < part.count() ? "<font color=8ae2ffb>NO</font>" : "<font color=0FF000>OK</font>";
        return "<tr><td>" + part.name() + "</td><td width=40>" + held + "</td><td width=40>" + mark + "</td></tr>";
    }

    private static String buttonOf(Offer offer) {
        return "<br><table width=260><tr><td><center><button value=\"" + offer.button()
                + "\" action=\"bypass -h Script SavingSanta " + offer.purchase()
                + "\" width=110 height=20 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></center></td></tr></table>";
    }

    private void sell(Click click, Offer offer) {
        final Player player = click.player();
        player.tell(QuestSound.ITEMSOUND_QUEST_MIDDLE.getEvent());
        final List<ItemHolder> cost = offer.cost().stream()
                .map(part -> item(part.itemId(), part.count()))
                .toList();
        if (items.exchange(player, cost, List.of(item(offer.goods(), 1))) == Items.Exchanged.NOT_ENOUGH) {
            messages.show(player, offer.notEnough());
        }
    }

    private void blessWhileSantaIsFree(Click click, EventRegistration event) {
        if (!SANTAS_CAPTIVITY.of(event.life()).santaIsFree) {
            click.open("savingsanta-nobuff.htm");
            return;
        }
        final Player player = click.player();
        Replication.emit(click.npc(), SkillAnimationPlayed.of(click.npc(), player, CHRISTMAS_FESTIVAL, 1, LOOK_MILLIS));
        casting.strike(player, player, new SkillHolder(CHRISTMAS_FESTIVAL, 1));
    }

    private void offerWeapons(Click click) {
        final Player player = click.player();
        final boolean hasATicket = items.has(player, WEAPON_TICKET) || items.has(player, BETTER_WEAPON_TICKET);
        click.open(hasATicket ? "savingsanta-weapon.htm" : NO_TICKET);
    }

    private void exchangeTicket(Click click, int weapon) {
        final Player player = click.player();
        if (items.take(player, BETTER_WEAPON_TICKET, 1)) {
            items.giveEnchanted(player, weapon, ENCHANT_OF_THE_BETTER);
        } else if (items.take(player, WEAPON_TICKET, 1)) {
            items.giveEnchanted(player, weapon, ClockBridge.random().nextInt(LEAST_ENCHANT, MOST_ENCHANT + 1));
        } else {
            click.open(NO_TICKET);
        }
    }

    /** Whoever stands there, as long as it does. */
    private void letItBless(Npc tree) {
        timers.with(tree)
                .every(
                        BETWEEN_BLESSINGS_OF_THE_TREE,
                        () -> neighbours.forEach(tree, AROUND_THE_TREE, Player.class, player -> {
                            if ((Math.abs(player.getX() - tree.getX()) < FROM_THE_TREE)
                                    && (Math.abs(player.getY() - tree.getY()) < FROM_THE_TREE)) {
                                casting.strike(tree, player, OF_THE_TREE);
                            }
                        }));
    }

    private void bringThomas(EventRegistration event) {
        final Captivity captivity = SANTAS_CAPTIVITY.of(event.life());
        captivity.santaIsFree = false;
        if (captivity.visits != null) {
            captivity.visits.cancelAll();
        }
        final Npc thomas = spawns.spawn(THOMAS_D_TURKEY, PLACE_OF_THOMAS);
        messages.showToEverybody(MessageKey.THOMAS_D_TURKEY_HAS_APPEARED_PLEASE_SAVE_SANTA);
        // He goes at his time, also after the end of the event, but plays no more then.
        timers.with(thomas).after(A_VISIT_OF_THOMAS, () -> leave(thomas, event));
        final TimerScope game = timers.with(event.life());
        Lives.whenOver(thomas, game::cancelAll);
        game.after(UNTIL_THE_FIRST_CALL, () -> callForPlayers(thomas, game, event));
    }

    private void leave(Npc thomas, EventRegistration event) {
        spawns.despawn(thomas);
        // Of an event that is over nothing is known any more, and nothing is told.
        if (!SANTAS_CAPTIVITY.of(event.life()).santaIsFree) {
            messages.showToEverybody(MessageKey.YOU_DID_NOT_RESCUE_SANTA_AND_THOMAS_D_TURKEY_HAS_DISAPPEARED);
        }
    }

    private void callForPlayers(Npc thomas, TimerScope game, EventRegistration event) {
        game.after(FROM_THE_CALL_TO_THE_CHOICE, () -> choose(thomas, game, event));
        casting.cast(thomas, CALL);
        boast(thomas);
    }

    private void choose(Npc thomas, TimerScope game, EventRegistration event) {
        game.after(FROM_THE_CHOICE_TO_THE_CALL, () -> callForPlayers(thomas, game, event));
        final int choice = 1 + ClockBridge.random().nextInt(CHOICES);
        casting.cast(thomas, new SkillHolder(CHOICE, choice));
        boast(thomas);

        // No script hears of the end of this cast. Each answer is shown to the whole crowd, so they take turns; they
        // end with Thomas.
        final List<Challenge> challenges = challengesTo(thomas);
        game.after(
                A_CHOICE,
                () -> challenges.forEach(challenge -> game.inTurn(() -> answer(thomas, choice, challenge, event))));
    }

    private void boast(Npc thomas) {
        sayOneOf(thomas, BOASTS);
    }

    private void sayOneOf(Npc thomas, List<NpcStringId> lines) {
        speech.say(thomas, lines.get(ClockBridge.random().nextInt(lines.size())));
    }

    private List<Challenge> challengesTo(Npc thomas) {
        final List<Challenge> challenges = new ArrayList<>();
        neighbours.forEach(thomas, AROUND_THOMAS, Player.class, player -> {
            // Stored with the character, it may outlast the wins it tells of.
            if (!VISITS_OF_THOMAS.of(thomas).streaksByPlayerHandle.containsKey(player.getObjectId())) {
                endTheEffectOfTheWins(player);
            }
            final int choice = casting.levelOn(player, CHOICE_OF_A_PLAYER);
            if (choice > 0) {
                challenges.add(new Challenge(player.getObjectId(), choice));
            }
        });
        return challenges;
    }

    private void answer(Npc thomas, int choice, Challenge challenge, EventRegistration event) {
        // One of the same round may have rescued Santa a moment ago.
        if (SANTAS_CAPTIVITY.of(event.life()).santaIsFree) {
            return;
        }
        final boolean drawn = challenge.choice() == choice;
        final boolean won = challenge.choice() == choice % CHOICES + 1;
        if (!drawn && !won) {
            loseTheWins(thomas, challenge.playerHandle());
        }
        final Player player = World.getPlayer(challenge.playerHandle());
        if (player == null) {
            return;
        }
        if (drawn) {
            speech.say(thomas, NpcStringId.OH_I_M_BORED);
        } else if (won) {
            concedeTo(player, thomas, event);
        } else {
            sayOneOf(thomas, TO_THE_LOSERS);
            show(player, LOSS, 1);
            endTheEffectOfTheWins(player);
        }
    }

    private void endTheEffectOfTheWins(Player player) {
        casting.end(player, new SkillHolder(WIN, 1));
    }

    private static void show(Player player, int skill, int level) {
        Replication.emit(player, SkillAnimationPlayed.of(player, skill, level, LOOK_OF_AN_ANSWER_MILLIS));
    }

    private void concedeTo(Player player, Npc thomas, EventRegistration event) {
        final int wins = countOneMore(thomas, player.getObjectId());
        show(player, WIN, wins);
        // First: one of more wins, which have run out since the choice, would not give way.
        endTheEffectOfTheWins(player);
        if (wins == WINS_FOR_SANTA) {
            freeSanta(player, thomas, SANTAS_CAPTIVITY.of(event.life()), event);
            return;
        }
        casting.strike(player, player, new SkillHolder(WIN, wins));
        if (wins < WINS_FOR_SANTA - 1) {
            sayOneOf(thomas, AFTER_A_WIN);
        } else {
            speech.say(thomas, NpcStringId.STOP_IT_NO_MORE_I_DID_IT_BECAUSE_I_WAS_TOO_LONELY);
            casting.strike(player, player, MISTAKE_OF_THE_TURKEY);
        }
    }

    private int countOneMore(Npc thomas, int playerHandle) {
        final int wins = loseTheWins(thomas, playerHandle) + 1;
        final TimerScope end = timers.with(thomas);
        VISITS_OF_THOMAS.of(thomas).streaksByPlayerHandle.put(playerHandle, new Streak(wins, end));
        end.after(A_WIN_COUNTS, () -> loseTheWins(thomas, playerHandle));
        return wins;
    }

    /** @return how many there were */
    private static int loseTheWins(Npc thomas, int playerHandle) {
        final Streak streak = VISITS_OF_THOMAS.of(thomas).streaksByPlayerHandle.remove(playerHandle);
        if (streak == null) {
            return 0;
        }
        streak.end().cancelAll();
        return streak.wins();
    }

    private void freeSanta(Player rescuer, Npc thomas, Captivity captivity, EventRegistration event) {
        captivity.santaIsFree = true;
        messages.showToEverybody(MessageKey.YOU_HAVE_DEFEATED_THOMAS_D_TURKEY_AND_RESCUED_SANTA);
        sayOneOf(thomas, FAREWELLS);
        spawns.despawn(thomas);
        sendTheSled(rescuer);

        final boolean better = ClockBridge.random().nextInt(100) >= 100 - BETTER_GIFT_PERCENT;
        captivity.betterGiftDue |= better;
        items.give(rescuer, better ? BETTER_GIFT : GIFT, 1);

        captivity.visits = timers.with(event.life());
        captivity.visits.every(
                BETWEEN_LOOKS_FOR_FIGHTERS, () -> fighters.visitPlayers(player -> lookAt(player, captivity)));
    }

    private void sendTheSled(Player rescuer) {
        final Npc sled = spawns.spawn(SLED, PLACE_OF_THOMAS);
        speech.shout(sled, NpcStringId.MESSAGE_FROM_SANTA_CLAUS_MANY_BLESSINGS_TO_S1_WHO_SAVED_ME, rescuer.getName());
        speech.say(sled, NpcStringId.OH_HO_HO_MERRY_CHRISTMAS);
        final TimerScope stay = timers.with(sled);
        stay.after(UNTIL_THE_GESTURE_OF_THE_SLED, () -> gesture(sled, 1));
        stay.after(A_SLED, () -> spawns.despawn(sled));
    }

    private static void gesture(Npc npc, int gesture) {
        Replication.emit(npc, GestureShown.of(npc, gesture));
    }

    private void lookAt(Player player, Captivity captivity) {
        if (!player.isOnline()
                || (player.getLevel() < MIN_LEVEL_FOR_SANTA)
                || player.isInsideZone(ZoneId.PEACE)
                || player.isFlyingMounted()) {
            return;
        }

        final UUID accountId = player.getAccountId();
        final Long lastAt = captivity.lastVisitsByAccountId.get(accountId);
        if (lastAt != null) {
            visitWhenDue(player, lastAt, captivity);
            return;
        }
        accountValues.findStored(player, REWARDED_AT, storedAt -> {
            // Another character of the account may have had a visit since the question.
            captivity.lastVisitsByAccountId.merge(accountId, storedAt, Math::max);
            // Many answers may come in one pass.
            captivity.visits.inTurn(() -> lookAt(player, captivity));
        });
    }

    /** Once in twelve hours for all characters of the account. */
    private void visitWhenDue(Player player, long lastAt, Captivity captivity) {
        final long now = ClockBridge.wallMillis();
        if (captivity.isVisiting() && (now - lastAt >= BETWEEN_VISITS_OF_SANTA.toMillis())) {
            captivity.lastVisitsByAccountId.put(player.getAccountId(), now);
            REWARDED_AT.set(player, now);
            visit(player, captivity);
        }
    }

    private void visit(Player player, Captivity captivity) {
        final int x = player.getX() + offset();
        final int y = player.getY() + offset();
        final int heading = LocationUtil.calculateHeadingFrom(x, y, player.getX(), player.getY());
        final Npc santa = spawns.spawn(SANTA, new Location(x, y, player.getZ(), heading), player.getInstanceId());
        timers.with(santa).after(A_VISIT_OF_SANTA, () -> spawns.despawn(santa));

        final TimerScope visit = timers.with(santa, player);
        visit.after(Duration.ofMillis(500), () -> gesture(santa, 3));
        visit.after(Duration.ofSeconds(10), () -> {
            gesture(santa, 1);
            speech.say(santa, NpcStringId.MERRY_CHRISTMAS_THANK_YOU_FOR_RESCUING_ME_FROM_THAT_WRETCHED_TURKEY);
        });
        visit.after(
                Duration.ofSeconds(15), () -> speech.say(santa, NpcStringId.I_HAVE_A_GIFT_FOR_S1, player.getName()));
        visit.after(Duration.ofSeconds(20), () -> handOver(santa, player, captivity));
    }

    private static int offset() {
        return ClockBridge.random().nextBoolean() ? BESIDE_THE_PLAYER : -BESIDE_THE_PLAYER;
    }

    private void handOver(Npc santa, Player player, Captivity captivity) {
        gesture(santa, 2);
        speech.say(
                santa,
                captivity.betterGiftDue
                        ? NpcStringId.TAKE_A_LOOK_AT_THE_INVENTORY_PERHAPS_THERE_MIGHT_BE_A_BIG_PRESENT
                        : NpcStringId.TAKE_A_LOOK_AT_THE_INVENTORY_I_HOPE_YOU_LIKE_THE_GIFT_I_GAVE_YOU);
        items.give(player, captivity.betterGiftDue ? BETTER_GIFT : GIFT, 1);
        captivity.betterGiftDue = false;
    }
}
