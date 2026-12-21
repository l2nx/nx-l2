/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communitybbs.BB;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.communitybbs.BB.Post.CPost;
import app.l2nx.highfive.repository.forum.model.PostRow;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PostTest {
    private static final int TOPIC_ID = 7;
    // Enough posts that an unordered (hash) collection practically never iterates them in insertion order.
    private static final long[] POST_IDS = LongStream.rangeClosed(1, 16).toArray();

    private final Post post =
            new Post(LongStream.of(POST_IDS).mapToObj(PostTest::row).toList());

    @Nested
    class GetCPost {
        @Test
        void getCPost_shouldReturnNthPostOfTopic() {
            final List<Long> actual = IntStream.range(0, POST_IDS.length)
                    .mapToObj(post::getCPost)
                    .map(CPost::getPostId)
                    .toList();

            assertThat(actual)
                    .containsExactlyElementsOf(LongStream.of(POST_IDS).boxed().toList());
        }

        @Test
        void getCPost_shouldReturnNull_whenIndexIsPastLastPost() {
            assertThat(post.getCPost(POST_IDS.length)).isNull();
        }
    }

    @Nested
    class SetPostText {
        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource(
                nullValues = "NONE",
                value = {"'<b>bold</b> text', 'bold text'", "'<a action=\"bypass _bbshome\">x</a>', NONE", "' ', NONE"})
        void setPostText_shouldStoreTheTextWithoutTags_andNoContentForNone(String text, String expected) {
            post.getCPost(0).setPostText(text);

            assertThat(post.rows().get(0).content()).isEqualTo(expected);
        }
    }

    private static PostRow row(long id) {
        return PostRow.builder()
                .id(id)
                .topicId(TOPIC_ID)
                .characterId(EntityIds.next())
                .createdAt(Instant.ofEpochSecond(id))
                .content("post " + id)
                .build();
    }
}
