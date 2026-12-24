/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MembersTest {
    private final Members<String> members = new Members<>(new String[] {"a", "b", "c"}, 3);

    @Test
    void remove_shouldPutTheLastOneInThePlace_andLeaveTheOthersWhereTheyAre() {
        members.remove(0);

        assertThat(members.copy()).containsExactly("c", "b");
    }

    @Test
    void remove_shouldTakeOutTheLastOne() {
        members.remove(2);

        assertThat(members.copy()).containsExactly("a", "b");
    }

    /** An event loop reads it after the world loop has gone on. */
    @Test
    void lentUntil_shouldKeepTheMembersOfTheArray_whoeverComesOrGoesMeanwhile() {
        final String[] read = members.array();
        members.lentUntil(() -> false);

        members.add("d");
        members.remove(0);
        members.add("e");

        assertThat(read).startsWith("a", "b", "c");
        assertThat(members.copy()).containsExactly("d", "b", "c", "e");
    }

    /** A copy would read a reference to each of them. */
    @Test
    void remove_shouldCopyNothing_onceTheArrayIsRead() {
        final String[] read = members.array();
        members.lentUntil(() -> true);

        members.remove(0);

        assertThat(members.array()).isSameAs(read);
    }
}
