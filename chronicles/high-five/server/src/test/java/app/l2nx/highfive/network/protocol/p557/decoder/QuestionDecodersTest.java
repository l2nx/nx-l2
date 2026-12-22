/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.question.command.AnswerQuestion;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class QuestionDecodersTest {
    @ParameterizedTest
    @CsvSource({"1, true", "0, false"})
    void answer_shouldReadTheNumberOfTheQuestion(int answer, boolean yes) {
        assertThat(QuestionDecoders.answer(
                        Unpooled.buffer().writeIntLE(1_987).writeIntLE(answer).writeIntLE(7), null))
                .isEqualTo(new AnswerQuestion(7, yes));
    }
}
