/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.server;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;

/**
 * Runs inside the server: by its clock each piece of the mass work takes the whole share of an interval, as with thousands
 * around. What a siege does after it has sent everybody out comes in a later pass then, and a kill may come between; with a
 * handful of characters all of it is one pass.
 */
@AutoConfiguration
@Slf4j
public class OnePieceAtATime implements BeanPostProcessor {
    static final Pattern IN_FORCE = Pattern.compile("(Mass work) takes one piece at a time");

    private static final String MASS_WORK = "app.l2nx.highfive.partition.MassWorkSystem";
    /** At least the share of the mass work. */
    private static final long PIECE_NANOS = TimeUnit.MILLISECONDS.toNanos(5);

    @Override
    public Object postProcessAfterInitialization(Object bean, String name) {
        if (bean.getClass().getName().equals(MASS_WORK)) {
            slowDown(bean);
            log.info("Mass work takes one piece at a time");
        }
        return bean;
    }

    private static void slowDown(Object massWork) {
        try {
            final Field field = massWork.getClass().getDeclaredField("clock");
            field.setAccessible(true);
            final Object clock = field.get(massWork);
            final AtomicLong ahead = new AtomicLong();
            field.set(
                    massWork,
                    Proxy.newProxyInstance(
                            field.getType().getClassLoader(),
                            new Class<?>[] {field.getType()},
                            (_, method, arguments) -> {
                                final Object time = method.invoke(clock, arguments);
                                return method.getName().equals("monotonicTime")
                                        ? (long) time + ahead.addAndGet(PIECE_NANOS)
                                        : time;
                            }));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("The mass work has no clock to slow down", e);
        }
    }
}
