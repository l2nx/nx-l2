/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import static app.l2nx.protocol.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.EnchantSkillGroupsData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.enchant.view.SkillEnchantPriceShown;
import app.l2nx.highfive.enchant.view.SkillEnchantRoutesShown;
import app.l2nx.highfive.enchant.view.SkillEnchanted;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.EnchantSkillGroup;
import app.l2nx.highfive.mechanics.skill.holders.EnchantSkillGroup.EnchantSkillHolder;
import app.l2nx.highfive.mechanics.skill.holders.EnchantSkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExEnchantSkillInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExEnchantSkillInfoDetail;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExEnchantSkillResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.skill.SkillList;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.network.codec.PacketWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** Every end of enchanting a skill, and what the player is told, in its order. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SKILL_ENCHANT")
class SkillEnchantsTest {
    private static final int SKILL = 345;
    /** The last level before the enchants; each route goes on for {@link #STEPS}. */
    private static final int LAST = 37;

    private static final int STEPS = 3;
    private static final int ADENA = 1_000;
    private static final int SP = 50;

    private final List<String> told = new ArrayList<>();
    private final EnchantSkillGroup steps = new EnchantSkillGroup(1);
    private final ChangedSetting<SkillEnchantSettings> configured =
            ChangedSetting.of(GameSettings.SKILL_ENCHANT, "cost=1", "safe-cost=5");
    private HeldItems items;
    private MockedStatic<SkillData> skillBridge;
    private MockedStatic<EnchantSkillGroupsData> groupBridge;
    private MockedStatic<SkillList> lists;
    private Player player;
    private long sp = 10_000;

    @BeforeEach
    void setUp() {
        items = new HeldItems();
        player = WorldLoopExtension.callInPass(() -> items.player(80, 100, 1_000_000));
        final PlayerStat stat = mock(PlayerStat.class);
        when(player.getStat()).thenReturn(stat);
        when(player.getSp()).thenAnswer(_ -> sp);
        doAnswer(call -> {
                    sp -= call.<Long>getArgument(1);
                    return true;
                })
                .when(stat)
                .removeExpAndSp(anyLong(), anyLong(), anyBoolean());
        when(stat.addSp(anyLong())).thenAnswer(call -> {
            sp += call.<Long>getArgument(0);
            return true;
        });
        when(player.getCharacterId()).thenReturn(UUID.randomUUID());
        when(player.getPlayerClass()).thenReturn(PlayerClass.DUELIST);
        when(player.getLevel()).thenReturn(80);
        lists = mockStatic(SkillList.class);
        listen();

        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenAnswer(call -> skill(call.<Integer>getArgument(1)));
        skillBridge = mockStatic(SkillData.class);
        skillBridge.when(SkillData::getInstance).thenReturn(skills);
        final EnchantSkillLearn routes = new EnchantSkillLearn(SKILL, LAST);
        routes.addNewEnchantRoute(1, 1);
        routes.addNewEnchantRoute(2, 1);
        final EnchantSkillGroupsData groups = mock(EnchantSkillGroupsData.class);
        when(groups.getSkillEnchantmentBySkillId(SKILL)).thenReturn(routes);
        when(groups.getEnchantSkillGroupById(1)).thenReturn(steps);
        groupBridge = mockStatic(EnchantSkillGroupsData.class);
        groupBridge.when(EnchantSkillGroupsData::getInstance).thenReturn(groups);
        chance(100);

        WorldLoopExtension.runInPass(() -> {
            LearnedSkills.load(player, Map.of());
            Shortcuts.load(player, Map.of());
            for (int book : new int[] {
                EnchantSkillGroupsData.NORMAL_ENCHANT_BOOK,
                EnchantSkillGroupsData.SAFE_ENCHANT_BOOK,
                EnchantSkillGroupsData.CHANGE_ENCHANT_BOOK,
                EnchantSkillGroupsData.UNTRAIN_ENCHANT_BOOK
            }) {
                items.hold(player.getInventory(), items.template(book, "is_stackable", true), 5);
            }
            items.hold(player.getInventory(), items.adena(), 100_000);
        });
    }

    @AfterEach
    void release() {
        lists.close();
        groupBridge.close();
        skillBridge.close();
        items.close();
        configured.close();
    }

    private void listen() {
        doAnswer(call -> told.add(call.getArgument(0).toString())).when(player).tell(any(MessageKey.class));
        doAnswer(call -> told.add(call.<MessageShown>getArgument(0).key().name()))
                .when(player)
                .tell(any(MessageShown.class));
        doAnswer(call -> told.add(hex(new ExEnchantSkillResult(
                        call.<SkillEnchanted>getArgument(0).succeeded()))))
                .when(player)
                .tell(any(SkillEnchanted.class));
        doAnswer(call -> told.add(hex(new ExEnchantSkillInfo(call.getArgument(0)))))
                .when(player)
                .tell(any(SkillEnchantRoutesShown.class));
        doAnswer(call -> told.add(hex(new ExEnchantSkillInfoDetail(call.getArgument(0)))))
                .when(player)
                .tell(any(SkillEnchantPriceShown.class));
        lists.when(() -> SkillList.showSoon(player)).thenAnswer(_ -> told.add("skills"));
        doAnswer(_ -> told.add("cancelled")).when(player).tell(any(ActionCancelled.class));
    }

    /** As the server answers for a level that is not there: with the last plain one. */
    private static Skill skill(int level) {
        final boolean enchanted =
                (level / 100 == 1 || level / 100 == 2) && (level % 100 >= 1) && (level % 100 <= STEPS);
        final int real = enchanted ? level : Math.min(level, LAST);
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(SKILL);
        when(skill.getLevel()).thenReturn(real);
        return skill;
    }

    private void chance(int percent) {
        steps.getEnchantGroupDetails().clear();
        for (int step = 1; step <= STEPS; step++) {
            final StatSet set = new StatSet();
            set.set("level", step);
            set.set("adena", step * ADENA);
            set.set("sp", step * SP);
            set.set("chance80", percent);
            steps.addEnchantDetail(new EnchantSkillHolder(set));
        }
    }

    private void knows(int level) {
        WorldLoopExtension.runInPass(() -> LearnedSkills.learn(player, skill(level)));
    }

    private void normal(int level) {
        enchant(SkillEnchantKind.NORMAL, level);
    }

    private void safe(int level) {
        enchant(SkillEnchantKind.SAFE, level);
    }

    private void untrain(int level) {
        enchant(SkillEnchantKind.UNTRAIN, level);
    }

    private void change(int level) {
        enchant(SkillEnchantKind.ROUTE_CHANGE, level);
    }

    private void enchant(SkillEnchantKind kind, int level) {
        WorldLoopExtension.runInPass(() -> SkillEnchants.enchant(player, kind, SKILL, level));
    }

    private void askThePrice(int kind, int skill, int level) {
        WorldLoopExtension.runInPass(
                () -> SkillEnchants.showPrice(player, SkillEnchantKind.values()[kind], skill, level));
    }

    private int level() {
        return WorldLoopExtension.callInPass(
                () -> LearnedSkills.levels(player, 0).get(SKILL));
    }

    private long held(int itemId) {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    private void assertPaid(int book, int books, int adena, int spPaid) {
        assertThat(held(book)).as("books").isEqualTo(5 - books);
        assertThat(held(Inventory.ADENA_ID)).as("adena").isEqualTo(100_000 - adena);
        assertThat(sp).as("SP").isEqualTo(10_000 - spPaid);
    }

    private void assertNothingHappened(int before) {
        assertThat(told).as("an answer").isNotEmpty();
        assertThat(level()).isEqualTo(before);
        assertThat(held(Inventory.ADENA_ID)).isEqualTo(100_000);
        assertThat(sp).isEqualTo(10_000);
    }

    private static String hex(ServerPacket packet) {
        return written(out -> {
            final PacketWriter buffer = new PacketWriter(out);
            switch (packet) {
                case ExEnchantSkillResult result -> result.writeImpl(null, buffer);
                case ExEnchantSkillInfo window -> window.writeImpl(null, buffer);
                case ExEnchantSkillInfoDetail price -> price.writeImpl(null, buffer);
                default -> throw new IllegalArgumentException(packet.toString());
            }
        });
    }

    private static String ints(int... numbers) {
        final StringBuilder hex = new StringBuilder();
        for (int number : numbers) {
            hex.append(String.format("%08x", Integer.reverseBytes(number)));
        }
        return hex.toString();
    }

    private static String result(boolean enchanted) {
        return "fea700" + ints(enchanted ? 1 : 0);
    }

    private static String window(int level, int... routes) {
        return "fe2a00" + ints(SKILL, level, level % 100 == STEPS ? 0 : 1, level > 100 ? 1 : 0, routes.length)
                + ints(routes);
    }

    private static String price(int kind, int level, int spCost, int percent, int adena, int book, int books) {
        return "fe5e00" + ints(kind, SKILL, level, spCost, percent, 2, Inventory.ADENA_ID, adena, book, books);
    }

    /** The client takes the SP in the windows from the state it has then. */
    @Test
    void enchant_shouldSendTheStateAheadOfTheWindows() {
        knows(LAST);

        try (MockedStatic<Replication> replication = mockStatic(Replication.class)) {
            replication.when(() -> Replication.sendOwnState(player)).thenAnswer(_ -> told.add("state"));
            normal(101);
        }

        assertThat(told).containsSubsequence("state", window(101, 101, 201));
    }

    @Nested
    class Normal {
        @Test
        void enchant_shouldRaiseTheLevel_andTheFirstOneTakesABook() {
            knows(LAST);

            normal(101);

            assertThat(level()).isEqualTo(101);
            assertPaid(EnchantSkillGroupsData.NORMAL_ENCHANT_BOOK, 1, ADENA, SP);
            assertThat(told)
                    .containsSubsequence(
                            result(true),
                            MessageKey.SKILL_ENCHANT_WAS_SUCCESSFUL_S1_HAS_BEEN_ENCHANTED.name(),
                            "skills",
                            window(101, 101, 201),
                            price(0, 102, 2 * SP, 100, 2 * ADENA, EnchantSkillGroupsData.NORMAL_ENCHANT_BOOK, 0));
        }

        @Test
        void enchant_shouldTakeEveryEnchantAway_whenItFails() {
            chance(0);
            knows(102);

            normal(103);

            assertThat(level()).isEqualTo(LAST);
            assertPaid(EnchantSkillGroupsData.NORMAL_ENCHANT_BOOK, 0, 3 * ADENA, 3 * SP);
            assertThat(told)
                    .containsSubsequence(
                            MessageKey.SKILL_ENCHANT_FAILED_THE_SKILL_WILL_BE_INITIALIZED.name(),
                            result(false),
                            "skills",
                            window(LAST, 101, 201),
                            price(0, LAST + 1, SP, 0, ADENA, EnchantSkillGroupsData.NORMAL_ENCHANT_BOOK, 1));
        }

        @ParameterizedTest(name = "from {0} to {1}")
        @CsvSource({"37, 102", "101, 202", "101, 101", "36, 101", "103, 104", "37, 301"})
        void enchant_shouldTakeOneStepOfOneRoute_andNoneBeyondItsEnd(int before, int wanted) {
            knows(before);

            normal(wanted);
            safe(wanted);

            assertNothingHappened(before);
        }
    }

    @Nested
    class Safe {
        @Test
        void enchant_shouldCostMore_andABookEachTime() {
            knows(101);

            safe(102);

            assertThat(level()).isEqualTo(102);
            assertPaid(EnchantSkillGroupsData.SAFE_ENCHANT_BOOK, 1, 5 * 2 * ADENA, 5 * 2 * SP);
            assertThat(told)
                    .containsSubsequence(
                            result(true),
                            MessageKey.SKILL_ENCHANT_WAS_SUCCESSFUL_S1_HAS_BEEN_ENCHANTED.name(),
                            "skills",
                            window(102, 102, 202),
                            price(1, 103, 5 * 3 * SP, 100, 5 * 3 * ADENA, EnchantSkillGroupsData.SAFE_ENCHANT_BOOK, 1));
        }

        @Test
        void enchant_shouldLeaveTheLevel_whenItFails() {
            chance(0);
            knows(101);

            safe(102);

            assertThat(level()).isEqualTo(101);
            assertPaid(EnchantSkillGroupsData.SAFE_ENCHANT_BOOK, 1, 5 * 2 * ADENA, 5 * 2 * SP);
            assertThat(told)
                    .containsSubsequence(
                            MessageKey.SKILL_ENCHANT_FAILED_CURRENT_LEVEL_OF_ENCHANT_SKILL_S1_WILL_REMAIN_UNCHANGED
                                    .name(),
                            result(false),
                            "skills",
                            window(101, 101, 201));
        }
    }

    @Nested
    class Untrain {
        @Test
        void untrain_shouldTakeOneStepBack_andGiveMostOfItsSpBack() {
            knows(102);

            untrain(101);

            assertThat(level()).isEqualTo(101);
            assertPaid(EnchantSkillGroupsData.UNTRAIN_ENCHANT_BOOK, 1, 2 * ADENA, -80);
            assertThat(told)
                    .containsSubsequence(
                            result(true),
                            MessageKey
                                    .UNTRAIN_OF_ENCHANT_SKILL_WAS_SUCCESSFUL_CURRENT_LEVEL_OF_ENCHANT_SKILL_S1_HAS_BEEN_DECREASED_BY_1
                                    .name(),
                            "skills",
                            window(101, 101, 201),
                            price(2, 100, 40, 100, ADENA, EnchantSkillGroupsData.UNTRAIN_ENCHANT_BOOK, 1));
        }

        @ParameterizedTest(name = "asked for {0}")
        @ValueSource(ints = {100, LAST})
        void untrain_shouldEndAtThePlainSkill(int wanted) {
            knows(101);

            untrain(wanted);

            assertThat(level()).isEqualTo(LAST);
            assertThat(told)
                    .contains(MessageKey
                            .UNTRAIN_OF_ENCHANT_SKILL_WAS_SUCCESSFUL_CURRENT_LEVEL_OF_ENCHANT_SKILL_S1_BECAME_0_AND_ENCHANT_SKILL_WILL_BE_INITIALIZED
                            .name());
        }
    }

    @Nested
    class ChangeOfRoute {
        @Test
        void change_shouldKeepTheStep_orLoseSomeOfIt() {
            knows(102);

            change(202);

            assertThat(level()).isIn(202, 201);
            assertPaid(EnchantSkillGroupsData.CHANGE_ENCHANT_BOOK, 1, 2 * ADENA, 2 * SP);
            assertThat(told)
                    .containsSubsequence(
                            result(true),
                            (level() == 202
                                            ? MessageKey
                                                    .ENCHANT_SKILL_ROUTE_CHANGE_WAS_SUCCESSFUL_LV_OF_ENCHANT_SKILL_S1_WILL_REMAIN
                                            : MessageKey
                                                    .ENCHANT_SKILL_ROUTE_CHANGE_WAS_SUCCESSFUL_LV_OF_ENCHANT_SKILL_S1_HAS_BEEN_DECREASED_BY_S2)
                                    .name(),
                            "skills",
                            window(level(), level(), level() - 100));
        }

        @ParameterizedTest(name = "from {0} to {1}")
        @CsvSource({"37, 201", "102, 201", "102, 302"})
        void change_shouldNeedAnEnchant_andTheSameStep(int before, int wanted) {
            knows(before);

            change(wanted);

            assertNothingHappened(before);
        }
    }

    /** The server answers for a level that is not there with the last plain one: the player would pay and lose all. */
    @Nested
    class NoSuchStep {
        @Test
        void price_shouldNotBeShown_afterTheLastStep() {
            knows(102);

            normal(103);

            assertThat(told).contains(window(103, 103, 203)).noneMatch(line -> line.startsWith("fe5e00"));
        }

        @ParameterizedTest(name = "skill {0}, kind {1}, level {2}")
        @CsvSource({"345, 0, 104", "345, 1, 104", "345, 2, 9901", "345, 3, 303", "346, 0, 6"})
        void price_shouldNotBeAnswered_withAnythingElse(int skill, int kind, int level) {
            knows(103);
            WorldLoopExtension.runInPass(() -> {
                final Skill plain = mock(Skill.class);
                when(plain.getId()).thenReturn(346);
                when(plain.getLevel()).thenReturn(5);
                LearnedSkills.learn(player, plain);
            });

            askThePrice(kind, skill, level);

            assertThat(told).containsExactly("cancelled");
        }
    }

    /** The same for each of the four. */
    @Nested
    class Refusals {
        private void each(int before, Runnable refused) {
            knows(before);
            refused.run();
            assertNothingHappened(before);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"class", "level", "state"})
        void enchant_shouldNeedTheThirdClass_theLevelAndAQuietMoment(String missing) {
            final MessageKey reason = switch (missing) {
                case "class" -> {
                    when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
                    yield MessageKey
                            .YOU_CANNOT_USE_THE_SKILL_ENHANCING_FUNCTION_IN_THIS_CLASS_YOU_CAN_USE_CORRESPONDING_FUNCTION_WHEN_COMPLETING_THE_THIRD_CLASS_CHANGE;
                }
                case "level" -> {
                    when(player.getLevel()).thenReturn(75);
                    yield MessageKey
                            .YOU_CANNOT_USE_THE_SKILL_ENHANCING_FUNCTION_ON_THIS_LEVEL_YOU_CAN_USE_THE_CORRESPONDING_FUNCTION_ON_LEVELS_HIGHER_THAN_76LV;
                }
                default -> {
                    final Transform stance = mock(Transform.class);
                    when(stance.isStance()).thenReturn(true);
                    WorldLoopExtension.runInPass(() -> Shapes.set(player, stance));
                    yield MessageKey
                            .YOU_CANNOT_USE_THE_SKILL_ENHANCING_FUNCTION_IN_THIS_CLASS_YOU_CAN_USE_THE_SKILL_ENHANCING_FUNCTION_UNDER_OFF_BATTLE_STATUS_AND_CANNOT_USE_THE_FUNCTION_WHILE_TRANSFORMING_BATTLING_AND_ON_BOARD;
                }
            };

            each(102, () -> normal(103));
            each(102, () -> safe(103));
            each(102, () -> untrain(101));
            each(102, () -> change(202));

            assertThat(told).containsExactly(reason.name(), reason.name(), reason.name(), reason.name());
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"exchange", "store", "buffs"})
        void enchant_shouldWaitForTheEndOfADeal(String deal) {
            try (MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
                    MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
                    MockedStatic<BuffSales> buffs = mockStatic(BuffSales.class)) {
                exchanges.when(() -> Exchanges.isOpen(player)).thenReturn(deal.equals("exchange"));
                stores.when(() -> PrivateStores.isOpen(player)).thenReturn(deal.equals("store"));
                buffs.when(() -> BuffSales.isOpen(player)).thenReturn(deal.equals("buffs"));

                each(102, () -> normal(103));
                each(102, () -> safe(103));
                each(102, () -> untrain(101));
                each(102, () -> change(202));
            }

            assertThat(told).hasSize(4);
        }

        @Test
        void enchant_shouldNeedTheAdena() {
            WorldLoopExtension.runInPass(() ->
                    player.getInventory().getItemByItemId(Inventory.ADENA_ID).setCount(ADENA));
            knows(102);

            normal(103);
            safe(103);
            untrain(101);
            change(202);

            assertThat(level()).isEqualTo(102);
            assertThat(held(Inventory.ADENA_ID)).isEqualTo(ADENA);
            assertThat(sp).isEqualTo(10_000);
            assertThat(held(EnchantSkillGroupsData.SAFE_ENCHANT_BOOK)).isEqualTo(5);
            assertThat(told).hasSize(4);
        }

        @Test
        void enchant_shouldNeedTheSp() {
            sp = 10;
            knows(102);

            normal(103);
            safe(103);
            change(202);

            assertThat(level()).isEqualTo(102);
            assertThat(held(Inventory.ADENA_ID)).isEqualTo(100_000);
            assertThat(told)
                    .containsExactly(
                            MessageKey.YOU_DO_NOT_HAVE_ENOUGH_SP_TO_ENCHANT_THAT_SKILL.name(),
                            MessageKey.YOU_DO_NOT_HAVE_ENOUGH_SP_TO_ENCHANT_THAT_SKILL.name(),
                            MessageKey.YOU_DO_NOT_HAVE_ENOUGH_SP_TO_ENCHANT_THAT_SKILL.name());
        }
    }

    @Nested
    class Windows {
        @Test
        void show_shouldListTheRoutes_ofTheLevelThePlayerHas() {
            knows(LAST);

            WorldLoopExtension.runInPass(() -> SkillEnchants.show(player, SKILL, LAST));
            WorldLoopExtension.runInPass(() -> SkillEnchants.show(player, SKILL, LAST - 1));

            assertThat(told).containsExactly(window(LAST, 101, 201), "cancelled");
        }

        @ParameterizedTest(name = "kind {0}, level {1}")
        @CsvSource({
            "0, 103, 150, 3000, 6622, 0",
            "1, 103, 750, 15000, 9627, 1",
            "2, 101, 40, 1000, 9625, 1",
            "3, 202, 100, 2000, 9626, 1"
        })
        void price_shouldBeThatOfTheStep(int kind, int level, int spCost, int adena, int book, int books) {
            knows(102);

            askThePrice(kind, SKILL, level);

            assertThat(told).containsExactly(price(kind, level, spCost, 100, adena, book, books));
        }
    }
}
