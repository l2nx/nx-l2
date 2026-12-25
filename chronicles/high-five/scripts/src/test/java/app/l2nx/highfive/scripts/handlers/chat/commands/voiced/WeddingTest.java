/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.couple.CoupleManager;
import app.l2nx.highfive.couple.CoupleSettings;
import app.l2nx.highfive.couple.Couples;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.mail.AdenaByMail;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.COUPLE")
@ResourceLock("GameSettings.ITEM")
class WeddingTest {
    private static final int PARTNER = 268_200_002;
    private static final UUID PAYER = UUID.randomUUID();

    private final ChangedSetting<CoupleSettings> divorces =
            ChangedSetting.of(GameSettings.COUPLE, "divorce-percent=20");
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=10000");
    private final HeldItems items = new HeldItems();
    private final EtcItem adena = items.adena();
    private final Player leaving = items.player(80, 80, 1_000);
    private final Player partner = items.player(80, 80, 1_000);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<World> world;
    private MockedStatic<AdenaByMail> mails;
    private MockedStatic<Couples> couples;

    @BeforeEach
    void marry() {
        when(leaving.getAdena()).thenAnswer(_ -> leaving.getInventory().getAdena());
        when(leaving.getCharacterId()).thenReturn(PAYER);
        when(leaving.getName()).thenReturn("Leaving");
        world = open(mockStatic(World.class, CALLS_REAL_METHODS));
        mails = open(mockStatic(AdenaByMail.class));
        couples = open(mockStatic(Couples.class));
        couples.when(() -> Couples.isInCouple(leaving)).thenReturn(true);
        couples.when(() -> Couples.isMarried(any())).thenReturn(true);
        couples.when(() -> Couples.partnerOf(leaving)).thenReturn(PARTNER);
        open(mockStatic(CoupleManager.class)).when(CoupleManager::getInstance).thenReturn(mock(CoupleManager.class));
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
        items.close();
        divorces.close();
        maxAdena.close();
    }

    @ParameterizedTest(name = "partner in the game: {0}, holds {1}")
    @CsvSource({"true, 9800, 10000, false", "true, 9801, 9801, true", "false, 0, 0, true"})
    void divorce_shouldTakeTheShare_andMailItWhenThePartnerCannotGetItAtOnce(
            boolean inTheGame, long held, long after, boolean mailed) {
        world.when(() -> World.getPlayer(PARTNER)).thenReturn(inTheGame ? partner : null);
        WorldLoopExtension.runInPass(() -> {
            items.hold(leaving.getInventory(), adena, 1_000);
            if (held > 0) {
                items.hold(partner.getInventory(), adena, held);
            }
        });

        WorldLoopExtension.runInPass(() -> new Wedding().divorce(leaving));

        final long left = WorldLoopExtension.<Long>callInPass(leaving.getInventory()::getAdena);
        final long ofPartner = WorldLoopExtension.<Long>callInPass(partner.getInventory()::getAdena);
        assertThat(left).isEqualTo(800);
        assertThat(ofPartner).isEqualTo(after);
        if (mailed) {
            mails.verify(() -> AdenaByMail.sendOnceSaved(eq(PAYER), eq(PARTNER), eq(200L), any(), any()));
        } else {
            mails.verify(() -> AdenaByMail.sendOnceSaved(any(), anyInt(), anyLong(), any(), any()), never());
        }
    }

    /** The friend refuses each time, and would have the window again at once. */
    @Test
    void engage_shouldAskAFriendOnlyWhileTheSuitorDoesNotAskTooFast() {
        couples.when(() -> Couples.isInCouple(any())).thenReturn(false);
        couples.when(() -> Couples.isMarried(any())).thenReturn(false);
        open(mockStatic(FriendLists.class))
                .when(() -> FriendLists.isFriend(any(), anyInt()))
                .thenReturn(true);
        final MockedStatic<Questions> questions = open(mockStatic(Questions.class));
        final PlayerAppearance bride = mock(PlayerAppearance.class);
        when(bride.isFemale()).thenReturn(true);
        when(partner.getAppearance()).thenReturn(bride);
        when(partner.isPlayer()).thenReturn(true);
        when(partner.asPlayer()).thenReturn(partner);
        when(partner.getObjectId()).thenReturn(PARTNER);
        when(leaving.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        when(leaving.getTarget()).thenReturn(partner);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.QUESTION)).thenReturn(true, false);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(leaving.getClient()).thenReturn(client);

        WorldLoopExtension.runInPass(() -> {
            assertThat(new Wedding().engage(leaving)).isTrue();
            assertThat(new Wedding().engage(leaving)).isFalse();
        });

        questions.verify(() -> Questions.ask(eq(partner), any()));
    }

    private <T> MockedStatic<T> open(MockedStatic<T> mocked) {
        statics.add(mocked);
        return mocked;
    }
}
