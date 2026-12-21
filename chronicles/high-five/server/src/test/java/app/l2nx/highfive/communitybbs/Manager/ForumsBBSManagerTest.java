/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communitybbs.Manager;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.repository.forum.ForumRepository;
import app.l2nx.highfive.repository.forum.PostRepository;
import app.l2nx.highfive.repository.forum.TopicRepository;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

@ResourceLock(ForumsBBSManagerTest.BRIDGE)
public class ForumsBBSManagerTest {
    public static final String BRIDGE = "ForumsBBSManager.instance";

    private final ForumRepository forums = mock(ForumRepository.class);

    @Nested
    class InitRoot {
        @Test
        void initRoot_shouldLoadTheWholeTree_whenForumsNestBelowTheRoot() {
            when(forums.findRootIds()).thenReturn(List.of(1));
            when(forums.findChildIds(1)).thenReturn(List.of(2));
            when(forums.findChildIds(2)).thenReturn(List.of(3));
            final ForumsBBSManager manager =
                    new ForumsBBSManager(forums, mock(TopicRepository.class), mock(PostRepository.class));

            manager.initRoot();

            verify(forums).findChildIds(3);
        }
    }
}
