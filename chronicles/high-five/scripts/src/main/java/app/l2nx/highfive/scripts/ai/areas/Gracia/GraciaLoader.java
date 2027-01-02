/*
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
package app.l2nx.highfive.scripts.ai.areas.Gracia;

import app.l2nx.highfive.scripts.ai.areas.Gracia.AI.Maguen.Maguen;
import app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.Nemo.Nemo;
import app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.ZealotOfShilen.ZealotOfShilen;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Mobius
 */
@Slf4j
public class GraciaLoader {

    private static final Class<?>[] SCRIPTS = {
        Maguen.class, Nemo.class, ZealotOfShilen.class,
    };

    public static void main(String[] args) throws ReflectiveOperationException {
        log.info("Loading Gracia related scripts.");
        for (Class<?> script : SCRIPTS) {
            script.getDeclaredConstructor().newInstance();
        }
    }
}
