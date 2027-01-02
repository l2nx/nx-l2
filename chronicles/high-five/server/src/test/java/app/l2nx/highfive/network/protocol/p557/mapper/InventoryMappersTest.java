/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.item.Augmentation;
import app.l2nx.engine.core.item.Elements;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.autoshot.view.AutoShotsSwitched;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.inventory.view.GroupReuseShown;
import app.l2nx.highfive.inventory.view.LinkedItemShown;
import app.l2nx.highfive.item.view.InventoryChanged;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.item.view.InventoryChanged.Kind;
import app.l2nx.highfive.item.view.InventoryInspected;
import app.l2nx.highfive.item.view.InventoryShown;
import app.l2nx.highfive.item.view.InventoryTotals;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SExUserInfoInvenweight;
import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate;
import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate.ChangeType;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import app.l2nx.protocol.game.p557.wire.AutoShotKind;
import app.l2nx.protocol.game.p557.wire.SExAdenaInvenCount;
import app.l2nx.protocol.game.p557.wire.SExAutoSoulshot;
import app.l2nx.protocol.game.p557.wire.SExQuestItemList;
import app.l2nx.protocol.game.p557.wire.SExRpItemLink;
import app.l2nx.protocol.game.p557.wire.SExUseSharedGroupItem;
import app.l2nx.protocol.game.p557.wire.SGmViewItemlist;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
class InventoryMappersTest {
    private static final int PLAYER = 0x10000002;
    private static final int SWORD_ID = 20_000_070;
    private static final int SEAL_ID = 20_000_071;
    private static final InventoryTotals TOTALS = InventoryTotals.builder()
            .load(300)
            .maxLoad(9_000)
            .usedSlots(2)
            .adena(70)
            .build();
    private static final Object ADENA = new SExAdenaInvenCount(70, 2);
    private static final Object WEIGHT = SExUserInfoInvenweight.builder()
            .objectId(PLAYER)
            .currentWeight(300)
            .maxWeight(9_000)
            .build();

    private final Map<Integer, ItemTemplate> templates = Map.of(
            SWORD_ID, new Weapon(new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword", "bodypart", "rhand"))),
            SEAL_ID, new EtcItem(new StatSet(Map.of("item_id", SEAL_ID, "name", "Seal", "is_questitem", true))));
    private final ItemData items = mock(ItemData.class);

    @BeforeEach
    void setUp() {
        when(items.getTemplate(anyInt())).thenAnswer(call -> templates.get(call.<Integer>getArgument(0)));
    }

    @Test
    void changed_shouldTellTheItem_andThenWhatTheInventoryAddsUpTo() {
        final ItemView sword = sword().toBuilder()
                .enchantLevel(7)
                .manaLeft(30)
                .expiresAt(Instant.ofEpochMilli(ClockBridge.wallMillis()).plusSeconds(90))
                .augmentation(new Augmentation(11, 12))
                .elements(Elements.builder().fire(5).dark(6).build())
                .build();

        assertThat(packets(changed(Kind.MODIFIED, sword)))
                .isEqualTo(List.of(
                        update(
                                ChangeType.MODIFIED,
                                inTheBag(4).toBuilder()
                                        .enchantLevel(7)
                                        .mana(30)
                                        .timeSec(90)
                                        .augmentation(new Item.Augmentation(11, 12, 0))
                                        .attribute(new Item.Attribute(-2, 0, List.of(5, 0, 0, 0, 0, 6)))
                                        .build()),
                        ADENA,
                        WEIGHT));
    }

    @Test
    void changed_shouldNotTellANegativeTime_whenTheItemIsAboutToExpire() {
        final Instant justNow = Instant.ofEpochMilli(ClockBridge.wallMillis()).minusMillis(400);

        final List<?> packets = packets(
                changed(Kind.MODIFIED, sword().toBuilder().expiresAt(justNow).build()));

        assertThat(packets.getFirst())
                .isEqualTo(update(
                        ChangeType.MODIFIED, inTheBag(4).toBuilder().timeSec(0).build()));
    }

    @Test
    void changed_shouldShowAWornItemOutsideTheWindow() {
        final List<?> packets =
                packets(changed(Kind.ADDED, sword().toBuilder().worn(true).build()));

        assertThat(packets.getFirst())
                .isEqualTo(update(
                        ChangeType.ADDED, inTheBag(0xFF).toBuilder().equipped(1).build()));
    }

    @Test
    void changed_shouldTakeAWornItemOffBeforeItIsGone() {
        assertThat(packets(changed(Kind.REMOVED, sword().toBuilder().worn(true).build())))
                .isEqualTo(List.of(
                        update(ChangeType.MODIFIED, inTheBag(0)),
                        update(ChangeType.REMOVED, inTheBag(0)),
                        ADENA,
                        WEIGHT));
    }

    @Test
    void inspectedBag_shouldBeAHeaderAndAPage() {
        assertThat(packets(new InventoryInspected("Al", 80, List.of(sword()))))
                .isEqualTo(List.of(
                        new SGmViewItemlist.Header("Al", 80, 1),
                        new SGmViewItemlist.Page(new SItemlist.Page(1, List.of(inTheBag(4))))));
    }

    @Test
    void linkedItem_shouldBeTheItemOfTheBag() {
        assertThat(Rows.packet(new InventoryMappers(items, new P557Items(items)).rows(), new LinkedItemShown(sword())))
                .isEqualTo(new SExRpItemLink(inTheBag(4)));
    }

    @Test
    void groupReuse_shouldCountInSeconds() {
        final GroupReuseShown event = new GroupReuseShown(1539, 8, Duration.ofMillis(9_900), Duration.ofSeconds(15));

        assertThat(Rows.packet(new InventoryMappers(items, new P557Items(items)).rows(), event))
                .isEqualTo(new SExUseSharedGroupItem(1539, 8, 9, 15));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "SOULSHOT, SOULSHOT",
        "SPIRITSHOT, SPIRITSHOT",
        "SUMMON_SOULSHOT, SUMMON_SOULSHOT",
        "SUMMON_SPIRITSHOT, SUMMON_SPIRITSHOT"
    })
    void autoShots_shouldNameTheKindOfTheShot(ActionType action, AutoShotKind expected) {
        final EtcItem shot = mock(EtcItem.class);
        when(shot.getDefaultAction()).thenReturn(action);
        when(items.getTemplate(1835)).thenReturn(shot);

        assertThat(Rows.packet(
                        new InventoryMappers(items, new P557Items(items)).rows(), new AutoShotsSwitched(1835, true)))
                .isEqualTo(new SExAutoSoulshot(1835, true, expected));
    }

    @Test
    void shown_shouldPutQuestItemsIntoTheirOwnList() {
        final ItemView seal = sword().toBuilder().itemTemplateId(SEAL_ID).build();

        final List<?> packets = packets(new InventoryShown(PLAYER, List.of(seal, sword()), TOTALS, true, null));

        assertThat(packets).hasSize(6);
        assertThat(packets.get(0)).isEqualTo(new SItemlist.Header(true, null, List.of(), 1));
        assertThat(packets.get(1)).isEqualTo(new SItemlist.Page(1, List.of(inTheBag(4))));
        assertThat(packets.get(2)).isEqualTo(new SExQuestItemList.Header(1));
        final Item shownSeal =
                ((SExQuestItemList.Page) packets.get(3)).page().items().getFirst();
        assertThat(shownSeal.itemId()).isEqualTo(SEAL_ID);
        assertThat(shownSeal.slot()).isEqualTo(0xFF);
        assertThat(packets.get(4)).isEqualTo(ADENA);
        assertThat(packets.get(5)).isEqualTo(WEIGHT);
    }

    @Test
    void shown_shouldTellWhichItemsMayBeUsed() {
        final InventoryShown.Block onlyTheSword = new InventoryShown.Block(true, List.of(SWORD_ID));

        final List<?> packets = packets(new InventoryShown(PLAYER, List.of(), TOTALS, false, onlyTheSword));

        assertThat(packets.getFirst()).isEqualTo(new SItemlist.Header(false, 1, List.of(SWORD_ID), 0));
    }

    private List<?> packets(ViewEvent event) {
        return (List<?>) Rows.packet(new InventoryMappers(items, new P557Items(items)).rows(), event);
    }

    private static InventoryChanged changed(Kind kind, ItemView item) {
        return new InventoryChanged(PLAYER, List.of(new Change(kind, item)), TOTALS);
    }

    private static ItemView sword() {
        return ItemView.builder()
                .handle(0x10000001)
                .itemTemplateId(SWORD_ID)
                .slot(4)
                .count(1)
                .enchantOptions(List.of())
                .build();
    }

    private static SInventoryUpdate update(ChangeType type, Item item) {
        return new SInventoryUpdate(0, 1, List.of(new SInventoryUpdate.Change(type, item)));
    }

    private Item inTheBag(int slot) {
        final ItemTemplate template = templates.get(SWORD_ID);
        return Item.builder()
                .objectId(0x10000001)
                .itemId(SWORD_ID)
                .slot(slot)
                .count(1)
                .type2(template.getType2())
                .bodyPart(template.getBodyPart().getMask())
                .reserved(1)
                .mana(-1)
                .timeSec(-9_999)
                .available(true)
                .build();
    }
}
