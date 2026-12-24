/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive;

import java.lang.management.ManagementFactory;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.management.ObjectName;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

public final class HeldCallsExtension implements BeforeAllCallback, AfterAllCallback {
    private static final Pattern CALLS =
            Pattern.compile("\\s(\\d+)\\s+\\d+\\s+org\\.mockito\\.internal\\.invocation\\.InterceptedInvocation\\s");
    private static long last;

    @Override
    public void beforeAll(ExtensionContext context) {
        context.getStore(ExtensionContext.Namespace.create(HeldCallsExtension.class, context.getUniqueId()))
                .put("start", System.nanoTime());
    }

    @Override
    public void afterAll(ExtensionContext context) throws Exception {
        if (context.getRequiredTestClass().getEnclosingClass() != null) {
            return;
        }

        final long start = context.getStore(
                        ExtensionContext.Namespace.create(HeldCallsExtension.class, context.getUniqueId()))
                .get("start", Long.class);
        final long millis = (System.nanoTime() - start) / 1_000_000;
        if (millis < 150) {
            return;
        }

        synchronized (HeldCallsExtension.class) {
            final String histogram = (String) ManagementFactory.getPlatformMBeanServer()
                    .invoke(
                            new ObjectName("com.sun.management:type=DiagnosticCommand"),
                            "gcClassHistogram",
                            new Object[] {null},
                            new String[] {String[].class.getName()});
            final Matcher found = CALLS.matcher(histogram);
            final long now = found.find() ? Long.parseLong(found.group(1)) : 0;
            System.err.println("HELD " + (now - last) + " " + now + " "
                    + context.getRequiredTestClass().getName() + " " + millis);
            last = now;
        }
    }
}
