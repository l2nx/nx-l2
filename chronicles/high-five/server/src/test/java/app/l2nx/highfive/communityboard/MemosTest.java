/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.query.OwnerQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.communityboard.Memos.MemoPage;
import app.l2nx.highfive.communityboard.repository.MemoRepository;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class MemosTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final Memos memos = new Memos(
            DATA.repository(MemoRepository.class),
            new BoardQueries(new OwnerQueries(new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)))));
    private final Player account = player();
    private final Player stranger = player();

    @Test
    void create_shouldStoreTheMemoOfTheAccount() {
        assertThat(create(" Shopping ", "arrows\nshots")).isTrue();

        final Memo entry = list(1).memos().getFirst();
        assertThat(entry.title()).isEqualTo("Shopping");
        assertThat(find(account, entry.id())).get().extracting(Memo::content).isEqualTo("arrows\nshots");
        assertThat(find(stranger, entry.id())).isEmpty();
    }

    @Test
    void create_shouldCutWhatIsTooLong_andStoreNoBlankText() {
        create("t".repeat(100), "x".repeat(5_000));
        create("Blank", "  ");

        final List<Memo> stored = list(1).memos();
        assertThat(find(account, stored.get(0).id()).orElseThrow().content()).isNull();
        final Memo cut = find(account, stored.get(1).id()).orElseThrow();
        assertThat(cut.title()).hasSize(Memos.MAX_TITLE_LENGTH);
        assertThat(cut.content()).hasSize(Memos.MAX_CONTENT_LENGTH);
    }

    @Test
    void create_shouldRefuse_whenTheAccountHasAllItsMemos() {
        for (int i = 0; i < Memos.MAX_PER_ACCOUNT; i++) {
            assertThat(create("Memo " + i, null)).isTrue();
        }

        assertThat(create("One more", null)).isFalse();

        assertThat(list(1).pages()).isEqualTo(5);
    }

    @Test
    void list_shouldShowTheNewestFirst_andTheLastPageForALaterOne() {
        for (int i = 1; i <= (Memos.PER_PAGE + 1); i++) {
            create("Memo " + i, null);
        }

        assertThat(list(1).memos())
                .hasSize(Memos.PER_PAGE)
                .first()
                .extracting(Memo::title)
                .isEqualTo("Memo 13");
        final MemoPage last = list(9);
        assertThat(last.page()).isEqualTo(2);
        assertThat(last.memos()).extracting(Memo::title).containsExactly("Memo 1");
    }

    @Test
    void edit_shouldChangeTheMemoOfTheAccountOnly() {
        create("Shopping", "arrows");
        final int id = list(1).memos().getFirst().id();

        assertThat(MemosTest.<Optional<Memo>>ask(answer -> memos.edit(stranger, id, "stolen", answer)))
                .isEmpty();
        assertThat(find(account, id).orElseThrow().content()).isEqualTo("arrows");

        assertThat(MemosTest.<Optional<Memo>>ask(answer -> memos.edit(account, id, "shots", answer)))
                .get()
                .extracting(Memo::content)
                .isEqualTo("shots");
    }

    @Test
    void delete_shouldRemoveTheMemoOfTheAccountOnly() {
        create("Shopping", "arrows");
        final int id = list(1).memos().getFirst().id();

        MemosTest.<MemoPage>ask(answer -> memos.delete(stranger, id, answer));
        assertThat(find(account, id)).isPresent();

        assertThat(MemosTest.<MemoPage>ask(answer -> memos.delete(account, id, answer))
                        .memos())
                .isEmpty();
    }

    private static Player player() {
        final UUID accountId = EntityIds.next();
        final Player player = mock(Player.class);
        when(player.getAccountId()).thenReturn(accountId);
        return player;
    }

    private boolean create(String title, String text) {
        return ask(answer -> memos.create(account, title, text, answer));
    }

    private MemoPage list(int page) {
        return ask(answer -> memos.list(account, page, answer));
    }

    private Optional<Memo> find(Player asking, int id) {
        return ask(answer -> memos.find(asking, id, answer));
    }

    private static <T> T ask(Consumer<Consumer<T>> question) {
        final List<T> answers = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> question.accept(answers::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
        assertThat(answers).hasSize(1);
        return answers.getFirst();
    }
}
