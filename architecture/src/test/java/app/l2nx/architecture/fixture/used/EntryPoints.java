/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.architecture.fixture.used;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

/** Top-level types of one file: the rule judges no nested one. */
class EntryPoints {
    public static void main(String[] args) {}
}

@Component
class Bean {}

@Service
class BeanOfAStereotype {}

@ConfigurationProperties("fixture")
class BoundSettings {}

class ExplainsAFailedStart extends AbstractFailureAnalyzer<IllegalStateException> {
    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, IllegalStateException cause) {
        return new FailureAnalysis("fixture", null, cause);
    }
}
