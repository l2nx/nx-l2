/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clan.CrestUploads;
import app.l2nx.highfive.config.ReloadableSettingBeans;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.movement.Turns;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.highfive.network.protocol.OpcodeTable.Route;
import app.l2nx.highfive.network.protocol.OpcodeTable.RouteKind;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Mappers;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Mappers;
import app.l2nx.highfive.network.protocol.text.ServerTexts;
import app.l2nx.highfive.pet.PetBags;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.util.FloodProtectors;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/**
 * The network lets a hundred packets a second of one client through. So every command of both protocols is decided on: it has
 * a price in the table of its protocol, its handler asks {@link FloodProtectors}, or it is cheap for one of the reasons
 * here. A new command without a decision fails.
 */
@AnalyzeClasses(
        packages = {"app.l2nx.highfive", "app.l2nx.engine"},
        importOptions = ImportOption.DoNotIncludeTests.class)
class CommandCostArchitectureTest {
    private enum Reason {
        /** Changes the memory of its own player, and tells at most that one. */
        OWN_STATE,
        /** Answers its own client from memory, with something of a limited size. */
        OWN_ANSWER,
        /** Answers a question that is open once; without one nothing happens. */
        ONE_ANSWER,
        /** The game allows it seldom: a cast or a rest, something used up, a state it can leave only once. */
        BOUND_BY_THE_GAME,
        /** What others see of a series goes out once per interval. */
        GATHERED,
        /** Once a session, or once a state. */
        ONCE,
        /** Game masters only. */
        STAFF
    }

    private static final Map<Reason, Set<String>> CHEAP = Map.ofEntries(
            Map.entry(
                    Reason.OWN_STATE,
                    Set.of(
                            "AddMailContact",
                            "RemoveMailContact",
                            "CancelEnchant",
                            "ChangeBookmark",
                            "DeleteBookmark",
                            "PlaceShortcut",
                            "PutEnchantItem",
                            "PutEnchantScroll",
                            "PutEnchantSupport",
                            "SaveBookmark",
                            "SetHeroWords",
                            "SetWorkshopTitle",
                            "StopSeekingParty",
                            "TakeEnchantSupportOut")),
            Map.entry(
                    Reason.OWN_ANSWER,
                    Set.of(
                            "ApplyAugmentation",
                            "AskSecondaryPassword",
                            "AskClanName",
                            "AskCrest",
                            "CheckCharacterName",
                            "ListChannelLeaders",
                            "ListChannelRooms",
                            "ListCursedWeapons",
                            "ListManorCastles",
                            "ListStartingClasses",
                            "LocateCursedWeapons",
                            "OpenMap",
                            "PlaceGemstones",
                            "PlaceItemForRemoval",
                            "PlaceItemToAugment",
                            "PlaceLifeStone",
                            "PreviewHenna",
                            "PressTutorialMark",
                            "PreviewHennaErasure",
                            "ReportTutorialEvent",
                            "ShowBookmarks",
                            "ShowCastles",
                            "ShowClanHalls",
                            "ShowCooldowns",
                            "ShowCraft",
                            "ShowDrawnHennas",
                            "ShowEventRanking",
                            "ShowFishingRanking",
                            "ShowFortressMap",
                            "ShowFortresses",
                            "ShowGamePoints",
                            "ShowLinkedItem",
                            "ShowMallProduct",
                            "ShowMailContacts",
                            "ShowMember",
                            "ShowMemberRank",
                            "ShowPartyOfChannel",
                            "ShowRanks",
                            "ShowReentryLocks",
                            "ShowFortressSieges",
                            "ShowSeeds",
                            "ShowSkillEnchantPrice",
                            "ShowSkillEnchants",
                            "ShowTerritories",
                            "ShowWorkshopCraft")),
            Map.entry(
                    Reason.ONE_ANSWER,
                    Set.of(
                            "AnswerDuelChallenge",
                            "EndMovie",
                            "AnswerAllianceInvitation",
                            "AnswerClanInvitation",
                            "AnswerCommandChannelInvitation",
                            "AnswerCoupleGesture",
                            "AnswerFriendInvitation",
                            "AnswerPartyDistribution",
                            "AnswerPartyInvitation",
                            "AnswerPartyRoomInvitation",
                            "AnswerQuestion",
                            "VoteForBlockChecker")),
            Map.entry(
                    Reason.BOUND_BY_THE_GAME,
                    Set.of(
                            "SurrenderDuel",
                            "AnnouncePartyRoom",
                            "CancelPetition",
                            "SubmitPetition",
                            "DismissPartyFromChannel",
                            "DismissPartyMember",
                            "DismissChannelRoom",
                            "DismissPartyRoom",
                            "DispelAbnormal",
                            "DissolveAlliance",
                            "EnchantAttribute",
                            "EnchantItem",
                            "LeaveAlliance",
                            "LeaveChannelRoom",
                            "LeaveClan",
                            "LeaveObservation",
                            "LeaveOlympiadMatch",
                            "LeaveParty",
                            "LeavePartyRoom",
                            "Recommend",
                            "RecolorTitle",
                            "ReturnToRestartPoint",
                            "SwitchAutoShots",
                            "TeleportToBookmark",
                            "UseSkill")),
            Map.entry(
                    Reason.GATHERED,
                    Set.of(
                            "ClearTarget",
                            "CompleteTeleport",
                            "MoveBlocked",
                            "SendPetToPickUp",
                            "ShowSkills",
                            "TakeOffItem")),
            Map.entry(Reason.ONCE, Set.of("Authenticate", "EnterWorld", "Logout", "RatePetition", "Restart")),
            Map.entry(Reason.STAFF, Set.of("InspectPlayer", "StopSnooping", "UseAdminCommand")));

    /** The commands of the routes that decode one of several. */
    private static final Set<String> OF_SHARED_ROUTES = Set.of(
            "ChangeBookmark",
            "ChangeChannelRoom",
            "ChangePartyRoom",
            "DeleteBookmark",
            "EnterAnyPartyRoom",
            "EnterPartyRoom",
            "OpenChannelRoom",
            "OpenPartyRoom",
            "OrderSummon",
            "SaveBookmark",
            "ShowBookmarks",
            "TeleportToBookmark",
            "UseAction");

    /** Where the limit of a command stands when its handler does not ask itself. */
    private static final Map<Class<?>, Set<String>> LIMITED_IN = Map.of(
            PlayerRequests.class,
            Set.of(
                    "ChallengeToDuel",
                    "InviteFriend",
                    "InviteToAlliance",
                    "InviteToClan",
                    "InviteToCommandChannel",
                    "InviteToParty",
                    "InviteToPartyRoom"),
            Turns.class,
            Set.of("StartTurn", "EndTurn"),
            CrestUploads.class,
            Set.of("UploadCrest"),
            PetBags.class,
            Set.of("GiveToPet", "TakeFromPet"));

    @ArchTest
    static void everyCommand_shouldHaveAPriceALimitOrAReasonToBeCheap(JavaClasses classes) {
        final Set<String> decided = new TreeSet<>(priced());
        decided.addAll(limited(classes));
        final Set<String> cheap =
                CHEAP.values().stream().flatMap(Set::stream).collect(Collectors.toCollection(TreeSet::new));

        final Set<String> undecided = new TreeSet<>(commands());
        undecided.removeAll(decided);
        undecided.removeAll(cheap);
        assertThat(undecided).as("neither a price, nor a limit, nor a reason").isEmpty();

        final Set<String> gone = new TreeSet<>(cheap);
        gone.removeAll(commands());
        assertThat(gone).as("called cheap, but no protocol has them").isEmpty();
        cheap.retainAll(decided);
        assertThat(cheap).as("called cheap, but they have a price or a limit").isEmpty();
    }

    @ArchTest
    static void everyPlaceOfALimit_shouldAskForIt(JavaClasses classes) {
        LIMITED_IN
                .keySet()
                .forEach(place -> assertThat(asksForALimit(classes.get(place)))
                        .as("%s has the limit of %s", place.getSimpleName(), LIMITED_IN.get(place))
                        .isTrue());
    }

    private static Set<String> commands() {
        return Stream.concat(
                        adapters().stream()
                                .flatMap(adapter -> adapter.inboundRoutes().stream())
                                .filter(route -> route.kind() == RouteKind.COMMAND)
                                .map(route -> route.command().getSimpleName())
                                .filter(name -> !name.equals("Command")),
                        OF_SHARED_ROUTES.stream())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /** In every protocol that has the command. */
    private static Set<String> priced() {
        final Set<String> priced = new TreeSet<>();
        final Set<String> free = new TreeSet<>();
        for (GameProtocolAdapter adapter : adapters()) {
            for (Route route : adapter.inboundRoutes()) {
                if (route.kind() == RouteKind.COMMAND) {
                    (costOf(adapter, route) > 0 ? priced : free)
                            .add(route.command().getSimpleName());
                }
            }
        }
        priced.removeAll(free);
        return priced;
    }

    private static int costOf(GameProtocolAdapter adapter, Route route) {
        final ByteBuf frame = Unpooled.buffer().writeByte(route.opcode());
        if (route.exOpcode() != Route.NO_EX_OPCODE) {
            frame.writeShortLE(route.exOpcode());
        }
        try {
            return adapter.lookup(frame).extraCost();
        } finally {
            frame.release();
        }
    }

    private static Set<String> limited(JavaClasses classes) {
        return Stream.concat(
                        LIMITED_IN.values().stream().flatMap(Set::stream),
                        classes.stream()
                                .filter(type -> type.getSimpleName().endsWith("Handler"))
                                .filter(CommandCostArchitectureTest::asksForALimit)
                                .map(type -> type.getSimpleName()
                                        .substring(0, type.getSimpleName().length() - "Handler".length())))
                .collect(Collectors.toSet());
    }

    private static boolean asksForALimit(JavaClass type) {
        return type.getMethodCallsFromSelf().stream()
                .anyMatch(call -> call.getTargetOwner().isEquivalentTo(FloodProtectors.class));
    }

    private static List<GameProtocolAdapter> adapters() {
        return Adapters.BOTH;
    }

    private static final class Adapters {
        private static final List<GameProtocolAdapter> BOTH =
                List.of(new P267Adapter(new P267Mappers(List.of())), p557());

        private static P557Adapter p557() {
            try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
                context.register(
                        ExperienceData.class,
                        ItemData.class,
                        SkillData.class,
                        P557Adapter.class,
                        ReloadableSettingBeans.class);
                context.registerBean(ServerTexts.class, () -> new ServerTexts(null, null, null, null));
                context.scan(P557Mappers.class.getPackageName());
                context.refresh();
                return context.getBean(P557Adapter.class);
            }
        }
    }
}
