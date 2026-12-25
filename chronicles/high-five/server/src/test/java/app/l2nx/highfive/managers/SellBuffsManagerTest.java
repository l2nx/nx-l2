/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.BuffSaleSettings;
import app.l2nx.highfive.trade.BuffSales;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SellBuffsManagerTest {
    private static final int SELLER_ID = 2;
    private static final int SKILL_ID = 1204;
    private static final int BLAZING_SKIN = 1232;

    private final SellBuffsManager manager = new SellBuffsManager();
    private final Player seller = WorldTestObjects.player(SELLER_ID);
    private final List<String> shown = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void showPagesThatHoldOnlyTheList() {
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(), any())).thenReturn("%list%");
        statics.add(mockStatic(Postures.class));
        final MockedStatic<HtmCache> cache = mockStatic(HtmCache.class);
        statics.add(cache);
        cache.when(HtmCache::getInstance).thenReturn(pages);
        final MockedStatic<CommunityBoardHandler> board = mockStatic(CommunityBoardHandler.class);
        statics.add(board);
        board.when(() -> CommunityBoardHandler.separateAndSend(any(), any()))
                .thenAnswer(call -> shown.add(call.getArgument(0)));
        final MockedStatic<ItemData> items = mockStatic(ItemData.class);
        statics.add(items);
        items.when(ItemData::getInstance).thenReturn(mock(ItemData.class));
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Nested
    class Load {
        // Buff sales are off out of the box, so no start with the default settings reads their file.
        @Test
        @ResourceLock("GameSettings.BUFF_SALE")
        void load_shouldAllowTheBuffsOfTheDatapack_whenBuffsAreSold() {
            final Skill blazingSkin = mock(Skill.class);
            when(blazingSkin.getId()).thenReturn(BLAZING_SKIN);
            when(seller.getAllSkills()).thenReturn(List.of(blazingSkin));

            try (ChangedSetting<BuffSaleSettings> _ = ChangedSetting.of(GameSettings.BUFF_SALE, "enabled=true")) {
                manager.load();
            }
            WorldLoopExtension.runInPass(() -> manager.sendBuffChoiceMenu(seller, 0));

            assertThat(shown).singleElement().asString().contains("sellbuffaddskill " + BLAZING_SKIN + " ");
        }
    }

    @Nested
    class SendBuffEditMenu {
        @Test
        void sendBuffEditMenu_shouldLetTheSellerRemoveAnOffer_whoseSkillIsGone() {
            final Skill forgotten = mock(Skill.class);
            when(forgotten.getName()).thenReturn("Wind Walk");
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(SKILL_ID, 1)).thenReturn(forgotten);
            final MockedStatic<SkillData> data = mockStatic(SkillData.class);
            statics.add(data);
            data.when(SkillData::getInstance).thenReturn(skills);

            WorldLoopExtension.runInPass(() -> {
                BuffSales.setOffer(seller, SKILL_ID, 5_000);
                manager.sendBuffEditMenu(seller);
            });

            assertThat(shown)
                    .singleElement()
                    .asString()
                    .contains("Wind Walk", "sellbuffremove " + SKILL_ID + "\"")
                    .doesNotContain("sellbuffchangeprice");
        }
    }

    @Nested
    class StartSellBuffs {
        @Test
        void startSellBuffs_shouldLeaveTheSaleOpen() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                manager.startSellBuffs(seller, "Buffs");
                return BuffSales.isOpen(seller);
            });

            assertThat(actual).isTrue();
        }
    }

    @Nested
    class CanStartSellBuffs {
        private final AttackStanceTaskManager stances = mock(AttackStanceTaskManager.class);
        private final ClientPort port = mock(ClientPort.class);
        private final AccessLevel access = mock(AccessLevel.class);
        private MockedStatic<World> world;

        @BeforeEach
        void nothingIsInTheWay() {
            final MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class);
            statics.add(olympiad);
            olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
            final MockedStatic<AttackStanceTaskManager> fights = mockStatic(AttackStanceTaskManager.class);
            statics.add(fights);
            fights.when(AttackStanceTaskManager::getInstance).thenReturn(stances);
            world = mockStatic(World.class);
            statics.add(world);
            when(seller.isInsideZone(ZoneId.PEACE)).thenReturn(true);
            when(seller.getPort()).thenReturn(port);
            when(access.allowTransaction()).thenReturn(true);
            when(seller.getAccessLevel()).thenReturn(access);
        }

        private boolean canStart() {
            return WorldLoopExtension.callInPass(() -> manager.canStartSellBuffs(seller));
        }

        @Test
        void canStartSellBuffs_shouldAllowIt_whereAPrivateStoreMayOpen() {
            assertThat(canStart()).isTrue();
        }

        @Test
        void canStartSellBuffs_shouldRefuse_tooCloseToANeighbour() {
            world.when(() -> World.getFirstVisibleObject(any(), any(), any())).thenReturn(mock(Npc.class));

            assertThat(canStart()).isFalse();
            verify(port).emit(MessageShown.of(MessageKey.PRIVATE_STORE_NOT_HERE));
        }

        @Test
        void canStartSellBuffs_shouldRefuse_inCombat() {
            when(stances.hasAttackStanceTask(seller)).thenReturn(true);

            assertThat(canStart()).isFalse();
            verify(seller).tell(ServerText.CANNOT_SELL_BUFFS_IN_COMBAT);
        }

        @Test
        void canStartSellBuffs_shouldRefuse_duringACast() {
            when(seller.isCastingNow()).thenReturn(true);

            assertThat(canStart()).isFalse();
            verify(seller).tell(ServerText.CANNOT_SELL_BUFFS_WHILE_CASTING);
        }

        @Test
        void canStartSellBuffs_shouldRefuse_whomTheAccessLevelForbidsToTrade() {
            when(access.allowTransaction()).thenReturn(false);

            assertThat(canStart()).isFalse();
            verify(seller).tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
        }

        @Test
        void canStartSellBuffs_shouldRefuse_outsideAPeaceZone() {
            when(seller.isInsideZone(ZoneId.PEACE)).thenReturn(false);

            assertThat(canStart()).isFalse();
        }
    }

    @Nested
    class SendBuffMenu {
        @Test
        void sendBuffMenu_shouldPutThePriceIntoTheLinksOfAPurchase() {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(SKILL_ID);
            when(seller.getKnownSkill(SKILL_ID)).thenReturn(skill);

            WorldLoopExtension.runInPass(() -> {
                BuffSales.setOffer(seller, SKILL_ID, 5_000);
                BuffSales.open(seller);
                manager.sendBuffMenu(mock(Player.class), seller, 0);
            });

            assertThat(shown)
                    .singleElement()
                    .asString()
                    .contains("sellbuffbuyskill 2 1204 5000 0\"", "sellbuffbuyskillPet 2 1204 5000 0\"");
        }
    }
}
