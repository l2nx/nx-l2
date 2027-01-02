/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.ai.others.NewbieGuide;

import static app.l2nx.highfive.entity.actor.enums.creature.Race.DARK_ELF;
import static app.l2nx.highfive.entity.actor.enums.creature.Race.DWARF;
import static app.l2nx.highfive.entity.actor.enums.creature.Race.ELF;
import static app.l2nx.highfive.entity.actor.enums.creature.Race.HUMAN;
import static app.l2nx.highfive.entity.actor.enums.creature.Race.KAMAEL;
import static app.l2nx.highfive.entity.actor.enums.creature.Race.ORC;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.quests.Q00255_Tutorial.Q00255_Tutorial;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * The guides of six villages and of three towns: they bless, teach, teleport and equip a newcomer, give four errands and pay for them.
 *
 * @author Zealar, Mobius
 */
@RequiredArgsConstructor
public final class NewbieGuide implements Script {
    private static final int HUMAN_GUIDE = 30598;
    private static final int ELF_GUIDE = 30599;
    private static final int DARK_ELF_GUIDE = 30600;
    private static final int DWARF_GUIDE = 30601;
    private static final int ORC_GUIDE = 30602;
    private static final int KAMAEL_GUIDE = 32135;

    /** In Gludin, in Gludio, and the Adventurers' Guide. */
    private static final int[] TOWN_GUIDES = {31076, 31077, 32327};

    private static final Location TALKING_ISLAND_VILLAGE = new Location(-84081, 243227, -3723);
    private static final Location DARK_ELF_VILLAGE = new Location(12111, 16686, -4582);
    private static final Location DWARVEN_VILLAGE = new Location(115632, -177996, -905);
    private static final Location ELVEN_VILLAGE = new Location(45475, 48359, -3060);
    private static final Location ORC_VILLAGE = new Location(-45032, -113598, -192);
    private static final Location KAMAEL_VILLAGE = new Location(-119697, 44532, 380);

    /**
     * @param pages how many tell of the people of the village
     * @param teleports in the order of the links on its page
     */
    private record Village(int guide, int pages, List<Location> teleports) {}

    private static final List<Village> VILLAGES = List.of(
            new Village(
                    HUMAN_GUIDE,
                    10,
                    List.of(DARK_ELF_VILLAGE, DWARVEN_VILLAGE, ELVEN_VILLAGE, ORC_VILLAGE, KAMAEL_VILLAGE)),
            new Village(
                    ELF_GUIDE,
                    9,
                    List.of(DARK_ELF_VILLAGE, DWARVEN_VILLAGE, TALKING_ISLAND_VILLAGE, ORC_VILLAGE, KAMAEL_VILLAGE)),
            new Village(
                    DARK_ELF_GUIDE,
                    9,
                    List.of(DWARVEN_VILLAGE, TALKING_ISLAND_VILLAGE, ELVEN_VILLAGE, ORC_VILLAGE, KAMAEL_VILLAGE)),
            new Village(
                    DWARF_GUIDE,
                    9,
                    List.of(DARK_ELF_VILLAGE, TALKING_ISLAND_VILLAGE, ELVEN_VILLAGE, ORC_VILLAGE, KAMAEL_VILLAGE)),
            new Village(
                    ORC_GUIDE,
                    10,
                    List.of(DARK_ELF_VILLAGE, DWARVEN_VILLAGE, TALKING_ISLAND_VILLAGE, ELVEN_VILLAGE, KAMAEL_VILLAGE)),
            new Village(
                    KAMAEL_GUIDE,
                    13,
                    List.of(TALKING_ISLAND_VILLAGE, DARK_ELF_VILLAGE, ELVEN_VILLAGE, DWARVEN_VILLAGE, ORC_VILLAGE)));

    /** Shapes that take no teleport. */
    private static final Set<Integer> FROGS = Set.of(111, 112, 124);

    /** The guide of a village has pages of its own from this link on, and places on the map from the other one on. */
    private static final int FIRST_PAGE = 10;

    private static final int FIRST_PLACE = 31;

    // What a character gets once in its life
    private static final CharacterValue FIRST_GIFT = CharacterValue.named("NewbieGuide", "firstGift");
    private static final CharacterValue FIRST_SHOTS = CharacterValue.named("NewbieGuide", "firstShots");
    private static final CharacterValue WEAPON_COUPONS = CharacterValue.named("NewbieGuide", "weaponCoupons");
    private static final CharacterValue ACCESSORY_COUPONS = CharacterValue.named("NewbieGuide", "accessoryCoupons");

    /** A digit for each errand that is done, and the next one for its payment. */
    private static final CharacterValue ERRANDS = CharacterValue.named("NewbieGuide", "errands");

    public static final int ERRAND_FOR_SHOTS = 1000;
    private static final int COUPON = 100;

    private static final int SOULSHOT = 5789;
    private static final int SPIRITSHOT = 5790;
    private static final int SCROLL_OF_RECOVERY = 8594;
    private static final int WEAPON_COUPON = 7832;
    private static final int ACCESSORY_COUPON = 7833;

    private static final int WEAPONS = 305986001;
    private static final int ACCESSORIES = 305986002;

    private static final List<SkillHolder> OF_EVERYBODY = skills(4322, 4323, 5637);
    private static final List<SkillHolder> OF_A_FIGHTER = skills(4324, 4325, 4326);
    private static final List<SkillHolder> OF_A_MAGE = skills(4328, 4329, 4330, 4331);
    private static final SkillHolder HASTE = new SkillHolder(4327, 1);
    private static final SkillHolder HASTE_FROM_40_ON = new SkillHolder(5632, 1);
    private static final SkillHolder LIFE_CUBIC = new SkillHolder(4338, 1);
    private static final SkillHolder BLESSING_OF_PROTECTION = new SkillHolder(5182, 1);
    private static final int MIN_BLESSED = 6;
    private static final int MAX_BLESSED = 75;

    private record Payment(int adena, long experience, int sp) {}

    /**
     * @param done its digit in {@link #ERRANDS}
     * @param payments by the lowest level that gets them
     */
    private record Errand(int done, NavigableMap<Integer, Payment> payments) {
        private int paid() {
            return done * 10;
        }
    }

    private static final Errand FIRST_HELP = new Errand(
            1,
            new TreeMap<>(Map.of(
                    1, new Payment(1240, 5970, 239),
                    3, new Payment(1186, 5675, 227),
                    4, new Payment(1041, 4870, 195),
                    5, new Payment(695, 3154, 127))));
    private static final Errand HUNT = new Errand(
            ERRAND_FOR_SHOTS,
            new TreeMap<>(Map.of(
                    6, new Payment(12928, 42191, 1753),
                    7, new Payment(11567, 36942, 1541),
                    8, new Payment(9290, 28806, 1207),
                    9, new Payment(5563, 16851, 711))));
    private static final Errand WEAPON = new Errand(
            100_000,
            new TreeMap<>(Map.of(
                    10, new Payment(43054, 206101, 9227),
                    11, new Payment(38180, 183128, 8242),
                    12, new Payment(31752, 152653, 6914),
                    13, new Payment(23468, 113137, 5161),
                    14, new Payment(13002, 62876, 2891))));
    private static final Errand LAST_HUNT = new Errand(
            10_000_000,
            new TreeMap<>(Map.of(
                    15, new Payment(13648, 285670, 58155),
                    16, new Payment(10018, 208133, 42237),
                    17, new Payment(22996, 113712, 5518))));

    /** In the order of the letters a to f that end the pages of their guides. */
    private static final List<Race> RACES = List.of(HUMAN, ELF, DARK_ELF, ORC, DWARF, KAMAEL);

    private static final List<Location> WHERE_HELP_IS_NEEDED = List.of(
            new Location(-84436, 242793, -3729),
            new Location(42978, 49115, 2994),
            new Location(25790, 10844, -3727),
            new Location(-47360, -113791, -237),
            new Location(112656, -174864, -611),
            new Location(-119378, 49242, 22));

    private static final List<Location> WHO_SENDS_TO_THE_HUNT = List.of(
            new Location(-82236, 241573, -3728),
            new Location(42812, 51138, -2996),
            new Location(7644, 18048, -4377),
            new Location(-46802, -114011, -112),
            new Location(116103, -178407, -948),
            new Location(-119378, 49242, 22));

    private static final List<Location> WHO_SENDS_TO_THE_LAST_HUNT = List.of(
            new Location(-84057, 242832, -3729),
            new Location(45859, 50827, -3058),
            new Location(11258, 14431, -4242),
            new Location(-45863, -112621, -200),
            new Location(116268, -177524, -914),
            new Location(-125872, 38208, 1251));

    /** In the order of {@link #kindOf}. */
    private static final List<Location> WHO_KNOWS_OF_THE_WEAPON = List.of(
            new Location(-71384, 258304, -3109),
            new Location(-91008, 248016, -3568),
            new Location(47595, 51569, -2996),
            new Location(10580, 17574, -4554),
            new Location(10775, 14190, -4242),
            new Location(-46808, -113184, -112),
            new Location(115717, -183488, -1483),
            new Location(-118080, 42835, 720));

    private static final int STEP = 1;
    private static final int STEP_AFTER_THE_GIFT = 5;

    private final Items items;
    private final Quests quests;
    private final Casting casting;
    private final Movements movements;
    private final Multisells multisells;

    private static List<SkillHolder> skills(int... ids) {
        return Arrays.stream(ids).mapToObj(id -> new SkillHolder(id, 1)).toList();
    }

    /**
     * The guide waits for a newcomer who has done an errand of the village; of the same errand it hears once.
     *
     * @param errand its place in the number the guide keeps: a power of ten
     */
    public static void finishErrand(Player player, int errand, NpcStringId line) {
        if (!isMarked(player, errand)) {
            mark(player, errand);
            player.tell(ScreenLineShown.of(line, Duration.ofSeconds(5)));
        }
    }

    private static boolean isMarked(Player player, int digit) {
        return (ERRANDS.of(player) / digit) % 10 == 1;
    }

    private static void mark(Player player, int digit) {
        ERRANDS.set(player, ERRANDS.of(player) + digit);
    }

    /** Whether the reward of a newcomer below level 25 comes with shots; the next time it does not. */
    public static boolean takesTheFirstShots(Player player) {
        if ((player.getLevel() >= 25) || (FIRST_SHOTS.of(player) != 0)) {
            return false;
        }

        FIRST_SHOTS.set(player, 1);
        return true;
    }

    @Override
    public void register(ScriptRegistration on) {
        for (Village village : VILLAGES) {
            registerVillage(on.npc(village.guide()), village);
        }
        on.npc(TOWN_GUIDES).firstTalk(talk -> {
            if (tutorialOf(talk.player()) != null) {
                talk.open(talk.npc().getId() + ".htm");
            }
        });

        on.npc(Stream.concat(
                                VILLAGES.stream().map(Village::guide),
                                Arrays.stream(TOWN_GUIDES).boxed())
                        .mapToInt(Integer::intValue)
                        .toArray())
                .allPages()
                .link("-7;1", NewbieGuide::advise)
                .link("-7;2", this::bless)
                .link("-7;3", this::protect)
                .link("-7;4", this::blessTheServitor)
                .link("-1000;1", this::giveWeaponCoupons)
                .link("-1000;2", this::giveAnAccessoryCoupon)
                .link("-303;528", this::sellWeapons)
                .link("-303;529", this::sellAccessories);
    }

    private void registerVillage(NpcHooks guide, Village village) {
        guide.firstTalk(this::talk)
                .link("teleport", click -> ifMayTeleport(click, () -> click.open(village.guide() + "-teleport.htm")));
        for (int i = 0; i < village.teleports().size(); i++) {
            final Location place = village.teleports().get(i);
            guide.link("teleport_" + i, click -> ifMayTeleport(click, () -> movements.teleport(click.player(), place)));
        }

        for (int i = 0; i < village.pages(); i++) {
            final String page = village.guide() + "-04" + (i == 0 ? "" : letter(i - 1)) + ".htm";
            guide.link("255;" + (FIRST_PAGE + i), click -> click.open(page));
        }

        final List<Location> places = GuidePlaces.OF_GUIDES.get(village.guide());
        for (int i = 0; i < places.size(); i++) {
            final Location place = places.get(i);
            guide.link("255;" + (FIRST_PLACE + i), click -> {
                Radar.clear(click.player());
                show(click.player(), place);
                click.open(village.guide() + "-05.htm");
            });
        }
    }

    /** @return {@code null} for who is not in it: the guide does not answer them */
    private static QuestState tutorialOf(Player player) {
        return player.getQuestState(Q00255_Tutorial.class.getSimpleName());
    }

    private void talk(Talk talk) {
        final Player player = talk.player();
        final QuestState tutorial = tutorialOf(player);
        if (tutorial == null) {
            return;
        }

        final boolean first = (tutorial.getMemoStateEx(STEP) < STEP_AFTER_THE_GIFT) && (FIRST_GIFT.of(player) == 0);
        if (first) {
            welcome(player, tutorial);
        }
        if (player.getLevel() < 6) {
            askForTheFirstHelp(talk, first);
        } else if (player.getLevel() < 10) {
            askForTheHunt(talk, first);
        } else if (first) {
            open(talk, "06");
        } else if (player.getLevel() < 15) {
            askForTheWeapon(talk);
        } else if (player.getLevel() < 18) {
            askForTheLastHunt(talk);
        } else {
            open(talk, player.getPlayerClass().level() == 1 ? "13" : "14");
        }
    }

    private void welcome(Player player, QuestState tutorial) {
        FIRST_GIFT.set(player, 1);
        if (player.isMageClass() && (player.getPlayerClass() != PlayerClass.ORC_MAGE)) {
            player.tell(new SoundPlayed("tutorial_voice_027"));
            items.give(player, SPIRITSHOT, 100);
        } else {
            player.tell(new SoundPlayed("tutorial_voice_026"));
            items.give(player, SOULSHOT, 200);
        }
        items.give(player, SCROLL_OF_RECOVERY, 2);
        tutorial.setMemoStateEx(STEP, STEP_AFTER_THE_GIFT);
        quests.rewardExperience(player, player.getLevel() == 1 ? 68 : 0, 50);
    }

    private void askForTheFirstHelp(Talk talk, boolean first) {
        final Player player = talk.player();
        if (!isMarked(player, FIRST_HELP.done())) {
            openOfTheGuide(talk, first ? "01" : "07", WHERE_HELP_IS_NEEDED);
            return;
        }
        if (!isMarked(player, FIRST_HELP.paid())) {
            pay(player, FIRST_HELP);
        }
        open(talk, first ? "02" : "08");
    }

    private void askForTheHunt(Talk talk, boolean first) {
        final Player player = talk.player();
        if (isMarked(player, HUNT.paid())) {
            open(talk, "09g");
        } else if (!isMarked(player, COUPON)) {
            open(talk, first ? "03" : "08");
        } else if (!isMarked(player, HUNT.done())) {
            openOfTheGuide(talk, first ? "04" : "09", WHO_SENDS_TO_THE_HUNT);
        } else {
            openOfTheWeapon(talk, first ? "05" : "10");
            pay(player, HUNT);
        }
    }

    private void askForTheWeapon(Talk talk) {
        final Player player = talk.player();
        if (!isMarked(player, WEAPON.done())) {
            openOfTheWeapon(talk, "10");
        } else if (isMarked(player, WEAPON.paid())) {
            open(talk, "15");
        } else {
            openOfTheGuide(talk, "11", WHO_SENDS_TO_THE_LAST_HUNT);
            pay(player, WEAPON);
        }
    }

    private void askForTheLastHunt(Talk talk) {
        final Player player = talk.player();
        if (!isMarked(player, LAST_HUNT.done())) {
            openOfTheGuide(talk, "11", WHO_SENDS_TO_THE_LAST_HUNT);
        } else if (isMarked(player, LAST_HUNT.paid())) {
            open(talk, "13");
        } else {
            pay(player, LAST_HUNT);
            open(talk, "12");
        }
    }

    private void pay(Player player, Errand errand) {
        mark(player, errand.paid());
        final Payment payment = errand.payments().floorEntry(player.getLevel()).getValue();
        items.rewardAdena(player, payment.adena());
        quests.rewardExperience(player, payment.experience(), payment.sp());
    }

    private static void open(Talk talk, String page) {
        talk.open("newbie-guide-" + page + ".htm");
    }

    /** Somebody of the village of the guide. */
    private static void openOfTheGuide(Talk talk, String page, List<Location> places) {
        openNamingSomebody(talk, page, places, RACES.indexOf(talk.npc().getRace()));
    }

    /** Somebody of the kind of the player, whichever village the guide stands in. */
    private static void openOfTheWeapon(Talk talk, String page) {
        openNamingSomebody(talk, page, WHO_KNOWS_OF_THE_WEAPON, kindOf(talk.player()));
    }

    private static void openNamingSomebody(Talk talk, String page, List<Location> places, int who) {
        show(talk.player(), places.get(who));
        open(talk, page + letter(who));
    }

    private static int kindOf(Player player) {
        return switch (player.getRace()) {
            case HUMAN -> player.isMageClass() ? 1 : 0;
            case ELF -> 2;
            case DARK_ELF -> player.isMageClass() ? 4 : 3;
            case ORC -> 5;
            case DWARF -> 6;
            case KAMAEL -> 7;
            default -> throw new IllegalStateException("No player is of the race " + player.getRace());
        };
    }

    private static String letter(int index) {
        return String.valueOf((char) ('a' + index));
    }

    private static void show(Player player, Location place) {
        Radar.mark(player, place.getX(), place.getY(), place.getZ());
    }

    private static void advise(Click click) {
        final Player player = click.player();
        final Race race = player.getRace();
        final int guide = click.npc().getId();
        if (race != click.npc().getRace()) {
            click.open((race == KAMAEL ? KAMAEL_GUIDE : guide) + "-003.htm");
        } else if ((player.getLevel() > 20) || (player.getPlayerClass().level() != 0)) {
            click.open(guide + "-002.htm");
        } else {
            click.open(guide + "-" + groupOf(player) + ".htm");
        }
    }

    /** The end of the page of advice: the kind of fighter or mage, and the highest level it is for. */
    private static String groupOf(Player player) {
        if (player.isMageClass()) {
            return "m" + borderOf(player, 7, 14);
        }
        if (player.getRace() == KAMAEL) {
            return (player.getPlayerClass() == PlayerClass.MALE_SOLDIER ? "kmf" : "kff") + borderOf(player, 5, 10, 15);
        }
        return "f" + borderOf(player, 5, 10, 15);
    }

    private static String borderOf(Player player, int... borders) {
        final int border = Arrays.stream(borders)
                .filter(highest -> player.getLevel() <= highest)
                .findFirst()
                .orElse(20);
        return "%02d".formatted(border);
    }

    private void bless(Click click) {
        final Player player = click.player();
        final int level = player.getLevel();
        if (level < MIN_BLESSED) {
            click.open("buffs-low-level.htm");
            return;
        }
        if (level > MAX_BLESSED) {
            click.open("buffs-big-level.htm");
            return;
        }
        if (player.getPlayerClass().level() == 3) {
            return;
        }

        castAll(click.npc(), player, OF_EVERYBODY);
        if (player.isMageClass()) {
            castAll(click.npc(), player, OF_A_MAGE);
        } else {
            castAll(click.npc(), player, OF_A_FIGHTER);
            casting.cast(click.npc(), player, hasteFor(player));
        }
        if ((level >= 16) && (level <= 34)) {
            casting.castThemselvesBeside(player, LIFE_CUBIC);
        }
    }

    private void blessTheServitor(Click click) {
        final Player player = click.player();
        final Summon servitor = player.getSummon();
        if ((servitor == null) || servitor.isPet()) {
            click.open("buffs-no-pet.htm");
            return;
        }
        if ((player.getLevel() < MIN_BLESSED) || (player.getLevel() > MAX_BLESSED)) {
            click.open("buffs-big-level.htm");
            return;
        }

        castAll(click.npc(), servitor, OF_EVERYBODY);
        castAll(click.npc(), servitor, OF_A_FIGHTER);
        castAll(click.npc(), servitor, OF_A_MAGE);
        casting.cast(click.npc(), servitor, hasteFor(player));
    }

    private static SkillHolder hasteFor(Player player) {
        return player.getLevel() < 40 ? HASTE : HASTE_FROM_40_ON;
    }

    private void castAll(Npc guide, Creature target, List<SkillHolder> skills) {
        skills.forEach(skill -> casting.cast(guide, target, skill));
    }

    private void protect(Click click) {
        final Player player = click.player();
        if ((player.getLevel() < 40) && (player.getPlayerClass().level() < 3)) {
            casting.cast(click.npc(), player, BLESSING_OF_PROTECTION);
        } else {
            click.open("pk-protection-002.htm");
        }
    }

    private static boolean mayHaveWeapons(Player player) {
        return (player.getLevel() > 5)
                && (player.getLevel() < 20)
                && (player.getPlayerClass().level() == 0);
    }

    private static boolean mayHaveAccessories(Player player) {
        return (player.getLevel() < 40) && (player.getPlayerClass().level() == 1);
    }

    private void giveWeaponCoupons(Click click) {
        final Player player = click.player();
        if (!mayHaveWeapons(player)) {
            click.open("newbie-guide-003.htm");
        } else if (WEAPON_COUPONS.of(player) != 0) {
            click.open("newbie-guide-004.htm");
        } else {
            WEAPON_COUPONS.set(player, 1);
            items.give(player, WEAPON_COUPON, 5);
            finishErrand(
                    player,
                    COUPON,
                    NpcStringId
                            .ACQUISITION_OF_WEAPON_EXCHANGE_COUPON_FOR_BEGINNERS_COMPLETE_N_GO_SPEAK_WITH_THE_NEWBIE_GUIDE);
            click.open("newbie-guide-002.htm");
        }
    }

    private void giveAnAccessoryCoupon(Click click) {
        final Player player = click.player();
        if (!mayHaveAccessories(player)) {
            click.open("newbie-guide-012.htm");
        } else if (ACCESSORY_COUPONS.of(player) != 0) {
            click.open("newbie-guide-013.htm");
        } else {
            ACCESSORY_COUPONS.set(player, 1);
            items.give(player, ACCESSORY_COUPON, 1);
            click.open("newbie-guide-011.htm");
        }
    }

    private void sellWeapons(Click click) {
        if (mayHaveWeapons(click.player())) {
            multisells.open(click.npc(), click.player(), WEAPONS);
        } else {
            click.open("newbie-guide-005.htm");
        }
    }

    private void sellAccessories(Click click) {
        if (mayHaveAccessories(click.player())) {
            multisells.open(click.npc(), click.player(), ACCESSORIES);
        } else {
            click.open("newbie-guide-014.htm");
        }
    }

    private static void ifMayTeleport(Click click, Runnable then) {
        if (click.player().getLevel() >= 20) {
            click.open("teleport-big-level.htm");
        } else if (FROGS.contains(Shapes.idOf(click.player()))) {
            click.open("frog-teleport.htm");
        } else {
            then.run();
        }
    }
}
