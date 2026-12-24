/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app;

import app.l2nx.load.app.memory.InMemoryProtocol;
import app.l2nx.load.app.prometheus.PrometheusClient;
import app.l2nx.load.app.scenario.LoginStormLoadScenario;
import app.l2nx.load.app.scenario.SiegeLoadScenario;
import app.l2nx.load.app.scenario.TownLoadScenario;
import app.l2nx.load.protocol.c621.C621Settings;
import app.l2nx.load.protocol.p267.P267Protocol;
import app.l2nx.load.protocol.p557.P557Protocol;
import app.l2nx.load.run.LoadRun;
import java.net.InetSocketAddress;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestClient;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LoadApplication {
    public static void main(String[] args) {
        // The command is done once the context has started; the exit code carries the gate verdict.
        System.exit(SpringApplication.exit(SpringApplication.run(LoadApplication.class, args)));
    }

    @Bean
    LoadRun loadRun() {
        return new LoadRun();
    }

    @Bean
    LoginStormLoadScenario loginStormLoadScenario(LoadProperties properties) {
        return new LoginStormLoadScenario(
                properties.loginStorm().finalState(), properties.loginStorm().entersWithin());
    }

    @Bean
    TownLoadScenario townLoadScenario(LoadProperties properties) {
        return new TownLoadScenario(
                properties.town().walkPercent(),
                properties.town().walkEvery(),
                properties.town().buffPercent());
    }

    @Bean
    SiegeLoadScenario siegeLoadScenario(LoadProperties properties) {
        final LoadProperties.Siege siege = properties.siege();
        return new SiegeLoadScenario(
                siege.army(properties.bots()),
                siege.fightPercent(),
                siege.walkPercent(),
                siege.gatesStand(),
                siege.measuredInsideWithin(),
                properties.accounts().prefix());
    }

    @Bean
    ClientProtocolFactory inMemoryProtocol(LoadProperties properties) {
        return ClientProtocolFactory.builder()
                .id(InMemoryProtocol.ID)
                .create(() -> new InMemoryProtocol(properties))
                .build();
    }

    @Bean
    ClientProtocolFactory p267Protocol(LoadProperties properties) {
        return ClientProtocolFactory.builder()
                .id(P267Protocol.ID)
                .create(() -> new P267Protocol(login(properties.c621())))
                .build();
    }

    @Bean
    ClientProtocolFactory p557Protocol(LoadProperties properties) {
        return ClientProtocolFactory.builder()
                .id(P557Protocol.ID)
                .create(() -> new P557Protocol(login(properties.c621())))
                .build();
    }

    private static C621Settings login(LoadProperties.C621 c621) {
        return C621Settings.builder()
                .login(new InetSocketAddress(c621.loginHost(), c621.loginPort()))
                .serverId(c621.serverId())
                .connectTimeout(c621.connectTimeout())
                .build();
    }

    @Bean
    PrometheusClient prometheusClient(RestClient.Builder builder, LoadProperties properties) {
        return new PrometheusClient(builder, properties.prometheus().url());
    }
}
