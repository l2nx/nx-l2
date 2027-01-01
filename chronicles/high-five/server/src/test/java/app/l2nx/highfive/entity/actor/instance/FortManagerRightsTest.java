/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.endsWith;
import static org.mockito.ArgumentMatchers.eq;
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
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.Fort.FortFunction;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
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
class FortManagerRightsTest {
    private static final int CLAN_ID = 7;
    private static final int WIND_WALK = 4342;

    private final Player member = mock(Player.class);
    private final Clan clan = mock(Clan.class);
    private final Fort fortress = mock(Fort.class);
    private final FortFunction rented = mock(FortFunction.class);
    private final Skill windWalk = mock(Skill.class);
    private final TeleportHolder destinations = mock(TeleportHolder.class);
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<Talks> talks = mockStatic(Talks.class);
    private final MockedStatic<SkillData> skillData = mockStatic(SkillData.class);
    private final MockedStatic<TeleporterData> teleporterData = mockStatic(TeleporterData.class);
    private FortManager foreman;

    @BeforeEach
    void theClanRentsEveryFunctionOfItsFortress() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        foreman = spy(TestNpcs.builtOnTheLoop(() -> new FortManager(TestNpcs.template())));
        doReturn(fortress).when(foreman).getFort();
        doNothing().when(foreman).doCast(any());
        talks.when(() -> Talks.npcOf(member)).thenReturn(foreman);

        when(member.getClan()).thenReturn(clan);
        when(member.getClanId()).thenReturn(CLAN_ID);
        when(clan.getId()).thenReturn(CLAN_ID);
        final SiegeZone peace = mock(SiegeZone.class);
        when(fortress.getZone()).thenReturn(peace);
        when(fortress.getResidenceId()).thenReturn(101);
        when(fortress.getOwnerClan()).thenReturn(clan);
        when(rented.getLevel()).thenReturn(1);
        when(fortress.getFunction(Fort.FUNC_TELEPORT)).thenReturn(rented);
        when(fortress.getFunction(Fort.FUNC_SUPPORT)).thenReturn(rented);

        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(WIND_WALK, 1)).thenReturn(windWalk);
        skillData.when(SkillData::getInstance).thenReturn(skills);
        final TeleporterData teleporters = mock(TeleporterData.class);
        when(teleporters.getHolder(TestNpcs.NPC_ID, "tel1")).thenReturn(destinations);
        teleporterData.when(TeleporterData::getInstance).thenReturn(teleporters);
        // The text of a page is its path, so a test sees which page was shown.
        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString())).thenAnswer(call -> call.getArgument(1));
        pages.when(HtmCache::getInstance).thenReturn(cache);
    }

    @AfterEach
    void tearDown() {
        pages.close();
        talks.close();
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
                    "functions support",
                    "support 4342 1",
                    "support_back",
                    "goto tel1 0",
                    "GOTO tel1 0"
                })
        void onBypassFeedback_shouldOnlyShowNoPrivileges_whenTheRankLacksTheRightToTheFunctions(String command) {
            say(command);

            assertThat(shownPage()).contains("foreman-noprivs.htm");
            verify(foreman, never()).doCast(any());
            verifyNoInteractions(destinations);
        }

        @ParameterizedTest
        @CsvSource({
            "functions, foreman-functions.htm",
            "functions support, support1.htm",
            "support 4342 1, support-done.htm",
            "support_back, support1.htm"
        })
        void onBypassFeedback_shouldShowThePage_whenTheRankHasTheRightToTheFunctions(String command, String page) {
            grantTheFunctions();

            say(command);

            assertThat(shownPage()).contains("/" + page);
        }

        @Test
        void support_shouldCast_whenTheRankHasTheRightToTheFunctions() {
            grantTheFunctions();

            say("support 4342 1");

            verify(foreman).doCast(windWalk);
        }

        @Test
        void teleport_shouldListTheDestinationsAndGoThere_whenTheRankHasTheRightToTheFunctions() {
            grantTheFunctions();

            say("functions tele");
            say("goto tel1 0");

            verify(destinations).showTeleportList(eq(member), eq(foreman), endsWith("_goto"));
            verify(destinations).doTeleport(member, foreman, 0);
        }

        @Test
        void supportBack_shouldShowNothing_whenTheRentHasEnded() {
            grantTheFunctions();
            when(fortress.getFunction(Fort.FUNC_SUPPORT)).thenReturn(null);

            say("support_back");

            verify(member, never()).showHtml(any());
        }

        @Test
        void receiveReport_shouldNotAskForTheRightToTheFunctions() {
            say("receive_report");

            assertThat(shownPage()).contains("foreman-report.htm");
        }
    }

    private void grantTheFunctions() {
        when(member.hasAccess(ClanAccess.CASTLE_FUNCTIONS)).thenReturn(true);
    }

    private void say(String command) {
        WorldLoopExtension.runInPass(() -> foreman.onBypassFeedback(member, command));
    }

    private String shownPage() {
        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(member).showHtml(page.capture());
        return page.getValue().getHtml();
    }
}
