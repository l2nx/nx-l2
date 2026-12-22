/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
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
class FortLogisticsTest {
    private static final int BLOOD_OATH_ID = 9910;

    private final FortLogistics logistics = mock(FortLogistics.class);
    private final HeldItems items = new HeldItems();
    private final Player lord = items.player(80, 20, 1_000);
    private final Clan clan = mock(Clan.class);
    private MockedStatic<HtmCache> pages;
    private MockedStatic<Talks> talks;

    @BeforeEach
    void lordFacesTheLogisticsOfficer() {
        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString())).thenReturn("<html></html>");
        pages = mockStatic(HtmCache.class);
        pages.when(HtmCache::getInstance).thenReturn(cache);
        doCallRealMethod().when(logistics).onBypassFeedback(any(), anyString());
        when(logistics.getObjectId()).thenReturn(1);
        when(logistics.isMyLord(lord)).thenReturn(true);
        talks = mockStatic(Talks.class);
        talks.when(() -> Talks.npcOf(lord)).thenReturn(logistics);
        when(lord.getClan()).thenReturn(clan);
        when(clan.getBloodOathCount()).thenReturn(3);
    }

    @AfterEach
    void releasePages() {
        pages.close();
        talks.close();
        items.close();
    }

    @Nested
    class Blood {
        @Test
        void onBypassFeedback_shouldHandTheBloodOathsToTheLordAndResetTheClansCount_inOneMove() {
            final List<String> actual = new ArrayList<>();
            items.template(BLOOD_OATH_ID, "is_stackable", true);
            final PlayerInventory bag = spy(lord.getInventory());
            when(lord.getInventory()).thenReturn(bag);
            doAnswer(call -> {
                        actual.add("oaths given, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return call.callRealMethod();
                    })
                    .when(bag)
                    .addItem(ItemProcessType.QUEST, BLOOD_OATH_ID, 3, lord, logistics);
            doAnswer(_ -> actual.add("count reset, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(clan)
                    .resetBloodOathCount();

            WorldLoopExtension.runInPass(() -> logistics.onBypassFeedback(lord, "blood"));

            assertThat(actual).containsExactly("oaths given, moving true", "count reset, moving true");
        }

        @Test
        void onBypassFeedback_shouldGiveNothing_whenTheLordTurnedToNoNpc() {
            talks.when(() -> Talks.npcOf(lord)).thenReturn(null);

            WorldLoopExtension.runInPass(() -> logistics.onBypassFeedback(lord, "blood"));

            verify(clan, never()).resetBloodOathCount();
        }
    }
}
