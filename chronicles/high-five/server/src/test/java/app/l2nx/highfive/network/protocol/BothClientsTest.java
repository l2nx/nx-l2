/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.admin.command.InspectPlayer;
import app.l2nx.highfive.admin.view.DrawingShown;
import app.l2nx.highfive.admin.view.PacketForged;
import app.l2nx.highfive.character.command.EndMovie;
import app.l2nx.highfive.character.command.ListStartingClasses;
import app.l2nx.highfive.character.command.RecolorTitle;
import app.l2nx.highfive.character.command.ResetTitle;
import app.l2nx.highfive.character.view.DiceRolled;
import app.l2nx.highfive.character.view.PcCafePointsShown;
import app.l2nx.highfive.character.view.StartingClassesShown;
import app.l2nx.highfive.character.view.TitleChanged;
import app.l2nx.highfive.character.view.TitleColorsOffered;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.TimerShown;
import app.l2nx.highfive.combat.view.AttackSpeedShown;
import app.l2nx.highfive.communityboard.command.OpenBoard;
import app.l2nx.highfive.communityboard.command.WriteOnBoard;
import app.l2nx.highfive.communityboard.view.BoardShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.duel.DuelAnswer;
import app.l2nx.highfive.duel.command.AnswerDuelChallenge;
import app.l2nx.highfive.duel.command.ChallengeToDuel;
import app.l2nx.highfive.duel.command.SurrenderDuel;
import app.l2nx.highfive.duel.view.DuelAsked;
import app.l2nx.highfive.duel.view.DuelEnded;
import app.l2nx.highfive.duel.view.DuelReady;
import app.l2nx.highfive.duel.view.DuelStarted;
import app.l2nx.highfive.duel.view.OpponentShown;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.fishing.command.ShowFishingRanking;
import app.l2nx.highfive.friend.view.FriendView;
import app.l2nx.highfive.henna.view.HennasInspected;
import app.l2nx.highfive.henna.view.HennasShown;
import app.l2nx.highfive.inventory.command.CrystallizeItem;
import app.l2nx.highfive.inventory.command.ShowInventory;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.InventorySettings;
import app.l2nx.highfive.item.view.CalculatorShown;
import app.l2nx.highfive.item.view.ChristmasSealShown;
import app.l2nx.highfive.item.view.PremiumItemsShown;
import app.l2nx.highfive.item.view.PremiumItemsWaiting;
import app.l2nx.highfive.itemauction.command.BidInItemAuction;
import app.l2nx.highfive.itemauction.command.ShowItemAuction;
import app.l2nx.highfive.login.command.AskSecondaryPassword;
import app.l2nx.highfive.login.command.EnterSecondaryPassword;
import app.l2nx.highfive.login.command.SetSecondaryPassword;
import app.l2nx.highfive.login.view.SecondaryPasswordAsked;
import app.l2nx.highfive.login.view.SecondaryPasswordAsked.Need;
import app.l2nx.highfive.login.view.SecondaryPasswordChecked;
import app.l2nx.highfive.login.view.SecondaryPasswordChecked.Result;
import app.l2nx.highfive.login.view.SecondaryPasswordSet;
import app.l2nx.highfive.mail.command.AddMailContact;
import app.l2nx.highfive.mail.command.RemoveMailContact;
import app.l2nx.highfive.mail.command.ShowMailContacts;
import app.l2nx.highfive.mail.command.ShowMailFriends;
import app.l2nx.highfive.mail.view.MailContactAdded;
import app.l2nx.highfive.mail.view.MailContactsShown;
import app.l2nx.highfive.mail.view.MailFriendsShown;
import app.l2nx.highfive.manor.command.BuySeeds;
import app.l2nx.highfive.manor.command.ListManorCastles;
import app.l2nx.highfive.manor.command.PlanCrops;
import app.l2nx.highfive.manor.command.PlanSeeds;
import app.l2nx.highfive.manor.command.SellCrops;
import app.l2nx.highfive.manor.view.CropBuyersShown;
import app.l2nx.highfive.manor.view.CropPlanShown;
import app.l2nx.highfive.manor.view.CropProcurementShown;
import app.l2nx.highfive.manor.view.CropsToSellShown;
import app.l2nx.highfive.manor.view.ManorBasicsShown;
import app.l2nx.highfive.manor.view.ManorCastlesListed;
import app.l2nx.highfive.manor.view.SeedPlanShown;
import app.l2nx.highfive.manor.view.SeedProductionShown;
import app.l2nx.highfive.manor.view.SeedTraits;
import app.l2nx.highfive.matching.RoomSearch;
import app.l2nx.highfive.matching.RoomSettings;
import app.l2nx.highfive.matching.command.ChangeChannelRoom;
import app.l2nx.highfive.matching.command.DismissChannelRoom;
import app.l2nx.highfive.matching.command.EnterChannelRoom;
import app.l2nx.highfive.matching.command.LeaveChannelRoom;
import app.l2nx.highfive.matching.command.ListChannelLeaders;
import app.l2nx.highfive.matching.command.ListChannelRooms;
import app.l2nx.highfive.matching.command.OpenChannelRoom;
import app.l2nx.highfive.matching.command.OustFromChannelRoom;
import app.l2nx.highfive.matching.view.ChannelLeadersListed;
import app.l2nx.highfive.matching.view.ChannelRoomClosed;
import app.l2nx.highfive.matching.view.ChannelRoomMemberChanged;
import app.l2nx.highfive.matching.view.ChannelRoomMembersShown;
import app.l2nx.highfive.matching.view.ChannelRoomShown;
import app.l2nx.highfive.matching.view.ChannelRoomStanding;
import app.l2nx.highfive.matching.view.ChannelRoomsListed;
import app.l2nx.highfive.matching.view.RoomEvents;
import app.l2nx.highfive.matching.view.RoomMemberChanged.Change;
import app.l2nx.highfive.mechanics.olympiad.CompetitionType;
import app.l2nx.highfive.mechanics.olympiad.OlympiadInfo;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.message.view.DayTimeShown;
import app.l2nx.highfive.message.view.FreyaHallShown;
import app.l2nx.highfive.message.view.MovieStarted;
import app.l2nx.highfive.message.view.RedSkyShown;
import app.l2nx.highfive.minigame.command.ChangeBlockCheckerEntry;
import app.l2nx.highfive.minigame.command.ShowEventRanking;
import app.l2nx.highfive.minigame.command.VoteForBlockChecker;
import app.l2nx.highfive.minigame.view.BlockCheckerShown;
import app.l2nx.highfive.minigame.view.ColiseumKillsShown;
import app.l2nx.highfive.minigame.view.ColiseumRecordShown;
import app.l2nx.highfive.minigame.view.EventRankingShown;
import app.l2nx.highfive.minigame.view.MatchLeft;
import app.l2nx.highfive.minigame.view.MatchPhase;
import app.l2nx.highfive.minigame.view.MatchPointsShown;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.minigame.view.MonsterRaceShown;
import app.l2nx.highfive.mount.view.MountChanged;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Frames;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Mappers;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Frames;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Mappers;
import app.l2nx.highfive.npcservice.command.TakePremiumItem;
import app.l2nx.highfive.olympiad.command.LeaveOlympiadMatch;
import app.l2nx.highfive.olympiad.command.SetHeroWords;
import app.l2nx.highfive.olympiad.command.ShowOlympiadMatches;
import app.l2nx.highfive.olympiad.view.HeroesShown;
import app.l2nx.highfive.olympiad.view.HeroesShown.HeroView;
import app.l2nx.highfive.olympiad.view.OlympiadBattleLeft;
import app.l2nx.highfive.olympiad.view.OlympiadMatchDecided;
import app.l2nx.highfive.olympiad.view.OlympiadMatchesShown;
import app.l2nx.highfive.olympiad.view.OlympiadModeChanged;
import app.l2nx.highfive.olympiad.view.OlympiadModeChanged.Mode;
import app.l2nx.highfive.olympiad.view.OlympiadParticipantShown;
import app.l2nx.highfive.pet.command.NamePet;
import app.l2nx.highfive.pet.view.ServitorTimeShown;
import app.l2nx.highfive.pet.view.SummonWindowShown;
import app.l2nx.highfive.petition.command.CancelPetition;
import app.l2nx.highfive.petition.command.ListGameMasters;
import app.l2nx.highfive.petition.command.RatePetition;
import app.l2nx.highfive.petition.command.SubmitPetition;
import app.l2nx.highfive.petition.view.PetitionRatingAsked;
import app.l2nx.highfive.quest.command.PressTutorialMark;
import app.l2nx.highfive.quest.command.ReportTutorialEvent;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.highfive.quest.view.QuestsInspected;
import app.l2nx.highfive.quest.view.TutorialEventsAwaited;
import app.l2nx.highfive.raidboss.command.ShowRaidPoints;
import app.l2nx.highfive.raidboss.view.RaidPointsShown;
import app.l2nx.highfive.replication.command.ResendSurroundings;
import app.l2nx.highfive.replication.view.NpcStateChanged;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.residence.view.ClanHallDecorationShown;
import app.l2nx.highfive.sevensigns.Cabal;
import app.l2nx.highfive.sevensigns.command.ShowSevenSigns;
import app.l2nx.highfive.sevensigns.view.FestivalsShown;
import app.l2nx.highfive.sevensigns.view.SealForecastShown;
import app.l2nx.highfive.sevensigns.view.SealVotesShown;
import app.l2nx.highfive.sevensigns.view.StandingsShown;
import app.l2nx.highfive.shop.command.BuyMallProduct;
import app.l2nx.highfive.shop.command.ShowGamePoints;
import app.l2nx.highfive.shop.command.ShowMallProduct;
import app.l2nx.highfive.shop.command.ShowMallProducts;
import app.l2nx.highfive.shop.command.ShowRecentMallProducts;
import app.l2nx.highfive.shop.command.TryOnItems;
import app.l2nx.highfive.shop.view.GamePointsShown;
import app.l2nx.highfive.shop.view.MallProduct;
import app.l2nx.highfive.shop.view.MallProductShown;
import app.l2nx.highfive.shop.view.MallProductsShown;
import app.l2nx.highfive.shop.view.MallPurchaseEnded;
import app.l2nx.highfive.shop.view.RecentMallProductsShown;
import app.l2nx.highfive.shop.view.TriedOnShown;
import app.l2nx.highfive.shop.view.TryOnOffersShown;
import app.l2nx.highfive.shortcut.view.KeyMappingLoaded;
import app.l2nx.highfive.siege.SiegeEntry;
import app.l2nx.highfive.siege.command.ChangeSiegeEntry;
import app.l2nx.highfive.siege.command.ChooseSiegeTime;
import app.l2nx.highfive.siege.command.DecideSiegeDefender;
import app.l2nx.highfive.siege.command.ShowFortressSieges;
import app.l2nx.highfive.siege.command.ShowSiegeAttackers;
import app.l2nx.highfive.siege.command.ShowSiegeDefenders;
import app.l2nx.highfive.siege.view.FortressSiegeShown;
import app.l2nx.highfive.siege.view.SiegeAttackersShown;
import app.l2nx.highfive.siege.view.SiegeClanView;
import app.l2nx.highfive.siege.view.SiegeDefendersShown;
import app.l2nx.highfive.siege.view.SiegeShown;
import app.l2nx.highfive.skill.view.HpRecoveryShown;
import app.l2nx.highfive.skill.view.SkillsInspected;
import app.l2nx.highfive.skill.view.SkillsShown;
import app.l2nx.highfive.skill.view.SoulTaken;
import app.l2nx.highfive.teleport.command.ChangeBookmark;
import app.l2nx.highfive.teleport.command.DeleteBookmark;
import app.l2nx.highfive.teleport.command.LeaveObservation;
import app.l2nx.highfive.teleport.command.SaveBookmark;
import app.l2nx.highfive.teleport.command.ShowBookmarks;
import app.l2nx.highfive.teleport.command.TeleportToBookmark;
import app.l2nx.highfive.teleport.view.ObservationEnded;
import app.l2nx.highfive.teleport.view.ObservationStarted;
import app.l2nx.highfive.territory.command.ChangeTerritoryWarEntry;
import app.l2nx.highfive.territory.command.ShowTerritories;
import app.l2nx.highfive.territory.view.TerritoriesShown;
import app.l2nx.highfive.territory.view.TerritoryView;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.territory.view.TerritoryWarShown.Owner;
import app.l2nx.highfive.territory.view.TerritoryWardsShown;
import app.l2nx.highfive.territory.view.TerritoryWardsShown.Ward;
import app.l2nx.highfive.world.view.TestVitals;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * One event in the bytes of either client. Those of High Five are what its packets were before they became events; for the
 * other one the fields are taken to be the same, and no real client has confirmed it.
 */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.INVENTORY")
class BothClientsTest {
    private final ChangedSetting<InventorySettings> slots =
            ChangedSetting.of(GameSettings.INVENTORY, "slots.dwarf=10", "slots.others=10", "slots.game-master=10");

    @AfterEach
    void restore() {
        slots.close();
    }

    private static final SeedTraits SEED = new SeedTraits(5, 101, 102);
    private static final String TRAITS = "05000000 01 65000000 01 66000000";
    /** Always on sale, never out of stock. */
    private static final String ON_SALE = "00000000 00000000 00 00 00 00 00 00000000 00000000";

    /** The first of a race, up to the speeds: its places are those of the track. */
    private static final String RUNNER =
            "07000000 5bbb0f00 1b370000 73c60200 12f2ffff 302f0000 73c60200 12f2ffff 000000000000f03f 0000000000000040 78000000";

    private static final String MATCHES = "00000000 03000000 00000000 03000000 01000000 02000000"
            + text("Al") + text("Bo") + "04000000 02000000 01000000" + text("Al") + text("Bo")
            + "05000000 ffffffff 02000000" + text("Al") + text("Bo");
    private static final List<TerritoryView> TERRITORIES = List.of(
            new TerritoryView(81, "Gludio", "Cl", List.of(81, 82)), new TerritoryView(83, "Giran", "Bo", List.of()));
    private static final String DOMINIONS = "02000000 51000000" + text("gludio_dominion") + text("Cl")
            + "02000000 51000000 52000000 64000000 53000000" + text("giran_dominion") + text("Bo")
            + "00000000 64000000";
    /** From the number of clans on. */
    private static final String REGISTRY = "02000000 03000000 64000000 32000000 01000000 00000000 01000000 02000000"
            + "51000000 02000000 51000000 52000000 53000000 00000000";
    /** A team of one. */
    private static final String AL =
            "01000000" + text("Al") + text("") + "00000000 58000000 10270000 14000000 fdffffff";

    private static final String BO =
            "01000000" + text("Bo") + text("Cl") + "05000000 58000000 10270000 14000000 fdffffff";
    private static final String HEROES = "02000000" + text("Al") + "58000000" + text("Cl") + "05000000" + text("Ally")
            + "06000000 02000000" + text("Bo") + "59000000" + text("") + "00000000" + text("") + "00000000 01000000";

    private static final GameProtocolAdapter P267 = new P267Adapter(new P267Mappers(List.of()));
    private static final GameProtocolAdapter P557 = new P557Adapter(new P557Mappers(List.of()));
    private static final int PLAYER = 0x10000001;

    private static final String BOARD =
            "7b01" + text("bypass _bbshome") + text("bypass _bbsgetfav") + text("bypass _bbsloc")
                    + text("bypass _bbsclan") + text("bypass _bbsmemo") + text("bypass _maillist")
                    + text("bypass _friendlist") + text("bypass bbs_add_fav");
    private static final String PAGE =
            BOARD + text("101\bHi") + "|" + BOARD + text("102\bnull") + "|" + BOARD + text("103\bnull");
    private static final String FORM = BOARD + text("1001\bHi") + "|" + BOARD
            + text("1002\b0\b0\b0\b0\b0\b0\bAl\b5\bacc\b9\b \b \bold\b0\b0\b0\b0\b");

    private static String text(String text) {
        return HexFormat.of().formatHex(text.getBytes(StandardCharsets.UTF_16LE)) + "0000";
    }

    private static final String TIME_REMAINING =
            "%08x".formatted(Integer.reverseBytes(NpcStringId.TIME_REMAINING.getId()));
    private static final String CLOCK =
            "01000010 01000000 00000000 00000000" + text("1") + text("2") + text("5") + text("10") + text("0");

    private static TimerShown clock(NpcLine line) {
        return TimerShown.builder()
                .handle(PLAYER)
                .gone(true)
                .countsUp(true)
                .from(125)
                .to(600)
                .line(line)
                .build();
    }

    private static final String AL_OF_P557 =
            "01000000" + text("Al") + text("") + "00000000 58000000 1027000000000000 14000000 fdffffff 00000000";

    private static final String BO_OF_P557 =
            "01000000" + text("Bo") + text("Cl") + "05000000 58000000 1027000000000000 14000000 fdffffff 00000000";
    private static final String NO_ROUNDS = "00 00 00 00000000 00000000";
    private static final String SERVER = "%08x".formatted(Integer.reverseBytes(ServerConfig.SERVER_ID));
    private static final String HEROES_OF_P557 = "02000000" + text("Al") + "58000000" + text("Cl") + "05000000"
            + text("Ally") + "06000000 02000000" + SERVER + "00" + text("Bo") + "59000000" + text("") + "00000000"
            + text("")
            + "00000000 01000000" + SERVER + "00";
    /** At every hour of every day from 1980 to 2037, never out of stock, for everybody; then the item. */
    private static final String SALE_OF_P557 = "00000000 7008cf12 f058ce7e 7f 00 00 17 3b ffffffff ffffffff 00 00 00"
            + "00000000 00000000 00000000 00000000 01 39000000 05000000 09000000 01000000";

    private static final Instant NOW = Instant.ofEpochSecond(0x65000000);
    private static final SiegeClanView DEFENDER = SiegeClanView.builder()
            .clanId(7)
            .name("Al")
            .leader("Bo")
            .crestId(8)
            .allianceId(9)
            .allianceName("Cy")
            .allianceCrestId(10)
            .build();
    private static final String SIEGE = "03000000 01000000 07000000" + text("Al") + text("Bo") + "09000000" + text("Cy")
            + "00000065 3c000065 00000000";
    private static final String SIEGE_TO_SET =
            "03000000 01000000 00000000 0000 0000 00000000 0000 00000065 00000000 02000000 00000065 3c000065";
    private static final String ONE_CLAN = "03000000 00000000 01000000 00000000 01000000 01000000";
    private static final String CLAN = "07000000" + text("Al") + text("Bo") + "08000000 00000000";
    private static final String ALLIANCE = "09000000" + text("Cy") + "0000 0a000000";

    private static SiegeShown siege(SiegeClanView owner, Instant date, List<Instant> choices) {
        return SiegeShown.builder()
                .residenceId(3)
                .lord(true)
                .owner(owner)
                .now(NOW)
                .date(date)
                .choices(choices)
                .build();
    }

    private static MallProduct product(int id, int category) {
        return MallProduct.builder()
                .id(id)
                .category(category)
                .price(100)
                .itemTemplateId(57)
                .count(5)
                .weight(9)
                .tradable(true)
                .build();
    }

    private static Arguments row(String name, ViewEvent event, String p267, String p557) {
        return Arguments.of(name, event, p267, p557);
    }

    private static MountChanged mount(MountType type, int npcId) {
        return MountChanged.builder()
                .handle(PLAYER)
                .mount(type)
                .npcId(npcId)
                .x(1)
                .y(-2)
                .z(3)
                .build();
    }

    static Stream<Arguments> events() {
        return Stream.of(
                row(
                        "a title",
                        new TitleChanged(PLAYER, "Ai"),
                        "cc 01000010 4100 6900 0000",
                        "cc 01000010 4100 6900 0000"),
                row("no title", new TitleChanged(PLAYER, null), "cc 01000010 0000", "cc 01000010 0000"),
                row(
                        "mounts a strider",
                        mount(MountType.STRIDER, 12_526),
                        "8c 01000010 01000000 01000000 2e730f00 01000000 feffffff 03000000",
                        "8c 01000010 01000000 01000000 2e730f00 01000000 feffffff 03000000"),
                row(
                        "on foot again",
                        mount(MountType.NONE, 0),
                        "8c 01000010 00000000 00000000 40420f00 01000000 feffffff 03000000",
                        "8c 01000010 00000000 00000000 40420f00 01000000 feffffff 03000000"),
                row(
                        "the state of an NPC",
                        new NpcStateChanged(PLAYER, 100),
                        "fe be00 01000010 64000000",
                        "fe c200 01000010 64000000"),
                row("what the tutorial waits for", new TutorialEventsAwaited(1), "a8 01000000", "a8 01000000"),
                row(
                        "a dice",
                        DiceRolled.builder()
                                .handle(PLAYER)
                                .itemTemplateId(4_625)
                                .number(6)
                                .x(1)
                                .y(-2)
                                .z(3)
                                .build(),
                        "da 01000010 11120000 06000000 01000000 feffffff 03000000",
                        "da 01000010 11120000 06000000 01000000 feffffff 03000000"),
                row("a calculator", new CalculatorShown(4_393), "e2 29110000", "e2 29110000"),
                row(
                        "what may be tried on",
                        TryOnOffersShown.builder()
                                .listId(3_000_100)
                                .adena(1_000)
                                .price(10)
                                .itemTemplateIds(List.of(68))
                                .build(),
                        "f5 c0130000 e803000000000000 24c72d00 0100 44000000 0000 8000 0a00000000000000",
                        "f5 c0130000 e803000000000000 24c72d00 0100 44000000 0000 8000000000000000 0a00000000000000"),
                row(
                        "a sword tried on",
                        new TriedOnShown(Map.of(Inventory.PAPERDOLL_RHAND, 68)),
                        "f6 19000000" + " 00000000".repeat(7) + " 44000000" + " 00000000".repeat(6) + " 44000000"
                                + " 00000000".repeat(4),
                        "f6 19000000" + " 00000000".repeat(7) + " 44000000" + " 00000000".repeat(6) + " 44000000"
                                + " 00000000".repeat(4)),
                row("a page of the board", new BoardShown("Hi", null), PAGE, PAGE),
                row(
                        "a page of the board with a text to edit",
                        new BoardShown(
                                "Hi",
                                BoardShown.EditedText.builder()
                                        .handle(5)
                                        .writer("Al")
                                        .account("acc")
                                        .text("old")
                                        .build()),
                        FORM,
                        FORM),
                row("a petition to rate", PetitionRatingAsked.INSTANCE, "fc", "fc"),
                row("a film", new MovieStarted(15), "fe 9900 0f000000", "fe 9a00 0f000000"),
                row(
                        "a soul flies to a player",
                        new SoulTaken(PLAYER, 5),
                        "fe 5d00 05000000 01000010 00000000",
                        "fe 5e00 05000000 01000010 00000000"),
                row(
                        "the hall of Freya is whole",
                        new FreyaHallShown(false),
                        "fe c200 00000000 00000000 01000000",
                        "fe c600 00000000 00000000 01000000"),
                row(
                        "the hall of Freya is destroyed",
                        new FreyaHallShown(true),
                        "fe c200 00000000 00000000 02000000",
                        "fe c600 00000000 00000000 02000000"),
                row(
                        "a clock",
                        clock(new NpcLine.Text("Hi")),
                        "fe 8e00" + CLOCK + "ffffffff" + text("Hi"),
                        "fe 8f00" + CLOCK + "ffffffff" + text("Hi")),
                row(
                        "a clock with a text of the client",
                        clock(NpcLine.localized(NpcStringId.TIME_REMAINING)),
                        "fe 8e00" + CLOCK + TIME_REMAINING,
                        "fe 8f00" + CLOCK + TIME_REMAINING),
                row(
                        "a clock without a text",
                        clock(null),
                        "fe 8e00" + CLOCK + "ffffffff 0000",
                        "fe 8f00" + CLOCK + "ffffffff 0000"),
                row(
                        "a challenge to a duel",
                        new DuelAsked("Al", true),
                        "fe 4c00" + text("Al") + "01000000",
                        "fe 4d00" + text("Al") + "01000000"),
                row("a duel is ready", new DuelReady(false), "fe 4d00 00000000", "fe 4e00 00000000"),
                row("a duel starts", new DuelStarted(true), "fe 4e00 01000000", "fe 4f00 01000000"),
                row("a duel is over", new DuelEnded(false), "fe 4f00 00000000", "fe 5000 00000000"),
                row(
                        "an opponent",
                        OpponentShown.builder()
                                .handle(PLAYER)
                                .name("Al")
                                .classId(2)
                                .level(76)
                                .vitals(new TestVitals(10, 20, 30, 40, 50, 60))
                                .build(),
                        "fe 5000" + text("Al")
                                + "01000010 02000000 4c000000 0a000000 14000000 1e000000 28000000 32000000 3c000000",
                        "fe 5100" + text("Al")
                                + "01000010 02000000 4c000000 0a000000 14000000 1e000000 28000000 32000000 3c000000"),
                row(
                        "a siege to be fought",
                        siege(DEFENDER, NOW.plusSeconds(60), List.of()),
                        "c9" + SIEGE,
                        "c9" + SIEGE),
                row(
                        "a siege whose time the lord may choose",
                        siege(null, null, List.of(NOW, NOW.plusSeconds(60))),
                        "c9" + SIEGE_TO_SET,
                        "c9" + SIEGE_TO_SET),
                row(
                        "who attacks",
                        new SiegeAttackersShown(3, List.of(DEFENDER)),
                        "ca" + ONE_CLAN + CLAN + ALLIANCE,
                        "ca" + ONE_CLAN + CLAN + ALLIANCE),
                row(
                        "who defends",
                        new SiegeDefendersShown(
                                3, List.of(new SiegeDefendersShown.Defender(DEFENDER, SiegeClanType.DEFENDER_PENDING))),
                        "cb" + ONE_CLAN + CLAN + "02000000" + ALLIANCE,
                        "cb" + ONE_CLAN + CLAN + "02000000" + ALLIANCE),
                row(
                        "a fortress with two barracks taken",
                        new FortressSiegeShown(101, 5, 2),
                        "fe 1700 65000000 05000000 02000000",
                        "fe 1700 65000000 05000000 02000000"),
                row(
                        "a fortress without commanders",
                        new FortressSiegeShown(101, 2, null),
                        "fe 1700 65000000 02000000 00000000 00000000",
                        "fe 1700 65000000 02000000 00000000 00000000"),
                row(
                        "a decorated clan hall",
                        ClanHallDecorationShown.builder()
                                .clanHallId(22)
                                .hp(1)
                                .mp(2)
                                .exp(1)
                                .teleport(2)
                                .curtains(1)
                                .items(2)
                                .support(1)
                                .platform(2)
                                .build(),
                        "fd 16000000 01 02 02 01 02 00 01 02 01 01 02 02",
                        "fd 16000000 01 02 02 01 02 00 01 02 01 01 02 02"),
                row(
                        "a second password to create",
                        new SecondaryPasswordAsked(Need.CREATE),
                        "fe e500 00000000 00000000",
                        "fe 0801 00000000 00000000"),
                row(
                        "a second password to enter",
                        new SecondaryPasswordAsked(Need.ENTER),
                        "fe e500 01000000 00000000",
                        "fe 0801 01000000 00000000"),
                row(
                        "no second password is needed",
                        new SecondaryPasswordAsked(Need.NOTHING),
                        "fe e500 02000000 00000000",
                        "fe 0801 02000000 00000000"),
                row(
                        "the right second password",
                        new SecondaryPasswordChecked(Result.ACCEPTED, 1),
                        "fe e600 00000000 01000000",
                        "fe 0901 00000000 01000000"),
                row(
                        "a wrong second password",
                        new SecondaryPasswordChecked(Result.WRONG, 3),
                        "fe e600 01000000 03000000",
                        "fe 0901 01000000 03000000"),
                row(
                        "one wrong second password too many",
                        new SecondaryPasswordChecked(Result.BANNED, 5),
                        "fe e600 02000000 05000000",
                        "fe 0901 02000000 05000000"),
                row(
                        "a new second password",
                        new SecondaryPasswordSet(true),
                        "fe e700 00 00000000 00000000",
                        "fe 0a01 00 00000000 00000000"),
                row(
                        "a second password too easy to guess",
                        new SecondaryPasswordSet(false),
                        "fe e700 00 01000000 00000000",
                        "fe 0a01 00 01000000 00000000"),
                row(
                        "matches of the Olympiad",
                        new OlympiadMatchesShown(List.of(
                                match(3, CompetitionType.NON_CLASSED, true),
                                match(4, CompetitionType.CLASSED, false),
                                match(5, CompetitionType.TEAMS, true))),
                        "fe d400" + MATCHES,
                        "fe d800" + MATCHES),
                row(
                        "a match of the Olympiad that the second won",
                        OlympiadMatchDecided.of(false, 2, List.of(fighter("Al", null)), List.of(fighter("Bo", "Cl"))),
                        "fe d400 01000000 00000000" + text("Bo") + "02000000" + BO + "01000000" + AL,
                        "fe d800 01000000 00000000" + text("Bo") + "02000000" + BO_OF_P557 + "01000000" + AL_OF_P557
                                + NO_ROUNDS),
                row(
                        "a match of the Olympiad that the first won",
                        OlympiadMatchDecided.of(false, 1, List.of(fighter("Al", null)), List.of(fighter("Bo", "Cl"))),
                        "fe d400 01000000 00000000" + text("Al") + "01000000" + AL + "02000000" + BO,
                        "fe d800 01000000 00000000" + text("Al") + "01000000" + AL_OF_P557 + "02000000" + BO_OF_P557
                                + NO_ROUNDS),
                row(
                        "a match of the Olympiad without a winner",
                        OlympiadMatchDecided.of(true, 0, List.of(fighter("Al", null)), List.of(fighter("Bo", "Cl"))),
                        "fe d400 01000000 01000000" + text("Bo") + "01000000" + BO + "02000000" + AL,
                        "fe d800 01000000 01000000" + text("Bo") + "01000000" + BO_OF_P557 + "02000000" + AL_OF_P557
                                + NO_ROUNDS),
                row(
                        "a participant of the Olympiad",
                        new OlympiadParticipantShown(1, 7, "Al", 88, 100, 200, 300, 400),
                        "fe 7a00 01 07000000" + text("Al") + "58000000 64000000 c8000000 2c010000 90010000",
                        "fe 7b00 01 07000000" + text("Al") + "58000000 64000000 c8000000 2c010000 90010000"),
                row("the battle of the Olympiad left", OlympiadBattleLeft.INSTANCE, "fe 2d00", "fe 2d00"),
                row("outside of the Olympiad", new OlympiadModeChanged(Mode.OUTSIDE), "fe 7c00 00", "fe 7d00 00"),
                row("fights in the Olympiad", new OlympiadModeChanged(Mode.FIGHTS), "fe 7c00 02", "fe 7d00 02"),
                row("watches the Olympiad", new OlympiadModeChanged(Mode.WATCHES), "fe 7c00 03", "fe 7d00 03"),
                row(
                        "the heroes",
                        new HeroesShown(List.of(
                                new HeroView("Al", 88, "Cl", 5, "Ally", 6, 2),
                                new HeroView("Bo", 89, null, 0, null, 0, 1))),
                        "fe 7900" + HEROES,
                        "fe 7a00" + HEROES_OF_P557),
                row(
                        "an observation begins",
                        new ObservationStarted(1, 2, -3),
                        "eb 01000000 02000000 fdffffff 00 c0 00",
                        "eb 01000000 02000000 fdffffff 00000000 c0000000"),
                row(
                        "an observation ends",
                        new ObservationEnded(1, 2, -3),
                        "ec 01000000 02000000 fdffffff",
                        "ec 01000000 02000000 fdffffff"),
                row(
                        "the territories",
                        new TerritoriesShown(TERRITORIES, Instant.ofEpochSecond(100)),
                        "fe 9200" + DOMINIONS,
                        "fe 9300" + DOMINIONS),
                row(
                        "the wards of the territories",
                        new TerritoryWardsShown(List.of(new Ward(81, 1, 2, -3))),
                        "fe 9300 01000000 51000000 01000000 02000000 fdffffff",
                        "fe 9400 01000000 51000000 01000000 02000000 fdffffff"),
                row(
                        "the registration for a war of territories",
                        territoryWar(new Owner("Cl", "Al", null)),
                        "fe 9000 51000000" + text("Cl") + text("Al") + text("") + REGISTRY,
                        "fe 9100 51000000" + text("Cl") + text("Al") + text("") + REGISTRY),
                row(
                        "the registration for a territory of nobody",
                        territoryWar(null),
                        "fe 9000 51000000" + text("No Owner") + text("No Owner") + text("No Ally") + REGISTRY,
                        "fe 9100 51000000" + text("No Owner") + text("No Owner") + text("No Ally") + REGISTRY),
                row(
                        "the seeds a manor sells",
                        new SeedProductionShown(3, true, List.of(new SeedProductionShown.Row(81, 4, 9, 50, SEED))),
                        "fe 2300"
                                + "01 03000000 00000000 01000000 51000000 0400000000000000 0900000000000000 3200000000000000"
                                + TRAITS,
                        "fe 2300"
                                + "01 03000000 00000000 01000000 51000000 0400000000000000 0900000000000000 3200000000000000"
                                + TRAITS),
                row(
                        "the crops a manor buys",
                        new CropProcurementShown(
                                3, false, List.of(new CropProcurementShown.Row(82, 4, 9, 50, 2, SEED))),
                        "fe 2400"
                                + "00 03000000 00000000 01000000 52000000 0400000000000000 0900000000000000 3200000000000000 02"
                                + TRAITS,
                        "fe 2400"
                                + "00 03000000 00000000 01000000 52000000 0400000000000000 0900000000000000 3200000000000000 02"
                                + TRAITS),
                row(
                        "the seeds of all manors",
                        new ManorBasicsShown(false, List.of(new ManorBasicsShown.Row(82, 7, 8, SEED))),
                        "fe 2500" + "00 01000000 52000000 05000000 07000000 08000000 01 65000000 01 66000000",
                        "fe 2500" + "00 01000000 52000000 05000000 07000000 08000000 01 65000000 01 66000000"),
                row(
                        "the plan of the seeds",
                        new SeedPlanShown(
                                3,
                                List.of(new SeedPlanShown.Row(
                                        81, SEED, 6, 7, 8, 9, null, new SeedPlanShown.Sale(4, 50)))),
                        "fe 2600" + "03000000 01000000 51000000" + TRAITS + "06000000 07000000 08000000 09000000"
                                + "0000000000000000 0000000000000000 0400000000000000 3200000000000000",
                        "fe 2600" + "03000000 01000000 51000000" + TRAITS + "06000000 07000000 08000000 09000000"
                                + "0000000000000000 0000000000000000 0400000000000000 3200000000000000"),
                row(
                        "the plan of the crops",
                        new CropPlanShown(
                                3,
                                List.of(new CropPlanShown.Row(
                                        82, SEED, 6, 8, 9, new CropPlanShown.Purchase(4, 50, 2), null))),
                        "fe 2b00" + "03000000 01000000 52000000" + TRAITS + "06000000 00000000 08000000 09000000"
                                + "0400000000000000 3200000000000000 02 0000000000000000 0000000000000000 00",
                        "fe 2b00" + "03000000 01000000 52000000" + TRAITS + "06000000 00000000 08000000 09000000"
                                + "0400000000000000 3200000000000000 02 0000000000000000 0000000000000000 00"),
                row(
                        "the crops a player may sell",
                        new CropsToSellShown(
                                3,
                                List.of(
                                        new CropsToSellShown.Row(7, 82, SEED, new CropsToSellShown.Demand(4, 50, 2), 6),
                                        new CropsToSellShown.Row(8, 83, SEED, null, 1))),
                        "fe 2c00" + "03000000 02000000 07000000 52000000" + TRAITS
                                + "03000000 0400000000000000 3200000000000000 02 0600000000000000 08000000 53000000"
                                + TRAITS
                                + "ffffffff 0000000000000000 0000000000000000 00 0100000000000000",
                        "fe 2c00" + "03000000 02000000 07000000 52000000" + TRAITS
                                + "03000000 0400000000000000 3200000000000000 02 0600000000000000 08000000 53000000"
                                + TRAITS
                                + "ffffffff 0000000000000000 0000000000000000 00 0100000000000000"),
                row(
                        "the manors that buy a crop",
                        new CropBuyersShown(82, List.of(new CropBuyersShown.Row(3, 4, 50, 2))),
                        "fe 7800" + "52000000 01000000 03000000 0400000000000000 3200000000000000 02",
                        "fe 7900" + "52000000 01000000 03000000 0400000000000000 3200000000000000 02"),
                row(
                        "the standings of the Seven Signs",
                        StandingsShown.builder()
                                .period(SevenSignsPeriod.COMPETITION)
                                .cycle(7)
                                .side(Cabal.DAWN)
                                .seal(3)
                                .stones(4)
                                .ancientAdena(5)
                                .dusk(new StandingsShown.Standing(1, 2, 3, 40))
                                .dawn(new StandingsShown.Standing(4, 5, 6, 60))
                                .build(),
                        "fb 01 01" + " 07000000 98040000 06050000 02 03 0400000000000000 0500000000000000"
                                + "0100000000000000 0200000000000000 0300000000000000 28"
                                + "0400000000000000 0500000000000000 0600000000000000 3c",
                        "fb 01 01" + " 07000000 98040000 06050000 02 03 0400000000000000 0500000000000000"
                                + "0100000000000000 0200000000000000 0300000000000000 28"
                                + "0400000000000000 0500000000000000 0600000000000000 3c"),
                row(
                        "the festivals of the Seven Signs",
                        new FestivalsShown(
                                SevenSignsPeriod.COMP_RESULTS,
                                List.of(new FestivalsShown.Festival(
                                        60,
                                        new FestivalsShown.Best(9, List.of("Al", "Bo")),
                                        new FestivalsShown.Best(0, List.of(""))))),
                        "fb 02 02" + " 0100 01 01 3c000000 0900000000000000 02" + text("Al") + text("Bo")
                                + "0000000000000000 01" + text(""),
                        "fb 02 02" + " 0100 01 01 3c000000 0900000000000000 02" + text("Al") + text("Bo")
                                + "0000000000000000 01" + text("")),
                row(
                        "the seals of the Seven Signs",
                        new SealVotesShown(
                                SevenSignsPeriod.SEAL_VALIDATION,
                                List.of(new SealVotesShown.Seal(1, Cabal.DUSK, 35, 9))),
                        "fb 03 03" + " 0a 23 01 01 01 23 09",
                        "fb 03 03" + " 0a 23 01 01 01 23 09"),
                row(
                        "the forecast of the Seven Signs",
                        new SealForecastShown(
                                SevenSignsPeriod.COMPETITION,
                                Cabal.DAWN,
                                List.of(
                                        new SealForecastShown.Seal(1, Cabal.DAWN, SealForecastShown.Reason.TAKEN),
                                        new SealForecastShown.Seal(2, Cabal.DUSK, SealForecastShown.Reason.KEPT),
                                        new SealForecastShown.Seal(3, Cabal.NONE, SealForecastShown.Reason.LOST))),
                        "fb 04 01" + " 02 03 01 02 0a050000 02 01 09050000 03 00 0b050000",
                        "fb 04 01" + " 02 03 01 02 0a050000 02 01 09050000 03 00 0b050000"),
                row(
                        "the points for raids",
                        new RaidPointsShown(2, 30, List.of(new RaidPointsShown.Boss(25001, 30))),
                        "fe 3400" + " 02000000 1e000000 01000000 a9610000 1e000000 00000000",
                        "fe 3400" + " 02000000 1e000000 01000000 a9610000 1e000000 00000000"),
                row(
                        "no points for raids",
                        new RaidPointsShown(0, 0, List.of()),
                        "fe 3400" + " 00000000 00000000 00000000 00000000 00000000 00000000",
                        "fe 3400" + " 00000000 00000000 00000000 00000000 00000000 00000000"),
                row(
                        "the address book",
                        new MailContactsShown(List.of("Al", "Bo")),
                        "fe d300" + " 02000000" + text("Al") + text("Bo"),
                        "fe d700" + " 02000000" + text("Al") + text("Bo")),
                row(
                        "a name added to the address book",
                        new MailContactAdded("Al", true),
                        "fe d200" + text("Al") + "01000000",
                        "fe d600" + text("Al") + "01000000"),
                row(
                        "a name the address book does not take",
                        new MailContactAdded("Al", false),
                        "fe d200" + text("Al") + "00000000",
                        "fe d600" + text("Al") + "00000000"),
                row(
                        "the colours of a title",
                        new TitleColorsOffered(7),
                        "fe 8300" + " 07000000",
                        "fe 8400" + " 07000000"),
                row(
                        "points of the PC cafe gained",
                        new PcCafePointsShown(100, 10, 2),
                        "fe 3200" + " 64000000 0a000000 01 2a000000 00 06000000",
                        "fe 3200" + " 64000000 0a000000 01 2a000000 00 06000000"),
                row(
                        "points of the PC cafe spent",
                        new PcCafePointsShown(100, -10, 0),
                        "fe 3200" + " 64000000 f6ffffff 01 2a000000 03 00000000",
                        "fe 3200" + " 64000000 f6ffffff 01 2a000000 03 00000000"),
                row(
                        "items an NPC keeps",
                        new PremiumItemsShown(7, List.of(new PremiumItemsShown.Row(3, 57, 100, "Event"))),
                        "fe 8600" + " 01000000 03000000 07000000 39000000 6400000000000000 00000000" + text("Event"),
                        "fe 8700" + " 01000000 03000000 07000000 39000000 6400000000000000 00000000" + text("Event")),
                row("an NPC keeps items", PremiumItemsWaiting.INSTANCE, "fe 8500", "fe 8600"),
                row(
                        "points for the item mall",
                        new GamePointsShown(7, 3_000_000_000L),
                        "fe d500" + " 07000000 005ed0b200000000 00000000",
                        "fe d900" + " 07000000 005ed0b200000000 00000000"),
                row(
                        "the products of the item mall",
                        new MallProductsShown(
                                1_000, List.of(product(1, 2), product(2, 6), product(3, 7), product(4, 8))),
                        "fe d600" + " 04000000 01000000 0200 64000000 00000000" + ON_SALE
                                + "02000000 0600 64000000 01000000" + ON_SALE + "03000000 0700 64000000 02000000"
                                + ON_SALE + "04000000 0800 64000000 03000000" + ON_SALE,
                        "fe da00" + " e803000000000000 0000000000000000 00 04000000 01000000 02 00 64000000 00"
                                + SALE_OF_P557
                                + "02000000 06 00 64000000 01" + SALE_OF_P557 + "03000000 07 00 64000000 04"
                                + SALE_OF_P557
                                + "04000000 08 00 64000000 04" + SALE_OF_P557),
                row(
                        "products bought before",
                        new RecentMallProductsShown(List.of(product(2, 6))),
                        "fe dc00" + " 01000000 02000000 0600 64000000 00000000" + ON_SALE,
                        "fe e000" + " 01000000 02000000 0600 64000000 00000000" + ON_SALE),
                row(
                        "a product of the item mall",
                        new MallProductShown(product(1, 2), 1_000, 500),
                        "fe d700" + " 01000000 64000000 01000000 39000000 05000000 09000000 01000000",
                        "fe db00" + " 01000000 64000000 01000000 39000000 05000000 09000000 01000000"
                                + "e803000000000000 f401000000000000 0000000000000000"),
                row(
                        "a purchase in the item mall: done",
                        new MallPurchaseEnded(MallPurchaseEnded.Result.BOUGHT),
                        "fe d800" + " 01000000",
                        "fe dc00" + " 01000000"),
                row(
                        "a purchase in the item mall: too few points",
                        new MallPurchaseEnded(MallPurchaseEnded.Result.NOT_ENOUGH_POINTS),
                        "fe d800" + " ffffffff",
                        "fe dc00" + " ffffffff"),
                row(
                        "a purchase in the item mall: no such product",
                        new MallPurchaseEnded(MallPurchaseEnded.Result.NO_SUCH_PRODUCT),
                        "fe d800" + " feffffff",
                        "fe dc00" + " feffffff"),
                row(
                        "a purchase in the item mall: no room",
                        new MallPurchaseEnded(MallPurchaseEnded.Result.NO_ROOM),
                        "fe d800" + " fcffffff",
                        "fe dc00" + " fcffffff"),
                row(
                        "a purchase in the item mall: too fast",
                        new MallPurchaseEnded(MallPurchaseEnded.Result.TOO_FAST),
                        "fe d800" + " f7ffffff",
                        "fe dc00" + " f7ffffff"),
                row(
                        "Block Checker: the teams",
                        new BlockCheckerShown.Teams(
                                3,
                                List.of(new BlockCheckerShown.Member(7, "Al")),
                                List.of(new BlockCheckerShown.Member(8, "Bo"))),
                        "fe 9700" + " 00000000 02000000 ffffffff 01000000 07000000" + text("Al") + "01000000 08000000"
                                + text("Bo"),
                        "fe 9800" + " 00000000 02000000 ffffffff 01000000 07000000" + text("Al") + "01000000 08000000"
                                + text("Bo")),
                row(
                        "Block Checker: one joins the red",
                        new BlockCheckerShown.Joined(new BlockCheckerShown.Member(7, "Al"), true),
                        "fe 9700" + " 01000000 ffffffff 01000000 07000000" + text("Al"),
                        "fe 9800" + " 01000000 ffffffff 01000000 07000000" + text("Al")),
                row(
                        "Block Checker: one leaves the blue",
                        new BlockCheckerShown.Left(7, false),
                        "fe 9700" + " 02000000 ffffffff 00000000 07000000",
                        "fe 9800" + " 02000000 ffffffff 00000000 07000000"),
                row(
                        "Block Checker: seconds to the start",
                        new BlockCheckerShown.StartsIn(10),
                        "fe 9700" + " 03000000 0a000000",
                        "fe 9800" + " 03000000 0a000000"),
                row(
                        "Block Checker: ready?",
                        BlockCheckerShown.ReadyAsked.INSTANCE,
                        "fe 9700" + " 04000000",
                        "fe 9800" + " 04000000"),
                row(
                        "Block Checker: one goes from the red",
                        new BlockCheckerShown.TeamChanged(7, true),
                        "fe 9700" + " 05000000 07000000 01000000 00000000",
                        "fe 9800" + " 05000000 07000000 01000000 00000000"),
                row(
                        "Block Checker: the list closes",
                        BlockCheckerShown.Closed.INSTANCE,
                        "fe 9700" + " ffffffff",
                        "fe 9800" + " ffffffff"),
                row(
                        "Block Checker: points of a player",
                        new BlockCheckerShown.PointsOfPlayer(new BlockCheckerShown.Points(300, 20, 30), 7, true, 5),
                        "fe 9800" + " 00000000 2c010000 14000000 1e000000 01000000 07000000 05000000",
                        "fe 9900" + " 00000000 2c010000 14000000 1e000000 01000000 07000000 05000000"),
                row(
                        "Block Checker: the red won",
                        new BlockCheckerShown.Ended(true),
                        "fe 9800" + " 01000000 01000000",
                        "fe 9900" + " 01000000 01000000"),
                row(
                        "Block Checker: points",
                        new BlockCheckerShown.Points(300, 20, 30),
                        "fe 9800" + " 02000000 2c010000 14000000 1e000000",
                        "fe 9900" + " 02000000 2c010000 14000000 1e000000"),
                row(
                        "the scores of a match",
                        new MatchScoresShown(
                                MatchPhase.GOES_ON,
                                List.of(new MatchScoresShown.Score("Al", 9), new MatchScoresShown.Score("Bo", 3))),
                        "fe 8900" + " 01000000 02000000" + text("Al") + "09000000" + text("Bo") + "03000000",
                        "fe 8a00" + " 01000000 02000000" + text("Al") + "09000000" + text("Bo") + "03000000"),
                row(
                        "the own points in a match",
                        new MatchPointsShown(9),
                        "fe 8a00" + " 09000000",
                        "fe 8b00" + " 09000000"),
                row("a match left", MatchLeft.INSTANCE, "fe 8b00", "fe 8c00"),
                row(
                        "the table of the Coliseum",
                        new ColiseumRecordShown(
                                MatchPhase.OVER,
                                1,
                                new ColiseumRecordShown.Side(4, List.of(new ColiseumRecordShown.Fighter("Al", 4, 1))),
                                new ColiseumRecordShown.Side(1, List.of())),
                        "fe 7e00" + " 02000000 01000000 02000000 04000000 01000000 01000000" + text("Al")
                                + "04000000 01000000 00000000",
                        "fe 7f00" + " 02000000 01000000 02000000 04000000 01000000 01000000" + text("Al")
                                + "04000000 01000000 00000000"),
                row(
                        "kills in the Coliseum",
                        new ColiseumKillsShown(4, 1),
                        "fe 7f00" + " 04000000 01000000",
                        "fe 8000" + " 04000000 01000000"),
                row(
                        "a race of monsters: at the start",
                        new MonsterRaceShown(MonsterRaceShown.Phase.PREPARED, List.of(runner(List.of()))),
                        "e3" + " ffffffff 00000000 01000000" + RUNNER
                                + "0000000000000000000000000000000000000000 00000000 00000000",
                        "e3" + " ffffffff 00000000 01000000" + RUNNER
                                + "0000000000000000000000000000000000000000 00000000 00000000"),
                row(
                        "a race of monsters: begun",
                        new MonsterRaceShown(
                                MonsterRaceShown.Phase.STARTED,
                                List.of(runner(
                                        IntStream.rangeClosed(1, 20).boxed().toList()))),
                        "e3" + " 00000000 da3b0000 01000000" + RUNNER
                                + "0102030405060708090a0b0c0d0e0f1011121314 00000000 00000000",
                        "e3" + " 00000000 da3b0000 01000000" + RUNNER
                                + "0102030405060708090a0b0c0d0e0f1011121314 00000000 00000000"),
                row(
                        "a race of monsters: over",
                        new MonsterRaceShown(MonsterRaceShown.Phase.OVER, List.of(runner(List.of()))),
                        "e3" + " c5350000 ffffffff 01000000" + RUNNER
                                + "0000000000000000000000000000000000000000 00000000 00000000",
                        "e3" + " c5350000 ffffffff 01000000" + RUNNER
                                + "0000000000000000000000000000000000000000 00000000 00000000"),
                row(
                        "a drawing",
                        new DrawingShown(
                                "Door5",
                                10,
                                20,
                                -16000,
                                List.of(new DrawingShown.Point("Hi", 0xffaabbcc, 1, 2, 3)),
                                List.of(new DrawingShown.Line(0x112233, 4, 5, 6, 7, 8, 9))),
                        "fe 1100" + text("Door5") + "0a000000 14000000 80c1ffff ffff0000 ffff0000 02000000" + "01"
                                + text("Hi")
                                + "aa000000 bb000000 cc000000 01000000 01000000 02000000 03000000" + "02" + text("")
                                + "11000000 22000000 33000000 00000000 04000000 05000000 06000000 07000000 08000000 09000000",
                        "fe 1100" + text("Door5") + "0a000000 14000000 80c1ffff ffff0000 ffff0000 02000000" + "01"
                                + text("Hi")
                                + "aa000000 bb000000 cc000000 01000000 01000000 02000000 03000000" + "02" + text("")
                                + "11000000 22000000 33000000 00000000 04000000 05000000 06000000 07000000 08000000 09000000"),
                row(
                        "a point without a text",
                        new DrawingShown(
                                "Z", 0, 0, 0, List.of(new DrawingShown.Point(null, 0x00ff00, 0, 0, -32768)), List.of()),
                        "fe 1100" + text("Z") + "00000000 00000000 00000000 ffff0000 ffff0000 01000000" + "01"
                                + text("") + "00000000 ff000000 00000000 00000000 00000000 00000000 0080ffff",
                        "fe 1100" + text("Z") + "00000000 00000000 00000000 ffff0000 ffff0000 01000000" + "01"
                                + text("") + "00000000 ff000000 00000000 00000000 00000000 00000000 0080ffff"),
                row("a red sky", new RedSkyShown(Duration.ofSeconds(10)), "fe 4100 0a000000", "fe 4200 0a000000"),
                row("the sun rises", new DayTimeShown(false), "12", "12"),
                row("the sun sets", new DayTimeShown(true), "13", "13"),
                row("a Christmas item", new ChristmasSealShown(5555), "f8 b3150000", "f8 b3150000"),
                row(
                        "the quests of another",
                        new QuestsInspected("Al", List.of(new QuestLogShown.Entry(101, 2, 0))),
                        "99" + text("Al") + "0100 65000000 02000000",
                        "99" + text("Al") + "0100 65000000 02000000 0000"),
                row(
                        "no quest of another",
                        new QuestsInspected("Al", List.of()),
                        "99" + text("Al") + "00 0000 0000",
                        "99" + text("Al") + "0000 0000"),
                row(
                        "the skills of another",
                        new SkillsInspected("Al", List.of(new SkillsShown.ShownSkill(3, 9, false, true, true))),
                        "97" + text("Al") + "01000000 00000000 09000000 03000000 01 01",
                        "97" + text("Al") + "01000000 00000000 09000000 03000000 ffffffff 01 01"),
                row(
                        "the hennas of another",
                        new HennasInspected(HennasShown.builder()
                                .str(1)
                                .con(2)
                                .dex(3)
                                .intel(4)
                                .wit(5)
                                .men(-6)
                                .dyes(List.of(7))
                                .build()),
                        "f0 04 01 02 fa 03 05 03000000 01000000 07000000 01000000",
                        "f0 0400 0100 0200 faff 0300 0500 0000 0000 03000000 01000000 07000000 01000000"
                                + "00000000 00000000 00000000"),
                row(
                        "the friends to write to",
                        new MailFriendsShown(
                                List.of(new FriendView(7, "Al", true, 40, 88), new FriendView(8, "Bo", false, 41, 89))),
                        "58" + " 02000000 07000000" + text("Al") + "01000000 07000000 58000000 28000000" + "08000000"
                                + text("Bo") + "00000000 00000000 59000000 29000000",
                        "58" + " 02000000 07000000" + text("Al") + "01000000 07000000 58000000 28000000" + "08000000"
                                + text("Bo") + "00000000 00000000 59000000 29000000"),
                row(
                        "the castles with a manor",
                        new ManorCastlesListed(List.of(new ManorCastlesListed.Row(1, "Gludio"))),
                        "fe 2200 01000000 01000000" + text("gludio"),
                        "fe 2200 01000000 01000000"),
                row(
                        "the starting classes",
                        new StartingClassesShown(List.of(StartingClassesShown.StartingClass.builder()
                                .race(Race.ELF)
                                .classId(18)
                                .strength(36)
                                .dexterity(35)
                                .constitution(34)
                                .intelligence(23)
                                .wit(14)
                                .mentality(26)
                                .build())),
                        "0d 01000000 01000000 12000000"
                                + "46000000240000000a00000046000000230000000a00000046000000220000000a00000046000000170000000a000000460000000e0000000a000000460000001a0000000a000000",
                        "0d 01000000 01000000 12000000"
                                + "630000002400000001000000630000002300000001000000630000002200000001000000630000001700000001000000630000000e00000001000000630000001a00000001000000"),
                row(
                        "the speed of blows and casts",
                        new AttackSpeedShown(7, 300, 333),
                        "18 07000000 02000000 12000000 2c010000 18000000 4d010000",
                        "18 07000000 00000000 00 02 12 2c010000 18 4d010000"),
                row(
                        "the ranking of an event",
                        new EventRankingShown(20090801, 1),
                        "fe bd00 b18f3201 01000000 00000000 00000000 00000000",
                        "fe c100 b18f3201 01000000 00000000 00000000 00000000"),
                row(
                        "a forged packet of High Five",
                        new PacketForged("p267", new byte[] {(byte) 0xFE, 1, 2}),
                        "fe 0102",
                        ""),
                row("a forged packet of 557", new PacketForged("p557", new byte[] {(byte) 0xFE, 1, 2}), "", "fe 0102"),
                row(
                        "the keys",
                        new KeyMappingLoaded(new byte[] {5, 6}),
                        "fe 7000 02000000 0506",
                        "fe 7100 02000000 0506"),
                row("no keys", new KeyMappingLoaded(null), "fe 7000 00000000", "fe 7100 00000000"),
                row(
                        "a room of a channel",
                        new ChannelRoomShown(RoomEvents.SHOWN),
                        "fe 9b00 07000000 09000000 02000000 03000000 01000000 05000000" + text("A"),
                        "fe 9c00 07000000 09000000 02000000 03000000 01000000 05000000" + text("A")),
                row(
                        "the rooms of the channels",
                        new ChannelRoomsListed(1, List.of(new ChannelRoomsListed.Row(RoomEvents.SHOWN, "B", 4))),
                        "fe 9c00 01000000 01000000 07000000" + text("A")
                                + "05000000 02000000 03000000 04000000 09000000" + text("B"),
                        "fe 9d00 01000000 01000000 07000000" + text("A")
                                + "05000000 02000000 03000000 04000000 09000000" + text("B")),
                row("the room of a channel closes", ChannelRoomClosed.INSTANCE, "fe 9d00", "fe 9e00"),
                row(
                        "a member of the room of a channel",
                        new ChannelRoomMemberChanged(Change.LEFT, RoomEvents.GUEST_OF_CHANNEL),
                        "fe 9e00 02000000 11000000" + text("B") + "55000000 58000000 05000000 06000000",
                        "fe 9f00 02000000 11000000" + text("B") + "55000000 58000000 05000000 06000000"),
                row(
                        "everybody in the room of a channel",
                        new ChannelRoomMembersShown(
                                ChannelRoomStanding.CHANNEL_LEADER, List.of(RoomEvents.GUEST_OF_CHANNEL)),
                        "fe 9f00 03000000 01000000 11000000" + text("B") + "55000000 58000000 05000000 06000000",
                        "fe a000 03000000 01000000 11000000" + text("B") + "55000000 58000000 05000000 06000000"),
                row(
                        "the leaders of a channel",
                        new ChannelLeadersListed(List.of("A", "B")),
                        "fe a200 02000000" + text("A") + text("B"),
                        "fe a300 02000000" + text("A") + text("B")),
                row("the window of a servitor", new SummonWindowShown(7, false), "b1 01000000", "b1 01000000 07000000"),
                row("the window of a pet", new SummonWindowShown(7, true), "b1 02000000", "b1 02000000 07000000"),
                row(
                        "the time of a servitor",
                        new ServitorTimeShown(1_200_000, 600_000),
                        "d1 804f1200 c0270900",
                        "d1 804f1200 c0270900"),
                row(
                        "a potion gives HP back",
                        HpRecoveryShown.builder()
                                .seconds(15)
                                .interval(3)
                                .power(24)
                                .build(),
                        "fe 0100 01000000 0f000000 03000000 0000000000003840",
                        "fe 0100 01000000 0f000000 03000000 0000000000003840"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("events")
    void frames_shouldBeThoseOfEachClient(String name, ViewEvent event, String p267, String p557) {
        assertThat(P267Frames.of(event)).isEqualTo(p267.replace(" ", ""));
        assertThat(P557Frames.of(event)).isEqualTo(p557.replace(" ", ""));
    }

    static Stream<Arguments> commands() {
        return Stream.of(
                Arguments.of(new NamePet("Ai"), "93 4100 6900 0000", "93 4100 6900 0000"),
                Arguments.of(
                        new TryOnItems(5, List.of(68, 69)),
                        "c7 c0130000 05000000 02000000 44000000 45000000",
                        "c7 c0130000 05000000 02000000 44000000 45000000"),
                Arguments.of(OpenBoard.INSTANCE, "5e 01000000", "5e 01000000"),
                Arguments.of(
                        new WriteOnBoard("Clan", List.of("1", "2", "3", "4", "5")),
                        "24" + text("Clan") + text("1") + text("2") + text("3") + text("4") + text("5"),
                        "24" + text("Clan") + text("1") + text("2") + text("3") + text("4") + text("5")),
                Arguments.of(
                        new SubmitPetition("Hi", 3), "89" + text("Hi") + "03000000", "89" + text("Hi") + "03000000"),
                Arguments.of(CancelPetition.INSTANCE, "8a", "8a"),
                Arguments.of(
                        new RatePetition(4, null),
                        "c9 00000000 04000000" + text(""),
                        "c9 00000000 04000000" + text("")),
                Arguments.of(ListGameMasters.INSTANCE, "8b", "8b"),
                Arguments.of(new EndMovie(15), "d0 5b00 0f000000", "d0 5800 0f000000"),
                Arguments.of(
                        new ChallengeToDuel("Al", true),
                        "d0 1b00" + text("Al") + "01000000",
                        "d0 1b00" + text("Al") + "01000000"),
                Arguments.of(
                        new AnswerDuelChallenge(DuelAnswer.ACCEPTED),
                        "d0 1c00 00000000 00000000 01000000",
                        "d0 1c00 00000000 00000000 01000000"),
                Arguments.of(
                        new AnswerDuelChallenge(DuelAnswer.DECLINED),
                        "d0 1c00 00000000 00000000 00000000",
                        "d0 1c00 00000000 00000000 00000000"),
                Arguments.of(
                        new AnswerDuelChallenge(DuelAnswer.REFUSES_ALL),
                        "d0 1c00 00000000 00000000 ffffffff",
                        "d0 1c00 00000000 00000000 ffffffff"),
                Arguments.of(SurrenderDuel.INSTANCE, "d0 4500", "d0 4200"),
                Arguments.of(new ShowSiegeAttackers(3), "ab 03000000", "ab 03000000"),
                Arguments.of(new ShowSiegeDefenders(3), "ac 03000000", "ac 03000000"),
                Arguments.of(
                        new ChangeSiegeEntry(3, SiegeEntry.ATTACK),
                        "ad 03000000 01000000 01000000",
                        "ad 03000000 01000000 01000000"),
                Arguments.of(
                        new ChangeSiegeEntry(3, SiegeEntry.DEFEND),
                        "ad 03000000 00000000 01000000",
                        "ad 03000000 00000000 01000000"),
                Arguments.of(
                        new ChangeSiegeEntry(3, SiegeEntry.WITHDRAW),
                        "ad 03000000 01000000 00000000",
                        "ad 03000000 01000000 00000000"),
                Arguments.of(
                        new DecideSiegeDefender(3, 7, true),
                        "ae 03000000 07000000 01000000",
                        "ae 03000000 07000000 01000000"),
                Arguments.of(new ChooseSiegeTime(3, NOW), "af 03000000 00000065", "af 03000000 00000065"),
                Arguments.of(ShowFortressSieges.INSTANCE, "d0 3f00", "d0 3c00"),
                Arguments.of(AskSecondaryPassword.INSTANCE, "d0 9300", "d0 a900"),
                Arguments.of(
                        new EnterSecondaryPassword("864209"), "d0 9400" + text("864209"), "d0 aa00" + text("864209")),
                Arguments.of(
                        new SetSecondaryPassword(null, "864209"),
                        "d0 9500 00" + text("864209"),
                        "d0 ab00 00" + text("864209")),
                Arguments.of(
                        new SetSecondaryPassword("864209", "975310"),
                        "d0 9500 02" + text("864209") + text("975310"),
                        "d0 ab00 02" + text("864209") + text("975310")),
                Arguments.of(LeaveObservation.INSTANCE, "c1", "c1"),
                Arguments.of(LeaveOlympiadMatch.INSTANCE, "d0 2900", "d0 2900"),
                Arguments.of(ShowOlympiadMatches.INSTANCE, "d0 2e00", "d0 2e00"),
                Arguments.of(ShowOlympiadMatches.INSTANCE, "d0 8800", "d0 8800"),
                Arguments.of(new SetHeroWords("Hi"), "d0 0500" + text("Hi"), "d0 0500" + text("Hi")),
                Arguments.of(new SetHeroWords(null), "d0 0500" + text(" "), "d0 0500" + text(" ")),
                Arguments.of(ShowTerritories.INSTANCE, "d0 5800", "d0 5500"),
                Arguments.of(
                        new ChangeTerritoryWarEntry(81, true, false),
                        "d0 5700 51000000 01000000 00000000",
                        "d0 5400 51000000 01000000 00000000"),
                Arguments.of(
                        new ChangeTerritoryWarEntry(81, false, true),
                        "d0 5700 51000000 00000000 01000000",
                        "d0 5400 51000000 00000000 01000000"),
                Arguments.of(
                        new BuySeeds(3, List.of(new BuySeeds.Line(81, 4))),
                        "c5 03000000 01000000 51000000 0400000000000000",
                        "c5 03000000 01000000 51000000 0400000000000000"),
                Arguments.of(
                        new SellCrops(List.of(new SellCrops.Line(7, 82, 3, 4))),
                        "d0 0200 01000000 07000000 52000000 03000000 0400000000000000",
                        "d0 0200 01000000 07000000 52000000 03000000 0400000000000000"),
                Arguments.of(
                        new PlanSeeds(3, List.of(new PlanSeeds.Line(81, 4, 50))),
                        "d0 0300 03000000 01000000 51000000 0400000000000000 3200000000000000",
                        "d0 0300 03000000 01000000 51000000 0400000000000000 3200000000000000"),
                Arguments.of(
                        new PlanCrops(3, List.of(new PlanCrops.Line(82, 4, 50, 2))),
                        "d0 0400 03000000 01000000 52000000 0400000000000000 3200000000000000 02",
                        "d0 0400 03000000 01000000 52000000 0400000000000000 3200000000000000 02"),
                Arguments.of(new ShowSevenSigns(ShowSevenSigns.Page.STANDINGS), "c8 01", "c8 01"),
                Arguments.of(new ShowSevenSigns(ShowSevenSigns.Page.FORECAST), "c8 04", "c8 04"),
                Arguments.of(ShowRaidPoints.INSTANCE, "d0 4000 00000000", "d0 3d00 00000000"),
                Arguments.of(ShowFishingRanking.INSTANCE, "d0 1800", "d0 1800"),
                Arguments.of(new AddMailContact("Al"), "d0 8400" + text("Al"), "d0 8400" + text("Al")),
                Arguments.of(new RemoveMailContact("Al"), "d0 8500" + text("Al"), "d0 8500" + text("Al")),
                Arguments.of(ShowMailContacts.INSTANCE, "d0 8600", "d0 8600"),
                Arguments.of(
                        new RecolorTitle(7, 2, "Hi"),
                        "d0 4f00 02000000" + text("Hi") + "07000000",
                        "d0 4c00 02000000" + text("Hi") + "07000000"),
                Arguments.of(ResetTitle.INSTANCE, "d0 5000", "d0 4d00"),
                Arguments.of(
                        new TakePremiumItem(3, 7, 100),
                        "d0 5200 03000000 07000000 6400000000000000",
                        "d0 4f00 03000000 07000000 6400000000000000"),
                Arguments.of(
                        new BidInItemAuction(7, 100),
                        "d0 3900 07000000 6400000000000000",
                        "d0 3600 07000000 6400000000000000"),
                Arguments.of(new ShowItemAuction(7), "d0 3a00 07000000", "d0 3700 07000000"),
                Arguments.of(ShowGamePoints.INSTANCE, "d0 8900", "d0 8900"),
                Arguments.of(ShowMallProducts.INSTANCE, "d0 8a00", "d0 8a00"),
                Arguments.of(new ShowMallProduct(1), "d0 8b00 01000000", "d0 8b00 01000000"),
                Arguments.of(new BuyMallProduct(1, 5), "d0 8c00 01000000 05000000", "d0 8c00 01000000 05000000"),
                Arguments.of(ShowRecentMallProducts.INSTANCE, "d0 8d00", "d0 8d00"),
                Arguments.of(
                        new ChangeBlockCheckerEntry(0, false),
                        "d0 5a00 ffffffff 00000000",
                        "d0 5700 ffffffff 00000000"),
                Arguments.of(
                        new ChangeBlockCheckerEntry(3, false),
                        "d0 5a00 02000000 01000000",
                        "d0 5700 02000000 01000000"),
                Arguments.of(
                        new ChangeBlockCheckerEntry(1, true), "d0 5a00 00000000 ffffffff", "d0 5700 00000000 ffffffff"),
                Arguments.of(
                        new VoteForBlockChecker(1, true), "d0 5c00 00000000 01000000", "d0 5900 00000000 01000000"),
                Arguments.of(
                        new VoteForBlockChecker(1, false), "d0 5c00 00000000 00000000", "d0 5900 00000000 00000000"),
                Arguments.of(
                        new InspectPlayer("Al", InspectPlayer.Subject.STATE),
                        "7e" + text("Al") + "01000000 00000000",
                        "7e" + text("Al") + "01000000 00000000"),
                Arguments.of(
                        new InspectPlayer("Al", InspectPlayer.Subject.CLAN),
                        "7e" + text("Al") + "02000000 00000000",
                        "7e" + text("Al") + "02000000 00000000"),
                Arguments.of(
                        new InspectPlayer("Al", InspectPlayer.Subject.SKILLS),
                        "7e" + text("Al") + "03000000 00000000",
                        "7e" + text("Al") + "03000000 00000000"),
                Arguments.of(
                        new InspectPlayer("Al", InspectPlayer.Subject.QUESTS),
                        "7e" + text("Al") + "04000000 00000000",
                        "7e" + text("Al") + "04000000 00000000"),
                Arguments.of(
                        new InspectPlayer("Al", InspectPlayer.Subject.INVENTORY),
                        "7e" + text("Al") + "05000000 00000000",
                        "7e" + text("Al") + "05000000 00000000"),
                Arguments.of(
                        new InspectPlayer("Al", InspectPlayer.Subject.WAREHOUSE),
                        "7e" + text("Al") + "06000000 00000000",
                        "7e" + text("Al") + "06000000 00000000"),
                Arguments.of(ResendSurroundings.INSTANCE, "6e", "6e"),
                Arguments.of(ShowMailFriends.INSTANCE, "d0 8700", "d0 8700"),
                Arguments.of(new ShowInventory(), "d0 7600", "d0 7600"),
                Arguments.of(new ListStartingClasses(), "13", "13"),
                Arguments.of(new ListManorCastles(), "d0 0100", "d0 0100"),
                Arguments.of(ShowBookmarks.INSTANCE, "d0 5100  00000000", "d0 4e00  00000000"),
                Arguments.of(
                        new SaveBookmark("Inn", 5, "I"),
                        "d0 5100  01000000" + text("Inn") + "05000000" + text("I"),
                        "d0 4e00  01000000" + text("Inn") + "05000000" + text("I")),
                Arguments.of(
                        new SaveBookmark("Inn", 5, null),
                        "d0 5100  01000000" + text("Inn") + "05000000" + text(""),
                        "d0 4e00  01000000" + text("Inn") + "05000000" + text("")),
                Arguments.of(
                        new ChangeBookmark(2, "Inn", 5, "I"),
                        "d0 5100  02000000 02000000" + text("Inn") + "05000000" + text("I"),
                        "d0 4e00  02000000 02000000" + text("Inn") + "05000000" + text("I")),
                Arguments.of(new DeleteBookmark(2), "d0 5100  03000000 02000000", "d0 4e00  03000000 02000000"),
                Arguments.of(new TeleportToBookmark(2), "d0 5100  04000000 02000000", "d0 4e00  04000000 02000000"),
                Arguments.of(
                        new ShowEventRanking(20090801, 1),
                        "d0 7b00 b18f3201 01000000 00000000",
                        "d0 7b00 b18f3201 01000000 00000000"),
                Arguments.of(
                        new ListChannelRooms(2, new RoomSearch(5, false)),
                        "d0 5d00 02000000 05000000 00000000",
                        "d0 5a00 02000000 05000000 00000000"),
                Arguments.of(
                        new OpenChannelRoom(RoomSettings.builder()
                                .title("A")
                                .maxMembers(50)
                                .minLevel(40)
                                .maxLevel(60)
                                .lootType(1)
                                .build()),
                        "d0 5e00 00000000 e8030000 28000000 3c000000 01000000" + text("A"),
                        "d0 5b00 00000000 e8030000 28000000 3c000000 01000000" + text("A")),
                Arguments.of(
                        new ChangeChannelRoom(
                                7,
                                RoomSettings.builder()
                                        .title("A")
                                        .maxMembers(20)
                                        .minLevel(40)
                                        .maxLevel(60)
                                        .lootType(1)
                                        .build()),
                        "d0 5e00 07000000 01000000 28000000 3c000000 01000000" + text("A"),
                        "d0 5b00 07000000 01000000 28000000 3c000000 01000000" + text("A")),
                Arguments.of(new EnterChannelRoom(7), "d0 5f00 07000000 00000000", "d0 5c00 07000000 00000000"),
                Arguments.of(new OustFromChannelRoom(9), "d0 6000 09000000", "d0 5d00 09000000"),
                Arguments.of(DismissChannelRoom.INSTANCE, "d0 6100", "d0 5e00"),
                Arguments.of(LeaveChannelRoom.INSTANCE, "d0 6200", "d0 5f00"),
                Arguments.of(ListChannelLeaders.INSTANCE, "d0 6400", "d0 6100"),
                Arguments.of(new PressTutorialMark(7), "87 07000000", "87 07000000"),
                Arguments.of(new ReportTutorialEvent(2), "88 02000000", "88 02000000"),
                Arguments.of(
                        new CrystallizeItem(5, 1), "2f 05000000 0100000000000000", "2f 05000000 0100000000000000"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("commands")
    void decode_shouldGiveTheCommand_fromThePacketOfEachClient(Command command, String p267, String p557) {
        assertThat(decoded(P267, p267)).isEqualTo(command);
        assertThat(decoded(P557, p557)).isEqualTo(command);
    }

    private static Object decoded(GameProtocolAdapter adapter, String packet) {
        final ByteBuf frame = Unpooled.wrappedBuffer(HexFormat.of().parseHex(packet.replace(" ", "")));
        return adapter.lookup(frame).decoder().decode(frame, null);
    }

    private static MonsterRaceShown.Runner runner(List<Integer> speeds) {
        return MonsterRaceShown.Runner.builder()
                .handle(7)
                .npcTemplateId(31003)
                .lane(181875)
                .height(1)
                .radius(2)
                .speeds(speeds)
                .build();
    }

    private static OlympiadMatchesShown.Match match(int stadium, CompetitionType type, boolean fighting) {
        return new OlympiadMatchesShown.Match(stadium, type, fighting, "Al", "Bo");
    }

    private static OlympiadInfo fighter(String name, String clan) {
        return new OlympiadInfo(name, clan, clan == null ? 0 : 5, 88, 10_000, 20, -3);
    }

    private static TerritoryWarShown territoryWar(Owner owner) {
        return TerritoryWarShown.builder()
                .territoryId(81)
                .owner(owner)
                .clans(2)
                .mercenaries(3)
                .start(Instant.ofEpochSecond(100))
                .now(Instant.ofEpochSecond(50))
                .clanRegistered(true)
                .territories(TERRITORIES)
                .build();
    }
}
