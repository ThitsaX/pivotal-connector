/*
 * Copyright (c) 2024-2026 ThitsaWorks Pte. Ltd.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.thitsaworks.mojaloop.coreconnector.component.redis;

import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import redis.clients.jedis.exceptions.JedisConnectionException;

import java.net.URI;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

public final class RedisConnectionPool implements AutoCloseable {

    private final JedisPool jedisPool;

    private final ReentrantLock borrowLock = new ReentrantLock();

    public RedisConnectionPool(String redisUrl, int maxTotal) {

        JedisPoolConfig poolConfig = new JedisPoolConfig();
        poolConfig.setMaxTotal(maxTotal);
        poolConfig.setMaxIdle(maxTotal);
        poolConfig.setMaxWait(Duration.ofSeconds(5));
        poolConfig.setMinIdle(1);
        jedisPool = new JedisPool(poolConfig, URI.create(redisUrl));
    }

    public Jedis borrow() {

        boolean acquired;
        try {
            acquired = borrowLock.tryLock(5, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread()
                  .interrupt();
            throw new JedisConnectionException(
                "Interrupted while waiting for Redis pool", interrupted);
        }
        if (!acquired) {
            throw new JedisConnectionException(
                "Timed out waiting for Redis pool borrow coordination");
        }
        try {
            return jedisPool.getResource();
        } finally {
            borrowLock.unlock();
        }
    }

    @Override
    public void close() {

        jedisPool.close();
    }

}
