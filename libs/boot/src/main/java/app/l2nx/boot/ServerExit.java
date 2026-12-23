/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot;

import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;

public class ServerExit {
    // Of the process, as its exit is.
    private static volatile ServerExitCode ending;
    private static volatile ServerExitCode asked;

    private final ApplicationContext context;

    public ServerExit(ApplicationContext context) {
        this.context = context;
    }

    /**
     * Lets {@link #endWith} decide. Called before the application starts: the actions run in reverse order, so this one comes
     * after the log is flushed.
     */
    public static void installEnding() {
        SpringApplication.getShutdownHandlers().add(() -> {
            // Who asks for a shutdown wants the server to stay down, and any other code would have it started again.
            if ((ending != null) && (asked != ServerExitCode.SHUTDOWN)) {
                Runtime.getRuntime().halt(ending.getExitCode());
            }
        });
    }

    /** The code the process ends with unless a shutdown was asked for: after a SIGTERM the JVM would say 143. */
    public void endWith(ServerExitCode code) {
        ending = code;
    }

    /**
     * Returns at once: closing the context from a pool thread would shut that pool down from inside.
     */
    public void exit(ServerExitCode code) {
        asked = code;
        Thread.ofPlatform().name("server-exit").start(() -> System.exit(SpringApplication.exit(context, code)));
    }
}
