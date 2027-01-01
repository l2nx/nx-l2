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
package app.l2nx.highfive.scripts.ai.others.ClassMaster;

import static java.util.Map.entry;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.PageClick;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.skill.ClassSkills;
import app.l2nx.highfive.subclass.ClassMasterServices;
import app.l2nx.highfive.subclass.ClassMasterTerms;
import app.l2nx.highfive.subclass.ClassMasterTerms.Offer;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * @author Nik, Mobius
 */
public final class ClassMaster implements Script {
    private static final int MR_CAT = 31756;
    private static final int MISS_QUEEN = 31757;
    private static final List<Location> PLACES_OF_MR_CAT = List.of(
            new Location(-116948, 46841, 360, 3355), // Aden
            new Location(-84336, 242156, -3725, 24500), // Gludio
            new Location(-84119, 243254, -3725, 8000), // Gludio
            new Location(-82032, 150160, -3122, 16500), // Gludio
            new Location(-44979, -113508, -194, 32000), // Rune
            new Location(-14048, 123184, -3115, 32000), // Gludio
            new Location(10968, 17540, -4567, 55000), // Oren
            new Location(11340, 15972, -4577, 14000), // Oren
            new Location(15584, 142784, -2699, 16500), // Dion
            new Location(17956, 170536, -3499, 48000), // Dion
            new Location(44176, -48732, -800, 33000), // Rune
            new Location(44319, -47640, -792, 50000), // Rune
            new Location(45472, 49312, -3067, 53000), // Oren
            new Location(47648, 51296, -2989, 38500), // Oren
            new Location(81136, 54576, -1517, 32000), // Oren
            new Location(83076, 147912, -3467, 32000), // Giran
            new Location(87596, -140674, -1536, 16500), // Schuttgart
            new Location(87824, -142256, -1336, 7342), // Schuttgart
            new Location(110592, 220400, -3667, 0), // Innadril
            new Location(114880, -178144, -827, 0), // Schuttgart
            new Location(116224, -181728, -1373, 0), // Schuttgart
            new Location(117200, 75824, -2725, 25000), // Aden
            new Location(147262, -56450, -2776, 33000), // Goddard
            new Location(147728, 27408, -2198, 16500), // Aden
            new Location(147888, -58048, -2979, 49000), // Goddard
            new Location(148560, -57952, -2974, 53000) // Goddard
            );
    private static final List<Location> PLACES_OF_MISS_QUEEN = List.of(
            new Location(-116902, 46841, 360, 49151), // Aden
            new Location(-84294, 242204, -3725, 24500), // Gludio
            new Location(-84047, 243193, -3725, 8000), // Gludio
            new Location(-81967, 150160, -3122, 16500), // Gludio
            new Location(-44983, -113554, -194, 32000), // Rune
            new Location(-14050, 123229, -3115, 32000), // Gludio
            new Location(10918, 17511, -4567, 55000), // Oren
            new Location(11353, 16022, -4577, 14000), // Oren
            new Location(15631, 142778, -2699, 16500), // Dion
            new Location(17913, 170536, -3499, 48000), // Dion
            new Location(44176, -48688, -800, 33000), // Rune
            new Location(44294, -47642, -792, 50000), // Rune
            new Location(45414, 49296, -3067, 53000), // Oren
            new Location(47680, 51255, -2989, 38500), // Oren
            new Location(81126, 54519, -1517, 32000), // Oren
            new Location(83082, 147845, -3467, 32000), // Giran
            new Location(87644, -140674, -1536, 16500), // Schuttgart
            new Location(87856, -142272, -1336, 44000), // Schuttgart
            new Location(110592, 220443, -3667, 0), // Innadril
            new Location(114880, -178196, -827, 0), // Schuttgart
            new Location(116218, -181793, -1379, 0), // Schuttgart
            new Location(117160, 75784, -2725, 25000), // Aden
            new Location(147285, -56461, -2776, 11500), // Goddard
            new Location(147761, 27408, -2198, 16500), // Aden
            new Location(147924, -58052, -2979, 49000), // Goddard
            new Location(148514, -57972, -2974, 53000) // Goddard
            );

    private static final int FIRST_GROUP = 0;
    private static final int SECOND_GROUP = 1;
    private static final int THIRD_GROUP = 2;
    private static final int FOURTH_GROUP = 3;

    private static final int FIRST_TRANSFER_LEVEL = 20;
    private static final int SECOND_TRANSFER_LEVEL = 40;
    private static final int THIRD_TRANSFER_LEVEL = 76;
    private static final int NOBLE_LEVEL = 75;
    private static final int HIGHEST_CLAN_LEVEL = 10;
    private static final int MARK = 1001;

    private static final String WELCOME = "test_server_helper001.html";
    private static final String SECOND_TRANSFER_DONE = "test_server_helper010.html";
    private static final String THIRD_TRANSFER_DONE = "test_server_helper011.html";
    private static final String NO_CLAN_LEADER = "pl014.html";

    private static final Map<PlayerClass, String> CHOICES_OF_THE_FIRST_TRANSFER = Map.ofEntries(
            entry(PlayerClass.FIGHTER, "test_server_helper026a.html"),
            entry(PlayerClass.MAGE, "test_server_helper026b.html"),
            entry(PlayerClass.ELVEN_FIGHTER, "test_server_helper026c.html"),
            entry(PlayerClass.ELVEN_MAGE, "test_server_helper026d.html"),
            entry(PlayerClass.DARK_FIGHTER, "test_server_helper026e.html"),
            entry(PlayerClass.DARK_MAGE, "test_server_helper026f.html"),
            entry(PlayerClass.ORC_FIGHTER, "test_server_helper026g.html"),
            entry(PlayerClass.ORC_MAGE, "test_server_helper026h.html"),
            entry(PlayerClass.DWARVEN_FIGHTER, "test_server_helper026i.html"),
            entry(PlayerClass.MALE_SOLDIER, "test_server_helper026j.html"),
            entry(PlayerClass.FEMALE_SOLDIER, "test_server_helper026k.html"));
    private static final Map<PlayerClass, String> CHOICES_OF_THE_SECOND_TRANSFER = Map.ofEntries(
            entry(PlayerClass.FIGHTER, "test_server_helper012.html"),
            entry(PlayerClass.WARRIOR, "test_server_helper012a.html"),
            entry(PlayerClass.KNIGHT, "test_server_helper012b.html"),
            entry(PlayerClass.ROGUE, "test_server_helper012c.html"),
            entry(PlayerClass.MAGE, "test_server_helper013.html"),
            entry(PlayerClass.WIZARD, "test_server_helper013a.html"),
            entry(PlayerClass.CLERIC, "test_server_helper013b.html"),
            entry(PlayerClass.ELVEN_FIGHTER, "test_server_helper014.html"),
            entry(PlayerClass.ELVEN_KNIGHT, "test_server_helper014a.html"),
            entry(PlayerClass.ELVEN_SCOUT, "test_server_helper014b.html"),
            entry(PlayerClass.ELVEN_MAGE, "test_server_helper015.html"),
            entry(PlayerClass.ELVEN_WIZARD, "test_server_helper015a.html"),
            entry(PlayerClass.ORACLE, "test_server_helper015b.html"),
            entry(PlayerClass.DARK_FIGHTER, "test_server_helper016.html"),
            entry(PlayerClass.PALUS_KNIGHT, "test_server_helper016a.html"),
            entry(PlayerClass.ASSASSIN, "test_server_helper016b.html"),
            entry(PlayerClass.DARK_MAGE, "test_server_helper017.html"),
            entry(PlayerClass.DARK_WIZARD, "test_server_helper017a.html"),
            entry(PlayerClass.SHILLIEN_ORACLE, "test_server_helper017b.html"),
            entry(PlayerClass.ORC_FIGHTER, "test_server_helper018.html"),
            entry(PlayerClass.ORC_RAIDER, "test_server_helper018a.html"),
            entry(PlayerClass.ORC_MONK, "test_server_helper018b.html"),
            entry(PlayerClass.ORC_MAGE, "test_server_helper019.html"),
            entry(PlayerClass.ORC_SHAMAN, "test_server_helper019.html"),
            entry(PlayerClass.DWARVEN_FIGHTER, "test_server_helper020.html"),
            entry(PlayerClass.ARTISAN, "test_server_helper020b.html"),
            entry(PlayerClass.SCAVENGER, "test_server_helper020a.html"),
            entry(PlayerClass.MALE_SOLDIER, "test_server_helper020c.html"),
            entry(PlayerClass.TROOPER, "test_server_helper020c.html"),
            entry(PlayerClass.FEMALE_SOLDIER, "test_server_helper020d.html"),
            entry(PlayerClass.WARDER, "test_server_helper020d.html"));

    private static final String LINE =
            "<tr><td><img src=L2UI_CT1.ChatBalloon_DF_TopCenter width=276 height=1 /></td></tr>";

    private final ClassMasterTerms terms;
    private final ClassMasterServices services;
    private final Spawns spawns;

    private interface Window {
        void open(String page, Map<String, String> values, Map<String, String> markup);

        default void open(String page) {
            open(page, Map.of(), Map.of());
        }
    }

    public ClassMaster(ClassMasterTerms terms, ClassMasterServices services, Spawns spawns) {
        this.terms = terms;
        this.services = services;
        this.spawns = spawns;
        terms.load();
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MR_CAT, MISS_QUEEN)
                .firstTalk(WELCOME)
                .link(WELCOME, whenOn(click -> click.open(WELCOME)))
                .link("setnoble", whenOn(this::makeNoble))
                .link("firstclass", whenOn(click -> click.open(pageOfTheFirstTransfer(click.player()))))
                .link("secondclass", whenOn(click -> click.open(pageOfTheSecondTransfer(click.player()))))
                .link("clanlevel", whenOn(ClassMaster::offerToRaiseTheClan))
                .link("clanlevelup", whenOn(this::raiseTheClan))
                .link("learnskills", whenOn(click -> ClassSkills.learnAll(click.player(), true, true, true)));
        registerTransfers(on);
        if (terms.isSpawned()) {
            on.whenLoaded(this::placeTheMasters);
        }
        if (terms.reminds()) {
            on.players()
                    .entered(this::remind)
                    .levelChanged(this::remind)
                    .classTransferred(this::remind)
                    .markPressed(MARK, this::openTheTransfer);
        }
    }

    private <T> Consumer<T> whenOn(Consumer<T> handler) {
        return click -> {
            if (terms.isEnabled()) {
                handler.accept(click);
            }
        };
    }

    private void registerTransfers(ScriptRegistration on) {
        transferLink(on, "thirdclass", this::takeTheThirdClass);
        for (PlayerClass wanted : PlayerClass.values()) {
            final String link = "setclass " + wanted.getId();
            transferLink(on, link, (player, window) -> takeTheClass(player, window, wanted));
            for (int number = 0; number < terms.getOffers().size(); number++) {
                final Offer offer = terms.getOffers().get(number);
                transferLink(on, link + " " + number, (player, window) -> takeTheOffer(player, window, wanted, offer));
            }
        }
    }

    private void transferLink(ScriptRegistration on, String event, BiConsumer<Player, Window> handler) {
        on.npc(MR_CAT, MISS_QUEEN).link(event, whenOn((Click click) -> handler.accept(click.player(), click::open)));
        on.link(event, whenOn((PageClick click) -> {
            DialogWindows.closeTutorial(click.player());
            handler.accept(click.player(), click::open);
        }));
    }

    private void placeTheMasters() {
        PLACES_OF_MR_CAT.forEach(place -> spawns.spawn(MR_CAT, place));
        PLACES_OF_MISS_QUEEN.forEach(place -> spawns.spawn(MISS_QUEEN, place));
    }

    private void makeNoble(Click click) {
        if (Ranks.isNoble(click.player())) {
            click.open("test_server_helper025b.html");
        } else if (click.player().getLevel() < NOBLE_LEVEL) {
            click.open("test_server_helper025a.html");
        } else {
            services.makeNoble(click.player());
            click.open("test_server_helper025.html");
        }
    }

    private static void offerToRaiseTheClan(Click click) {
        click.open(click.player().isClanLeader() ? "test_server_helper022.html" : NO_CLAN_LEADER);
    }

    private void raiseTheClan(Click click) {
        final Player player = click.player();
        if (!player.isClanLeader()) {
            click.open(NO_CLAN_LEADER);
        } else if (player.getClan().getLevel() >= HIGHEST_CLAN_LEVEL) {
            click.open("test_server_helper022a.html");
        } else {
            services.raiseClan(player.getClan());
            click.open("test_server_helper022c.html");
        }
    }

    private static String pageOfTheFirstTransfer(Player player) {
        return switch (player.getPlayerClass().level()) {
            case FIRST_GROUP ->
                (player.getLevel() < FIRST_TRANSFER_LEVEL)
                        ? "test_server_helper027.html"
                        : CHOICES_OF_THE_FIRST_TRANSFER.get(player.getPlayerClass());
            case SECOND_GROUP -> "test_server_helper028.html";
            case THIRD_GROUP -> SECOND_TRANSFER_DONE;
            default -> THIRD_TRANSFER_DONE;
        };
    }

    private static String pageOfTheSecondTransfer(Player player) {
        return switch (player.getPlayerClass().level()) {
            case FIRST_GROUP, SECOND_GROUP ->
                (player.getLevel() < SECOND_TRANSFER_LEVEL)
                        ? "test_server_helper023.html"
                        : CHOICES_OF_THE_SECOND_TRANSFER.get(player.getPlayerClass());
            case THIRD_GROUP -> SECOND_TRANSFER_DONE;
            default -> THIRD_TRANSFER_DONE;
        };
    }

    private void takeTheThirdClass(Player player, Window window) {
        final PlayerClass own = player.getPlayerClass();
        if ((own.level() == THIRD_GROUP) && (player.getLevel() >= THIRD_TRANSFER_LEVEL)) {
            own.getNextClasses().stream().findFirst().ifPresent(next -> {
                if (terms.letsChoose(own)) {
                    showTheOffers(player, window, next);
                } else {
                    transfer(
                            player,
                            window,
                            next,
                            terms.offersFor(own).stream().findFirst().orElse(null));
                }
            });
        } else {
            window.open((own.level() == FOURTH_GROUP) ? THIRD_TRANSFER_DONE : "test_server_helper024.html");
        }
    }

    private void takeTheClass(Player player, Window window, PlayerClass wanted) {
        if (!mayBecome(player, wanted) || terms.offersFor(wanted.getParent()).isEmpty()) {
            return;
        }

        if (terms.letsChoose(wanted.getParent())) {
            showTheOffers(player, window, wanted);
        } else {
            transfer(player, window, wanted, null);
        }
    }

    private void takeTheOffer(Player player, Window window, PlayerClass wanted, Offer offer) {
        if (mayBecome(player, wanted) && terms.offersFor(wanted.getParent()).contains(offer)) {
            transfer(player, window, wanted, offer);
        }
    }

    private static boolean mayBecome(Player player, PlayerClass wanted) {
        final PlayerClass own = player.getPlayerClass();
        final boolean isGroupOpen;
        if ((own.level() <= SECOND_GROUP) && (player.getLevel() >= SECOND_TRANSFER_LEVEL)) {
            isGroupOpen = (wanted.level() == THIRD_GROUP)
                    || ((own.level() == FIRST_GROUP) && (wanted.level() == SECOND_GROUP));
        } else if ((own.level() == FIRST_GROUP) && (player.getLevel() >= FIRST_TRANSFER_LEVEL)) {
            isGroupOpen = wanted.level() == SECOND_GROUP;
        } else if ((own.level() == THIRD_GROUP) && (player.getLevel() >= THIRD_TRANSFER_LEVEL)) {
            isGroupOpen = wanted.level() == FOURTH_GROUP;
        } else {
            isGroupOpen = false;
        }
        return isGroupOpen && wanted.equalsOrChildOf(own);
    }

    private void transfer(Player player, Window window, PlayerClass wanted, @Nullable Offer offer) {
        if (!services.transfer(player, wanted.getId(), offer)) {
            player.tell(ScriptText.NOT_ENOUGH_ITEMS);
            return;
        }

        player.tell(new SoundPlayed("ItemSound.quest_fanfare_2"));
        window.open("test_server_helper021.html");
    }

    private void showTheOffers(Player player, Window window, PlayerClass wanted) {
        final String rows = terms.offersFor(wanted.getParent()).stream()
                .map(offer -> rowsOf(offer, wanted))
                .collect(Collectors.joining());
        window.open("cc_options.html", Map.of("name", services.classNameOf(wanted.getId())), Map.of("options", rows));
    }

    private String rowsOf(Offer offer, PlayerClass wanted) {
        final String link = "bypass -h Script ClassMaster setclass " + wanted.getId() + " "
                + terms.getOffers().indexOf(offer);
        final String name = (offer.name() == null) ? ":" : offer.name() + ":";
        return LINE
                + "<tr><td><table bgcolor=3f3f3f width=100%>"
                + "<tr><td align=center><a action=\"" + link + "\">" + name + "</a></td></tr>"
                + "<tr><td><table width=276>"
                + "<tr><td>Requirements:</td></tr>" + costOf(offer)
                + "<tr><td>Rewards:</td></tr>" + rewardsOf(offer)
                + "</table></td></tr>"
                + "</table></td></tr>"
                + LINE;
    }

    private String costOf(Offer offer) {
        return offer.cost().isEmpty() ? "<tr><td><font color=LEVEL>Free</font></td></tr>" : rowsOf(offer.cost());
    }

    private String rewardsOf(Offer offer) {
        final String rewards = rowsOf(offer.rewards())
                + (offer.noble() ? "<tr><td><font color=\"LEVEL\">Noblesse status.</font></td></tr>" : "")
                + (offer.hero() ? "<tr><td><font color=\"LEVEL\">Hero status.</font></td></tr>" : "");
        return rewards.isEmpty() ? "<tr><td><font color=LEVEL>none</font></td></tr>" : rewards;
    }

    private String rowsOf(List<ItemHolder> items) {
        return items.stream()
                .map(item -> "<tr><td><font color=\"LEVEL\">" + item.getCount() + "</font></td><td>"
                        + services.itemNameOf(item.getId()) + "</td><td width=30></td></tr>")
                .collect(Collectors.joining());
    }

    private void remind(Player player) {
        if (isReadyForATransfer(player)) {
            player.tell(new TutorialMarkShown(MARK));
        }
    }

    private void openTheTransfer(PageClick press) {
        final Player player = press.player();
        if (isReadyForATransfer(player)) {
            press.open(
                    switch (player.getPlayerClass().level()) {
                        case FIRST_GROUP -> pageOfTheFirstTransfer(player);
                        case SECOND_GROUP -> pageOfTheSecondTransfer(player);
                        default -> "qm_thirdclass.html";
                    });
        }
    }

    private boolean isReadyForATransfer(Player player) {
        return !terms.offersFor(player.getPlayerClass()).isEmpty()
                && switch (player.getPlayerClass().level()) {
                    case FIRST_GROUP -> player.getLevel() >= FIRST_TRANSFER_LEVEL;
                    case SECOND_GROUP -> player.getLevel() >= SECOND_TRANSFER_LEVEL;
                    case THIRD_GROUP -> player.getLevel() >= THIRD_TRANSFER_LEVEL;
                    default -> false;
                };
    }
}
