/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the NPCs and the handlers of their links send. A new packet named anywhere else is refused by {@link
 * LegacyRouteRules}.
 *
 * <p>A window an NPC opens is answered by packets that name no NPC. Each such window either has a service, which the server
 * remembers and the answer asks for ({@link NpcServices}), or is listed here with what guards it instead.
 */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class NpcServiceArchitectureTest {
    private static final String PACKETS = "app.l2nx.highfive.network.protocol.p267.serverpackets";

    private static final Map<String, Set<NpcService>> SERVICES = Map.ofEntries(
            Map.entry(
                    "AcquireSkillList",
                    Set.of(
                            NpcService.CLASS_SKILLS,
                            NpcService.FISHING_SKILLS,
                            NpcService.COLLECT_SKILLS,
                            NpcService.TRANSFER_SKILLS,
                            NpcService.TRANSFORM_SKILLS,
                            NpcService.SUBCLASS_SKILLS,
                            NpcService.CLAN_SKILLS,
                            NpcService.SUBUNIT_SKILLS)),
            Map.entry("ShopPreviewList", Set.of(NpcService.EQUIPMENT_PREVIEW)),
            Map.entry("HennaEquipList", Set.of(NpcService.HENNA_DRAW)),
            Map.entry("HennaRemoveList", Set.of(NpcService.HENNA_ERASE)),
            Map.entry("ExShowVariationMakeWindow", Set.of(NpcService.AUGMENT)),
            Map.entry("ExShowVariationCancelWindow", Set.of(NpcService.AUGMENT_CANCEL)),
            Map.entry("ExShowBaseAttributeCancelWindow", Set.of(NpcService.ATTRIBUTE_RELEASE)),
            Map.entry("PackageToList", Set.of(NpcService.FREIGHT_SEND)),
            Map.entry("ExItemAuctionInfoPacket", Set.of(NpcService.ITEM_AUCTION)),
            Map.entry("ExGetPremiumItemList", Set.of(NpcService.PREMIUM_ITEMS)),
            Map.entry("BuyList", Set.of(NpcService.SHOP)),
            Map.entry("ExBuySellList", Set.of(NpcService.SHOP)));

    /** Their answers check the NPC by themselves; the set only gets smaller. */
    private static final Set<String> NOT_YET_SERVICES =
            Set.of("SortedWareHouseWithdrawalList", "WareHouseDepositList", "WareHouseWithdrawalList");

    /** They only show something, or what answers them belongs to no NPC. */
    private static final Set<String> NO_SERVICES = Set.of(
            "AbstractMessagePacket",
            "AbstractNpcInfo",
            "ActionFailed",
            "AgitDecoInfo",
            "ExChangeNpcState",
            "ExCubeGameChangePoints",
            "ExCubeGameExtendedChangePoints",
            "ExHeroList",
            "ExOlympiadMatchList",
            "ExPVPMatchCCRetire",
            "ExPrivateStoreSetWholeMsg",
            "ExShowQuestInfo",
            "FakePlayerInfo",
            "InventoryUpdate",
            "MagicSkillLaunched",
            "MagicSkillUse",
            "NpcInfo",
            "PrivateStoreMsgBuy",
            "PrivateStoreMsgSell",
            "RecipeShopMsg",
            "ServerObjectInfo",
            "ServerPacket",
            "SetupGauge",
            "SocialAction",
            "StatusUpdate",
            "StopMove",
            "SystemMessage",
            "TrapInfo");

    @ArchTest
    static void everyPacketAnNpcSends_shouldBeListed(JavaClasses classes) {
        final Set<String> sent = npcSide(classes)
                .flatMap(type -> type.getDirectDependenciesFromSelf().stream())
                .map(dependency -> dependency.getTargetClass())
                .filter(target -> target.getPackageName().equals(PACKETS))
                .map(target -> target.getSimpleName())
                .collect(Collectors.toCollection(TreeSet::new));

        final Set<String> listed = new TreeSet<>(SERVICES.keySet());
        listed.addAll(NOT_YET_SERVICES);
        listed.addAll(NO_SERVICES);
        assertThat(sent)
                .as("a new window of an NPC needs an NpcService; list it with its service")
                .isSubsetOf(listed);
    }

    @ArchTest
    static void everyWindowOfAService_shouldBeOpenedAsThatService(JavaClasses classes) {
        SERVICES.forEach((window, services) -> assertThat(npcSide(classes)
                        .filter(type -> type.getDirectDependenciesFromSelf().stream()
                                .anyMatch(dependency ->
                                        dependency.getTargetClass().getName().equals(PACKETS + "." + window))))
                .as("the classes that open %s", window)
                .isNotEmpty()
                .allMatch(
                        type -> services.stream().anyMatch(service -> names(type, service)) && calls(type, "open"),
                        "open " + services));
    }

    @ArchTest
    static void everyService_shouldBeOpenedByAnNpcAndAskedForByAPacket(JavaClasses classes) {
        for (NpcService service : NpcService.values()) {
            assertThat(classes.stream().filter(type -> names(type, service) && calls(type, "open")))
                    .as("the NPCs that open %s", service)
                    .isNotEmpty();
            assertThat(classes.stream().filter(type -> names(type, service) && calls(type, "admits")))
                    .as("the packets that ask for %s", service)
                    .isNotEmpty();
        }
    }

    // By name: the scripts are only on the runtime classpath of this module.
    private static Stream<JavaClass> npcSide(JavaClasses classes) {
        return classes.stream()
                .filter(type -> type.getPackageName().startsWith("app.l2nx.highfive.scripts.handlers.bypass.npc")
                        || type.getPackageName().startsWith("app.l2nx.highfive.scripts.ai.others.SymbolMaker")
                        || type.isAssignableTo(Npc.class));
    }

    private static boolean names(JavaClass type, NpcService service) {
        return type.getFieldAccessesFromSelf().stream()
                .anyMatch(access -> access.getTargetOwner().isEquivalentTo(NpcService.class)
                        && access.getTarget().getName().equals(service.name()));
    }

    private static boolean calls(JavaClass type, String method) {
        return type.getMethodCallsFromSelf().stream()
                .anyMatch(call -> call.getTargetOwner().isEquivalentTo(NpcServices.class)
                        && call.getTarget().getName().equals(method));
    }
}
