/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.CrestTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.Crest;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.request.RequestingPlayers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrestUploadsTest {
    private static final int CLAN = 268_439_070;
    private static final int NEW_CREST = 9;

    private final RequestingPlayers players = new RequestingPlayers();
    private final Player ann = players.enter("Ann");
    private final Clan clan = mock(Clan.class);
    private final CrestTable crests = mock(CrestTable.class);
    private final CrestUploads uploads = new CrestUploads(crests);
    /** What waits for the database. */
    private final List<Consumer<Crest>> storing = new ArrayList<>();

    /** Everything but the right is there. */
    @BeforeEach
    void annIsInAClan() {
        when(ann.getClan()).thenReturn(clan);
        when(clan.getId()).thenReturn(CLAN);
        when(clan.getAllyId()).thenReturn(CLAN);
        when(clan.getLevel()).thenReturn(5);
        when(crests.createCrest(any(), any(), any(), any())).thenAnswer(call -> storing.add(call.getArgument(3)));
    }

    @AfterEach
    void leaveTheWorld() {
        players.close();
    }

    private void mayChangeCrests(boolean right) {
        when(ann.hasAccess(ClanAccess.CHANGE_CREST)).thenReturn(right);
        when(ann.isClanLeader()).thenReturn(right);
    }

    private void upload(CrestType type, byte[] picture) {
        WorldLoopExtension.runInPass(() -> uploads.upload(ann, type, picture));
    }

    private void stored(CrestType type) {
        final Consumer<Crest> next = storing.removeFirst();
        WorldLoopExtension.runInPass(() -> next.accept(new Crest(NEW_CREST, CrestPictures.of(type), type)));
    }

    @ParameterizedTest
    @EnumSource
    void crest_shouldBeSet_onceItIsStored(CrestType type) {
        mayChangeCrests(true);

        upload(type, CrestPictures.of(type));
        verify(clan, never()).changeClanCrest(anyInt());
        stored(type);

        verify(clan, times(type == CrestType.PLEDGE ? 1 : 0)).changeClanCrest(NEW_CREST);
        verify(clan, times(type == CrestType.PLEDGE_LARGE ? 1 : 0)).changeLargeCrest(NEW_CREST);
        verify(clan, times(type == CrestType.ALLY ? 1 : 0)).changeAllyCrest(NEW_CREST, false);
    }

    @ParameterizedTest
    @EnumSource
    void crest_shouldNotBeStored_withoutTheRight(CrestType type) {
        mayChangeCrests(false);

        upload(type, CrestPictures.of(type));

        assertThat(storing).isEmpty();
        verify(ann)
                .tell(
                        type == CrestType.ALLY
                                ? MessageKey.THIS_FEATURE_IS_ONLY_AVAILABLE_TO_ALLIANCE_LEADERS
                                : MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
    }

    @ParameterizedTest
    @EnumSource
    void crest_shouldBeDeletedAgain_whenTheRightIsGoneOnceItIsStored(CrestType type) {
        mayChangeCrests(true);
        upload(type, CrestPictures.of(type));
        mayChangeCrests(false);

        stored(type);

        verify(crests).removeCrest(NEW_CREST);
        verify(clan, never()).changeClanCrest(anyInt());
        verify(clan, never()).changeLargeCrest(anyInt());
        verify(clan, never()).changeAllyCrest(anyInt(), anyBoolean());
    }

    @Test
    void alliance_shouldKeepItsCrest_fromTheLeaderOfAnotherClanOfIt() {
        mayChangeCrests(true);
        when(clan.getAllyId()).thenReturn(CLAN + 1);

        upload(CrestType.ALLY, CrestPictures.of(CrestType.ALLY));

        assertThat(storing).isEmpty();
    }

    // Several members may have the right.
    @Test
    void clan_shouldRest_afterANewCrest() {
        mayChangeCrests(true);
        final byte[] picture = CrestPictures.of(CrestType.PLEDGE);

        upload(CrestType.PLEDGE, picture);
        upload(CrestType.PLEDGE, picture);
        assertThat(storing).hasSize(1);
        verify(ann).tell(ServerText.CHANGING_CREST_TOO_FAST);

        upload(CrestType.ALLY, CrestPictures.of(CrestType.ALLY));
        assertThat(storing).as("another crest").hasSize(2);

        WorldLoopExtension.passAfter(Duration.ofSeconds(10));
        upload(CrestType.PLEDGE, picture);
        assertThat(storing).hasSize(3);
    }

    @ParameterizedTest(name = "crest {0}: taken away {1} times")
    @CsvSource({"7, 1", "0, 0"})
    void emptyUpload_shouldTakeTheCrestAway(int crestId, int times) {
        mayChangeCrests(true);
        when(clan.getCrestId()).thenReturn(crestId);

        upload(CrestType.PLEDGE, new byte[0]);

        verify(clan, times(times)).changeClanCrest(0);
        verify(ann, times(times)).tell(MessageKey.THE_CLAN_S_CREST_HAS_BEEN_DELETED);
    }

    @Test
    void picture_shouldBeRefused_withTheSizeItShouldHave() {
        mayChangeCrests(true);
        doReturn(false).when(crests).createCrest(any(), any(), eq(CrestType.PLEDGE), any());

        upload(CrestType.PLEDGE, new byte[] {1});

        assertThat(storing).isEmpty();
        verify(ann).tell(MessageKey.THE_SIZE_OF_THE_IMAGE_FILE_IS_INAPPROPRIATE_PLEASE_ADJUST_TO_16X12_PIXELS);
    }

    @Test
    void crest_shouldNotBeSet_whileTheClanIsToBeDissolved() {
        mayChangeCrests(true);
        when(clan.getDissolvingExpiryTime()).thenReturn(1L);

        upload(CrestType.PLEDGE, CrestPictures.of(CrestType.PLEDGE));

        assertThat(storing).isEmpty();
    }
}
