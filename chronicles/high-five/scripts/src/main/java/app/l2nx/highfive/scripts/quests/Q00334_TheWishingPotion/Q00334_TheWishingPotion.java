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
package app.l2nx.highfive.scripts.quests.Q00334_TheWishingPotion;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestKillAnswer;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The Wishing Potion (334)
 * @author Zealar
 */
@RequiredArgsConstructor
public final class Q00334_TheWishingPotion implements Script {
    private static final int QUEST_ID = 334;

    // NPCs
    private static final int TORAI = 30557;
    private static final int ALCHEMIST_MATILD = 30738;

    // Items
    private static final int WISH_POTION = 3467;
    private static final int ANCIENT_CROWN = 3468;
    private static final int CERTIFICATE_OF_ROYALTY = 3469;
    private static final int ALCHEMY_TEXT = 3678;
    private static final int SECRET_BOOK_OF_POTION = 3679;
    private static final int POTION_RECIPE_1 = 3680;
    private static final int POTION_RECIPE_2 = 3681;
    private static final int MATILDS_ORB = 3682;
    /** Torai buys it also from who has given the quest up. */
    private static final int FORBIDDEN_LOVE_SCROLL = 3683;

    private static final double CHANCE_OF_AN_INGREDIENT = 0.1;

    // Rewards
    private static final int NECKLACE_OF_GRACE = 931;
    /** For the tunic, the hose, the boots and the gloves. */
    private static final List<Integer> FABRICS_OF_THE_DEMON = List.of(1979, 1980, 2952, 2953);

    private static final List<Integer> ARMOR_OF_THE_DEMON = List.of(441, 472, 2435, 2459);
    /** Of love and of battle. */
    private static final List<Integer> MUSICAL_SCORES = List.of(4408, 4409);
    /** Of gold and of silver. */
    private static final List<Integer> CIRCLETS = List.of(12766, 12767);

    private static final int ADENA_FOR_THE_SCROLL = 500_000;
    private static final int ADENA_OF_A_WISH = 10_000;
    private static final int ADENA_OF_THE_DEMON_KING = 1_406_956;
    private static final int ADENA_OF_A_GRIMA = 900_000;
    private static final int GREAT_FORTUNE = 100_000_000;
    private static final int GRIMAS_WITH_ADENA_OF_1000 = 33;
    private static final double CHANCE_OF_THE_SCROLL = 0.028;

    /** What the chest gives for a draw out of 100 below the number. */
    private static final NavigableMap<Integer, Wisdom> GIFTS_OF_THE_CHEST = new TreeMap<>(Map.of(
            10, new Wisdom(List.of(FORBIDDEN_LOVE_SCROLL), "30743-02.html"),
            50, new Wisdom(FABRICS_OF_THE_DEMON, "30743-03.html"),
            85, new Wisdom(MUSICAL_SCORES, "30743-04.html"),
            95, new Wisdom(ARMOR_OF_THE_DEMON, "30743-05.html"),
            100, new Wisdom(CIRCLETS, "30743-06.html")));

    // Monsters
    private static final int SECRET_KEEPER_TREE = 27139;

    // Misc
    private static final int MIN_LEVEL = 30;

    private static final int FIND_THE_SECRET_KEEPER_TREE = 1;
    private static final int RETURN_TO_MATILD = 2;
    private static final int INGREDIENTS_FOR_A_WISH_POTION = 3;
    private static final int RETURN_WITH_THE_INGREDIENTS = 4;
    private static final int MATILDS_MARK = 5;

    /** For one more potion, while the step is still that of the last one. */
    private static final QuestCounter GATHERS_AGAIN = QuestCounter.named("gathersAgain");
    /** The place of the wish in {@link Wish} and one more, from the potion to the end of the ceremony. */
    private static final QuestCounter WISH = QuestCounter.named("wish");

    private static final Duration UNTIL_THE_PRAYER = Duration.ofSeconds(3);
    private static final Duration UNTIL_THE_YELL = Duration.ofSeconds(7);
    private static final Duration UNTIL_THE_WISH_COMES_TRUE = Duration.ofSeconds(11);

    /** @param items one of them */
    @Builder(toBuilder = true)
    private record Wisdom(List<Integer> items, String page) {}

    /** With the monsters that have it. */
    private enum Ingredient {
        AMBER_SCALE(3684, 20199), // Amber Basilisk
        GLASS_EYE(3686, 20250), // Glass Jaguar
        HORROR_ECTOPLASM(3687, 20227), // Horror Mist Ripper
        SILENOS_HORN(3688, 20168), // Silenos
        ANT_SOLDIER_APHID(3689, 20087, 20088), // Ant Soldier, Ant Warrior Captain
        TYRANTS_CHITIN(3690, 20192, 20193), // Tyrant, Tyrant Kingpin
        BUGBEAR_BLOOD(3691, 20248, 20249), // Turak Bugbear, Turak Bugbear Warrior
        WIND_SOULSTONE(3685, 20078); // Whispering Wind

        private final int itemId;
        private final int[] monsters;

        Ingredient(int itemId, int... monsters) {
            this.itemId = itemId;
            this.monsters = monsters;
        }
    }

    /** What a wish may lead to. */
    private enum Outcome {
        FAIRY_OF_LOVE,
        SUCCUBI,
        GRIMAS,
        SOME_ADENA,
        CERTIFICATE,
        DARK_LORD,
        CROWN,
        CHEST_OF_WISDOM
    }

    /** Each outcome in the list is as likely as the next one. */
    @RequiredArgsConstructor
    private enum Wish {
        LOVE("7", "30738-16.html", List.of(Outcome.FAIRY_OF_LOVE, Outcome.SUCCUBI)),
        WEALTH("8", "30738-17.html", List.of(Outcome.GRIMAS, Outcome.SOME_ADENA, Outcome.SOME_ADENA)),
        POWER("9", "30738-18.html", List.of(Outcome.CERTIFICATE, Outcome.DARK_LORD, Outcome.CROWN)),
        WISDOM("10", "30738-19.html", List.of(Outcome.CHEST_OF_WISDOM));

        private final String link;
        private final String page;
        private final List<Outcome> outcomes;
    }

    /** Who comes to a wish, and for how long. */
    @RequiredArgsConstructor
    private enum Guest {
        RUPINA(30742, Duration.ofSeconds(120), NpcStringId.I_WILL_MAKE_YOUR_LOVE_COME_TRUE_LOVE_LOVE_LOVE, List.of()),
        CHEST(
                30743,
                Duration.ofSeconds(120),
                NpcStringId.I_HAVE_WISDOM_IN_ME_I_AM_THE_BOX_OF_WISDOM,
                List.of(NpcStringId.DON_T_INTERRUPT_MY_REST_AGAIN, NpcStringId.YOU_RE_A_GREAT_DEVIL_NOW)),
        GRIMA(27135, Duration.ofSeconds(200), NpcStringId.OH_OH_OH, List.of()),
        SUCCUBUS(27136, Duration.ofSeconds(200), NpcStringId.DO_YOU_WANT_US_TO_LOVE_YOU_OH, List.of()),
        ALEXANDROSANCHES(
                27153,
                Duration.ofSeconds(200),
                NpcStringId.WHO_IS_CALLING_THE_LORD_OF_DARKNESS,
                List.of(NpcStringId.OH_IT_S_NOT_AN_OPPONENT_OF_MINE_HA_HA_HA)),
        BONAPARTERIUS(
                27154,
                Duration.ofSeconds(200),
                NpcStringId.I_AM_A_GREAT_EMPIRE_BONAPARTERIUS,
                List.of(NpcStringId.OH_IT_S_NOT_AN_OPPONENT_OF_MINE_HA_HA_HA)),
        RAMSEBALIUS(
                27155,
                Duration.ofSeconds(200),
                NpcStringId.LET_YOUR_HEAD_DOWN_BEFORE_THE_LORD,
                List.of(NpcStringId.OH_IT_S_NOT_AN_OPPONENT_OF_MINE_HA_HA_HA)),
        GREAT_DEMON_KING(27138, Duration.ofSeconds(600), NpcStringId.WHO_KILLED_MY_UNDERLING_DEVIL, List.of());

        private final int npcId;
        private final Duration stay;
        private final NpcStringId greeting;
        private final List<NpcStringId> farewell;
    }

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Speech speech;
    private final ScriptState<Altar> altars = ScriptState.of(Altar.class, Altar::new);
    private final ScriptState<Visit> visits = ScriptState.of(Visit.class, Visit::new);

    /** Where Matild holds one ceremony at a time. */
    private static final class Altar {
        private int playerId;
        /** {@code null} before the first ceremony. */
        private TimerScope ceremony;

        private boolean isBusy() {
            return (ceremony != null) && ceremony.isRunning();
        }

        private boolean isBusyWithAnotherThan(Player player) {
            return isBusy() && (playerId != player.getObjectId());
        }
    }

    /** With whom a guest has come. */
    private static final class Visit {
        private Company company = new Company(0);
    }

    /** All who have come to one wish: one of them rewards it, once. */
    @RequiredArgsConstructor
    private static final class Company {
        /** 0 for nobody. */
        private final int callerId;

        private boolean hasRewarded;

        private boolean isCalledBy(Player player) {
            return callerId == player.getObjectId();
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, QUEST_ID)
                .items(
                        ALCHEMY_TEXT,
                        SECRET_BOOK_OF_POTION,
                        POTION_RECIPE_1,
                        POTION_RECIPE_2,
                        Ingredient.AMBER_SCALE.itemId,
                        Ingredient.WIND_SOULSTONE.itemId,
                        Ingredient.GLASS_EYE.itemId,
                        Ingredient.HORROR_ECTOPLASM.itemId,
                        Ingredient.SILENOS_HORN.itemId,
                        Ingredient.ANT_SOLDIER_APHID.itemId,
                        Ingredient.TYRANTS_CHITIN.itemId,
                        Ingredient.BUGBEAR_BLOOD.itemId,
                        WISH_POTION,
                        MATILDS_ORB);

        registerTheSecretBook(quest);
        registerThePotion(quest);
        registerTheWishes(quest);
        registerTheGuests(quest);
        registerTorai(quest);
    }

    private void registerTheSecretBook(QuestRegistration quest) {
        quest.start(ALCHEMIST_MATILD)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30738-01.html")
                .offer("30738-02.html")
                .link("1", _ -> "30738-03.htm")
                .accept("QUEST_ACCEPTED", this::begin);
        quest.giveAgain(items, ALCHEMIST_MATILD, ALCHEMY_TEXT, FIND_THE_SECRET_KEEPER_TREE, RETURN_TO_MATILD);
        quest.talk(ALCHEMIST_MATILD).atStep(FIND_THE_SECRET_KEEPER_TREE).open("30738-05.html");
        quest.talk(ALCHEMIST_MATILD)
                .atStep(RETURN_TO_MATILD)
                .run(talk ->
                        talk.open(items.has(talk.player(), SECRET_BOOK_OF_POTION) ? "30738-06.html" : "30738-05.html"));
        quest.link(ALCHEMIST_MATILD, "2").atStep(RETURN_TO_MATILD).run(this::handOverTheBook);
        quest.kill(SECRET_KEEPER_TREE)
                .atStep(FIND_THE_SECRET_KEEPER_TREE, RETURN_TO_MATILD)
                .byRandomMember(player -> !items.has(player, SECRET_BOOK_OF_POTION))
                .run(this::findTheBook);
    }

    private void registerThePotion(QuestRegistration quest) {
        for (int recipe : new int[] {POTION_RECIPE_1, POTION_RECIPE_2}) {
            quest.giveAgain(
                    items,
                    ALCHEMIST_MATILD,
                    recipe,
                    Q00334_TheWishingPotion::isGathering,
                    INGREDIENTS_FOR_A_WISH_POTION,
                    RETURN_WITH_THE_INGREDIENTS,
                    MATILDS_MARK);
        }
        quest.giveAgain(items, ALCHEMIST_MATILD, MATILDS_ORB, MATILDS_MARK);
        quest.talk(ALCHEMIST_MATILD)
                .atStep(INGREDIENTS_FOR_A_WISH_POTION, RETURN_WITH_THE_INGREDIENTS)
                .run(this::askForTheIngredients);
        quest.talk(ALCHEMIST_MATILD).atStep(MATILDS_MARK).run(this::meetAgain);
        quest.link(ALCHEMIST_MATILD, "3")
                .atStep(INGREDIENTS_FOR_A_WISH_POTION, RETURN_WITH_THE_INGREDIENTS, MATILDS_MARK)
                .run(this::beginToMix);
        quest.link(ALCHEMIST_MATILD, "4")
                .atStep(INGREDIENTS_FOR_A_WISH_POTION, RETURN_WITH_THE_INGREDIENTS, MATILDS_MARK)
                .run(this::makeThePotion);
        quest.link(ALCHEMIST_MATILD, "6").atStep(MATILDS_MARK).run(this::gatherAgain);

        for (Ingredient ingredient : Ingredient.values()) {
            quest.kill(ingredient.monsters)
                    .atStep(INGREDIENTS_FOR_A_WISH_POTION, RETURN_WITH_THE_INGREDIENTS, MATILDS_MARK)
                    .byRandomMember(player -> needs(player, ingredient))
                    .run(kill -> gather(kill, ingredient));
        }
    }

    private void registerTheWishes(QuestRegistration quest) {
        quest.link(ALCHEMIST_MATILD, "5")
                .atStep(MATILDS_MARK)
                .run(click -> click.open(items.has(click.player(), WISH_POTION) ? "30738-13.html" : "30738-14.html"));
        for (Wish wish : Wish.values()) {
            quest.link(ALCHEMIST_MATILD, wish.link).atStep(MATILDS_MARK).run(click -> makeAWish(click, wish));
        }
    }

    private void registerTheGuests(QuestRegistration quest) {
        quest.talk(Guest.RUPINA.npcId).atAnyStep().run(this::meetRupina);
        quest.talk(Guest.CHEST.npcId).atAnyStep().run(this::openTheChest);
        killOfAGuest(quest, Guest.GRIMA).run(this::beatAGrima);
        killOfAGuest(quest, Guest.SUCCUBUS).run(this::beatASuccubus);
        killOfAGuest(quest, Guest.ALEXANDROSANCHES)
                .run(kill ->
                        beatALord(kill, NpcStringId.BONAPARTERIUS_ABYSS_KING_WILL_PUNISH_YOU, Guest.BONAPARTERIUS));
        killOfAGuest(quest, Guest.BONAPARTERIUS)
                .run(kill -> beatALord(
                        kill, NpcStringId.REVENGE_IS_OVERLORD_RAMSEBALIUS_OF_THE_EVIL_WORLD, Guest.RAMSEBALIUS));
        killOfAGuest(quest, Guest.RAMSEBALIUS)
                .run(kill -> beatALord(kill, NpcStringId.OH_GREAT_DEMON_KING, Guest.GREAT_DEMON_KING));
        killOfAGuest(quest, Guest.GREAT_DEMON_KING).run(this::beatTheDemonKing);
    }

    /** Each member of the party is asked whether the guest is theirs: any of them may have killed it. */
    private static QuestKillAnswer killOfAGuest(QuestRegistration quest, Guest guest) {
        return quest.kill(guest.npcId)
                .atStep(INGREDIENTS_FOR_A_WISH_POTION, RETURN_WITH_THE_INGREDIENTS, MATILDS_MARK)
                .byEveryMember();
    }

    private void registerTorai(QuestRegistration quest) {
        quest.talk(TORAI).atAnyStep().run(talk -> {
            if (sellTheScroll(talk.player())) {
                talk.open("30557-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.talkToHelper(TORAI, player -> items.has(player, FORBIDDEN_LOVE_SCROLL), talk -> {
            sellTheScroll(talk.player());
            talk.open("30557-01.html");
        });
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, ALCHEMY_TEXT)) {
            items.give(player, ALCHEMY_TEXT, 1);
        }
        quests.playMilestone(player);
        showTheMark(player);
        click.open("30738-04.htm");
    }

    /** The question mark at the edge of the screen. */
    private static void showTheMark(Player player) {
        player.tell(new TutorialMarkShown(QUEST_ID));
    }

    private void findTheBook(QuestKill kill) {
        items.giveQuestItem(kill.player(), SECRET_BOOK_OF_POTION, 1);
        kill.progress().advanceTo(RETURN_TO_MATILD);
        showTheMark(kill.player());
    }

    private void handOverTheBook(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, SECRET_BOOK_OF_POTION)) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, SECRET_BOOK_OF_POTION, ALCHEMY_TEXT);
        giveTheRecipes(player);
        click.progress().advanceTo(INGREDIENTS_FOR_A_WISH_POTION);
        showTheMark(player);
        click.open("30738-07.html");
    }

    private void giveTheRecipes(Player player) {
        for (int recipe : new int[] {POTION_RECIPE_1, POTION_RECIPE_2}) {
            if (!items.has(player, recipe)) {
                items.give(player, recipe, 1);
            }
        }
    }

    private static boolean isGathering(QuestProgress progress) {
        return !progress.isAtStep(MATILDS_MARK) || (progress.get(GATHERS_AGAIN) == 1);
    }

    /** The recipes go with the potion, so who holds one gathers; a player of the old quest has no other sign. */
    private boolean gathers(Player player) {
        return isGathering(quests.of(player, getClass())) || items.has(player, POTION_RECIPE_1);
    }

    private boolean needs(Player player, Ingredient ingredient) {
        return gathers(player) && !items.has(player, ingredient.itemId);
    }

    private boolean hasAllIngredients(Player player) {
        return Arrays.stream(Ingredient.values()).allMatch(ingredient -> items.has(player, ingredient.itemId));
    }

    private void gather(QuestKill kill, Ingredient ingredient) {
        final Player player = kill.player();
        if (items.collectUntil(
                player, kill.npc(), ingredient.itemId, 1, 1, CHANCE_OF_AN_INGREDIENT, this::hasAllIngredients)) {
            kill.progress().advanceQuietlyTo(RETURN_WITH_THE_INGREDIENTS);
            showTheMark(player);
        }
    }

    private void askForTheIngredients(QuestTalk talk) {
        talk.open(hasAllIngredients(talk.player()) ? "30738-09.html" : "30738-08.html");
    }

    private void beginToMix(QuestClick click) {
        if (hasAllIngredients(click.player())) {
            click.open("30738-10.html");
        } else {
            click.openNothingHere();
        }
    }

    private void makeThePotion(QuestClick click) {
        final Player player = click.player();
        if (!items.take(
                player,
                Arrays.stream(Ingredient.values())
                        .map(ingredient -> Items.item(ingredient.itemId, 1))
                        .toList())) {
            click.openNothingHere();
            return;
        }

        items.takeAll(player, POTION_RECIPE_1, POTION_RECIPE_2);
        items.give(player, WISH_POTION, 1);
        if (!items.has(player, MATILDS_ORB)) {
            items.give(player, MATILDS_ORB, 1);
        }
        click.progress().set(GATHERS_AGAIN, 0);
        click.progress().advanceTo(MATILDS_MARK);
        showTheMark(player);
        click.open("30738-11.html");
    }

    private void meetAgain(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (progress.get(WISH) > 0) {
            goOnWithTheWish(talk);
        } else if (gathers(talk.player())) {
            askForTheIngredients(talk);
        } else {
            talk.open("30738-12.html");
        }
    }

    private void gatherAgain(QuestClick click) {
        final Player player = click.player();
        if (items.has(player, WISH_POTION)) {
            click.open("30738-15a.html");
            return;
        }

        click.progress().set(GATHERS_AGAIN, 1);
        giveTheRecipes(player);
        click.open("30738-15.html");
    }

    private void makeAWish(QuestClick click, Wish wish) {
        final Player player = click.player();
        final QuestProgress progress = click.progress();
        if (!items.has(player, WISH_POTION)) {
            click.open("30738-14.html");
        } else if (altars.of(click.npc()).isBusy() || (progress.get(WISH) > 0)) {
            click.open("30738-20.html");
        } else {
            items.take(player, WISH_POTION, 1);
            progress.set(WISH, wish.ordinal() + 1);
            holdTheCeremony(click.npc(), player);
            click.open(wish.page);
        }
    }

    /** Who left in the middle of the ceremony has drunk the potion: it is held once more. */
    private void goOnWithTheWish(QuestTalk talk) {
        final Altar altar = altars.of(talk.npc());
        if (altar.isBusyWithAnotherThan(talk.player())) {
            talk.open("30738-20.html");
            return;
        }

        if (!altar.isBusy()) {
            holdTheCeremony(talk.npc(), talk.player());
        }
        talk.open(Wish.values()[talk.progress().get(WISH) - 1].page);
    }

    private void holdTheCeremony(Npc matild, Player player) {
        final Altar altar = altars.of(matild);
        altar.playerId = player.getObjectId();
        altar.ceremony = timers.with(matild, player);
        altar.ceremony.after(UNTIL_THE_PRAYER, () -> speech.shout(matild, NpcStringId.OK_EVERYBODY_PRAY_FERVENTLY));
        altar.ceremony.after(
                UNTIL_THE_YELL, () -> speech.shout(matild, NpcStringId.BOTH_HANDS_TO_HEAVEN_EVERYBODY_YELL_TOGETHER));
        altar.ceremony.after(UNTIL_THE_WISH_COMES_TRUE, () -> fulfil(matild, player));
    }

    private void fulfil(Npc matild, Player player) {
        speech.shout(matild, NpcStringId.ONE_TWO_MAY_YOUR_DREAMS_COME_TRUE);
        final QuestProgress progress = quests.of(player, getClass());
        final int wish = progress.get(WISH);
        if (wish == 0) {
            // Given up during the ceremony.
            return;
        }

        progress.set(WISH, 0);
        switch (oneOf(Wish.values()[wish - 1].outcomes)) {
            case FAIRY_OF_LOVE -> invite(Guest.RUPINA, 1, matild, player);
            case SUCCUBI -> invite(Guest.SUCCUBUS, 4, matild, player);
            case GRIMAS -> invite(Guest.GRIMA, 3, matild, player);
            case SOME_ADENA -> items.rewardAdena(player, ADENA_OF_A_WISH);
            case CERTIFICATE -> items.give(player, CERTIFICATE_OF_ROYALTY, 1);
            case DARK_LORD -> invite(Guest.ALEXANDROSANCHES, 1, matild, player);
            case CROWN -> items.give(player, ANCIENT_CROWN, 1);
            case CHEST_OF_WISDOM -> invite(Guest.CHEST, 1, matild, player);
        }
    }

    private static <T> T oneOf(List<T> possible) {
        return possible.get(ClockBridge.random().nextInt(possible.size()));
    }

    private void invite(Guest guest, int count, Npc matild, Player player) {
        final Company company = new Company(player.getObjectId());
        for (int i = 0; i < count; i++) {
            bring(guest, matild, company);
        }
    }

    private void bring(Guest guest, Npc beside, Company company) {
        final Npc npc = spawns.spawnNear(guest.npcId, beside.getLocation());
        visits.of(npc).company = company;
        speech.shout(npc, guest.greeting);
        timers.with(npc).after(guest.stay, () -> {
            if (!npc.isDead()) {
                guest.farewell.forEach(line -> speech.shout(npc, line));
                spawns.despawn(npc);
            }
        });
    }

    private boolean mayBeRewardedBy(Npc guest, Player player) {
        final Company company = visits.of(guest).company;
        return company.isCalledBy(player) && !company.hasRewarded;
    }

    private void meetRupina(QuestTalk talk) {
        if (!mayBeRewardedBy(talk.npc(), talk.player())) {
            talk.openNothingHere();
            return;
        }

        visits.of(talk.npc()).company.hasRewarded = true;
        items.give(talk.player(), NECKLACE_OF_GRACE, 1);
        talk.open("30742-01.html");
        spawns.despawn(talk.npc());
    }

    private void openTheChest(QuestTalk talk) {
        if (!mayBeRewardedBy(talk.npc(), talk.player())) {
            talk.openNothingHere();
            return;
        }

        visits.of(talk.npc()).company.hasRewarded = true;
        final Wisdom wisdom = GIFTS_OF_THE_CHEST
                .higherEntry(ClockBridge.random().nextInt(100))
                .getValue();
        items.give(talk.player(), oneOf(wisdom.items()), 1);
        talk.open(wisdom.page());
        spawns.despawn(talk.npc());
    }

    private void beatAGrima(QuestKill kill) {
        final Player player = kill.player();
        if (!mayBeRewardedBy(kill.npc(), player)
                || (ClockBridge.random().nextInt(1_000) >= GRIMAS_WITH_ADENA_OF_1000)) {
            return;
        }

        visits.of(kill.npc()).company.hasRewarded = true;
        items.rewardAdena(player, ClockBridge.random().nextInt(1_000) == 0 ? GREAT_FORTUNE : ADENA_OF_A_GRIMA);
        quests.playFound(player);
    }

    private void beatASuccubus(QuestKill kill) {
        final Player player = kill.player();
        if (mayBeRewardedBy(kill.npc(), player)
                && !items.has(player, FORBIDDEN_LOVE_SCROLL)
                && items.collect(player, kill.npc(), FORBIDDEN_LOVE_SCROLL, 1, 1, CHANCE_OF_THE_SCROLL)) {
            visits.of(kill.npc()).company.hasRewarded = true;
        }
    }

    /** Either the next one comes to avenge him, or he leaves a piece of cloth. */
    private void beatALord(QuestKill kill, NpcStringId lastWords, Guest avenger) {
        final Company company = visits.of(kill.npc()).company;
        if (!company.isCalledBy(kill.player())) {
            return;
        }

        speech.shout(kill.npc(), lastWords);
        if (ClockBridge.random().nextInt(2) == 0) {
            bring(avenger, kill.npc(), company);
        } else {
            items.give(kill.player(), oneOf(FABRICS_OF_THE_DEMON), 1);
        }
    }

    private void beatTheDemonKing(QuestKill kill) {
        if (visits.of(kill.npc()).company.isCalledBy(kill.player())) {
            items.rewardAdena(kill.player(), ADENA_OF_THE_DEMON_KING);
            quests.playFound(kill.player());
        }
    }

    private boolean sellTheScroll(Player player) {
        if (!items.take(player, FORBIDDEN_LOVE_SCROLL, 1)) {
            return false;
        }

        items.rewardAdena(player, ADENA_FOR_THE_SCROLL);
        quests.playMilestone(player);
        return true;
    }
}
