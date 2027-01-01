/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.residences.ClanHall.ClanHallFunction;
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.Shops;
import java.time.Clock;
import java.time.Duration;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallManagerTest {
    private static final int CLAN_ID = 7;
    private static final int LEVEL = 2;
    private static final int WIND_WALK = 4342;

    private final Player member = mock(Player.class);
    private final AuctionableHall hall = mock(AuctionableHall.class);
    private final ClanHallFunction rented = mock(ClanHallFunction.class);
    private final Shops shops = mock(Shops.class);
    private final Skill windWalk = mock(Skill.class);
    private final TeleportHolder destinations = mock(TeleportHolder.class);
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<Shops> shopsOfTheWorld = mockStatic(Shops.class);
    private final MockedStatic<SkillData> skillData = mockStatic(SkillData.class);
    private final MockedStatic<TeleporterData> teleporterData = mockStatic(TeleporterData.class);
    private ClanHallManager manager;

    @BeforeEach
    void theClanRentsEveryFunction() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        manager = spy(TestNpcs.builtOnTheLoop(() -> new ClanHallManager(TestNpcs.template())));
        doReturn(hall).when(manager).getClanHall();
        doNothing().when(manager).doCast(any());

        when(member.getClan()).thenReturn(mock(Clan.class));
        when(member.getClanId()).thenReturn(CLAN_ID);
        when(hall.getOwnerId()).thenReturn(CLAN_ID);
        when(hall.getLocation()).thenReturn("Aden");
        when(rented.getLevel()).thenReturn(LEVEL);
        when(hall.getFunction(ClanHall.FUNC_TELEPORT)).thenReturn(rented);
        when(hall.getFunction(ClanHall.FUNC_SUPPORT)).thenReturn(rented);
        when(hall.getFunction(ClanHall.FUNC_ITEM_CREATE)).thenReturn(rented);

        shopsOfTheWorld.when(Shops::getInstance).thenReturn(shops);
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(WIND_WALK, 1)).thenReturn(windWalk);
        skillData.when(SkillData::getInstance).thenReturn(skills);
        final TeleporterData teleporters = mock(TeleporterData.class);
        when(teleporters.getHolder(TestNpcs.NPC_ID, "tel" + LEVEL)).thenReturn(destinations);
        teleporterData.when(TeleporterData::getInstance).thenReturn(teleporters);
        // The text of a page is its path, so a test sees which page was shown.
        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString())).thenAnswer(call -> call.getArgument(1));
        pages.when(HtmCache::getInstance).thenReturn(cache);
    }

    @AfterEach
    void tearDown() {
        pages.close();
        shopsOfTheWorld.close();
        skillData.close();
        teleporterData.close();
    }

    @Nested
    class OnBypassFeedback {
        @ParameterizedTest
        @ValueSource(
                strings = {
                    "functions",
                    "functions tele",
                    "functions item_creation 1",
                    "functions support",
                    "support 4342 1",
                    "support_back",
                    "goto 0",
                    "GOTO 0"
                })
        void onBypassFeedback_shouldOnlyShowNotAuthorized_whenTheRankLacksTheRightToTheFunctions(String command) {
            say(command);

            assertThat(shownPage()).contains("not_authorized.htm");
            verify(manager, never()).doCast(any());
            verifyNoInteractions(shops, destinations);
        }

        @ParameterizedTest
        @CsvSource({
            "functions, functions.htm",
            "functions tele, teleAden2.htm",
            "functions support, support2.htm",
            "support 4342 1, support-done.htm",
            "support_back, support2.htm"
        })
        void onBypassFeedback_shouldShowThePage_whenTheRankHasTheRightToTheFunctions(String command, String page) {
            grant(ClanAccess.HALL_FUNCTIONS);

            say(command);

            assertThat(shownPage()).contains("/" + page);
        }

        @Test
        void support_shouldCast_whenTheRankHasTheRightToTheFunctions() {
            grant(ClanAccess.HALL_FUNCTIONS);

            say("support 4342 1");

            verify(manager).doCast(windWalk);
        }

        @Test
        void itemCreation_shouldOpenTheShopOfItsLevel_whenTheRankHasTheRightToTheFunctions() {
            grant(ClanAccess.HALL_FUNCTIONS);

            say("functions item_creation 1");

            verify(shops).open(manager, member, LEVEL * 100_000 + 1, ShopTerms.CLAN_HALL);
        }

        @Test
        void goto_shouldTeleport_whenTheRankHasTheRightToTheFunctions() {
            grant(ClanAccess.HALL_FUNCTIONS);

            say("goto 0");

            verify(destinations).doTeleport(member, manager, 0);
        }

        @Test
        void supportBack_shouldShowNothing_whenTheRentHasEnded() {
            grant(ClanAccess.HALL_FUNCTIONS);
            when(hall.getFunction(ClanHall.FUNC_SUPPORT)).thenReturn(null);

            say("support_back");

            verify(member, never()).showHtml(any());
        }

        @ParameterizedTest
        @CsvSource({"list_back, chamberlain.htm", "door, door.htm"})
        void onBypassFeedback_shouldNotAskForTheRightToTheFunctions_atTheOtherLinks(String command, String page) {
            grant(ClanAccess.HALL_OPEN_DOOR);

            say(command);

            assertThat(shownPage()).contains("/" + page);
        }
    }

    private void grant(ClanAccess right) {
        when(member.hasAccess(right)).thenReturn(true);
    }

    private void say(String command) {
        WorldLoopExtension.runInPass(() -> manager.onBypassFeedback(member, command));
    }

    private String shownPage() {
        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(member).showHtml(page.capture());
        return page.getValue().getHtml();
    }
}
