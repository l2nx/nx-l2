/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.login;

import app.l2nx.boot.ServerExit;
import app.l2nx.boot.ServerExitCode;
import app.l2nx.login.config.LoginProperties;
import app.l2nx.login.gameserver.GameServerTable;
import app.l2nx.login.gslink.DatabaseLanes;
import app.l2nx.login.network.LoginChannelInitializer;
import app.l2nx.login.network.LoginClient;
import app.l2nx.login.network.LoginKeys;
import app.l2nx.login.protocol.LoginVariant;
import app.l2nx.login.protocol.c621.LoginRoutes;
import app.l2nx.login.protocol.c621.ServerListMapper;
import app.l2nx.login.protocol.c621.handler.RequestAuthLoginHandler;
import app.l2nx.login.session.AddressBans;
import app.l2nx.login.session.LoginController;
import app.l2nx.network.bootstrap.NetworkServer;
import app.l2nx.network.channel.guard.ConnectionLimiter;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.exec.BlockingTaskExecutor;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.transport.NetworkEventLoops;
import app.l2nx.password.PasswordProperties;
import io.micrometer.core.instrument.MeterRegistry;
import io.netty.channel.Channel;
import java.net.InetSocketAddress;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

/**
 * @author BazookaRpm
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class LoginServer implements SmartLifecycle {

    private final LoginProperties properties;
    private final PasswordProperties passwordProperties;
    private final LoginController loginController;
    private final GameServerTable gameServerTable;
    private final AddressBans addressBans;
    private final LoginRoutes routes;
    private final ServerListMapper serverLists;
    private final TaskScheduler taskScheduler;
    private final ServerExit serverExit;
    private final MeterRegistry meterRegistry;
    private final NetworkEventLoops eventLoops;
    private final NetworkProperties networkProperties;
    private final NetworkMetrics networkMetrics;
    private final List<NetworkServer> clientServers = new ArrayList<>();
    private final SecureRandom random = new SecureRandom();
    /** Shared by the client lanes and the GS-link database lanes; gRPC starts after it and stops before it. */
    private volatile BlockingTaskExecutor blockingTasks;

    @Getter
    private volatile DatabaseLanes databaseLanes;

    private ScheduledFuture<?> restartTask;

    @Getter
    private volatile boolean running;

    /**
     * On failure, shuts down whatever already started before rethrowing: Spring calls {@link #stop()} only on started components.
     */
    @Override
    public void start() {
        try {
            initializeCoreServices();
            configureScheduledRestart();
            startLoginClientListener();
        } catch (RuntimeException | Error e) {
            shutdownServices();
            throw e;
        }

        running = true;
    }

    // Before Boot's gRPC server (Integer.MAX_VALUE): game servers register only against the loaded server table, and
    // their streams end before the client listeners close.
    @Override
    public int getPhase() {
        return Integer.MAX_VALUE - 1;
    }

    @Override
    public void stop() {
        shutdownServices();
        running = false;
    }

    /** Of the first listener. With port 0 in the settings the system has chosen it. */
    int clientPort() {
        return clientServers.getFirst().localAddress().getPort();
    }

    private void shutdownServices() {
        final Duration timeout = networkProperties.shutdownTimeout();
        clientServers.forEach(server -> server.stopAccepting(timeout));
        clientServers.forEach(NetworkServer::stopReading);
        NetworkServer.close(clientServers, LoginServer::closeForShutdown, timeout);
        clientServers.clear();
        if (databaseLanes != null) {
            // The GS-link streams ended with gRPC, so no new task arrives while it waits.
            databaseLanes.awaitIdle();
            databaseLanes = null;
        }
        if (blockingTasks != null) {
            blockingTasks.close();
            blockingTasks = null;
        }

        if (restartTask != null) {
            restartTask.cancel(false);
            restartTask = null;
        }

        loginController.shutdown();
    }

    private static void closeForShutdown(Channel channel) {
        final LoginClient client = LoginClient.of(channel);
        if (client == null) {
            channel.close();
        } else {
            client.closeForShutdown();
        }
    }

    private void initializeCoreServices() {
        try {
            loginController.load();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(
                    "LoginController initialization failed due to security configuration error.", e);
        }

        gameServerTable.load();
    }

    private void configureScheduledRestart() {
        if (!properties.scheduledRestart().enabled()) {
            return;
        }

        final Duration restartDelay = properties.scheduledRestart().delay();
        log.info("Login server restart scheduled in {}.", restartDelay);
        restartTask = taskScheduler.schedule(() -> shutdown(true), Instant.now().plus(restartDelay));
    }

    private void startLoginClientListener() {
        final LoginProperties.Client client = properties.client();
        blockingTasks = blockingTasks(client, passwordProperties, networkProperties.shutdownTimeout(), meterRegistry);
        databaseLanes = new DatabaseLanes(blockingTasks);
        final ConnectionLimiter limiter = new ConnectionLimiter(networkProperties, addressBans::isBanned);
        client.ports().stream()
                .map(LoginProperties.ClientListener::variant)
                .distinct()
                .forEach(this::warmUp);
        for (LoginProperties.ClientListener listener : client.ports()) {
            clientServers.add(NetworkServer.bind(
                    "login-" + listener.variant().id(),
                    new InetSocketAddress(client.host(), listener.port()),
                    eventLoops,
                    networkProperties,
                    networkMetrics,
                    limiter,
                    new LoginChannelInitializer(
                            listener.variant(),
                            networkProperties,
                            blockingTasks,
                            () -> new LoginKeys(
                                    loginController.getScrambledRSAKeyPair(), LoginKeys.newBlowfishKey(random)),
                            random,
                            loginController::removeAuthedLoginClientIfCurrent,
                            routes,
                            serverLists)));
        }
    }

    /**
     * A login keeps its place while it waits for its hash. All who may wait have places of their own, so the work of the
     * game servers does not wait behind passwords, and the login that finds the queue full is refused at once.
     */
    static BlockingTaskExecutor blockingTasks(
            LoginProperties.Client client, PasswordProperties passwords, Duration closeWait, MeterRegistry registry) {
        return new BlockingTaskExecutor(
                "l2nx-login-tasks",
                client.maxConcurrentTasks() + passwords.hashesAtOnce() + passwords.maxQueuedHashes(),
                closeWait,
                registry);
    }

    private void warmUp(LoginVariant variant) {
        try {
            switch (variant) {
                case C621 ->
                    RequestAuthLoginHandler.warmUp(
                            loginController.getScrambledRSAKeyPair().getPrivateKey());
            }
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("RSA is unavailable for the login variant " + variant.id() + ".", e);
        }
    }

    public void shutdown(boolean restart) {
        serverExit.exit(restart ? ServerExitCode.RESTART : ServerExitCode.SHUTDOWN);
    }
}
