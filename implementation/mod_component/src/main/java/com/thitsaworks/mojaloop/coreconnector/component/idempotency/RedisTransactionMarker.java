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

package com.thitsaworks.mojaloop.coreconnector.component.idempotency;

import com.thitsaworks.mojaloop.coreconnector.component.redis.RedisConnectionPool;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.params.SetParams;

import java.time.Instant;

public final class RedisTransactionMarker {

    private final RedisConnectionPool pool;

    private final String keyPrefix;

    private final int ttlSeconds;

    public RedisTransactionMarker(RedisConnectionPool pool, String keyPrefix, int ttlSeconds) {

        if (ttlSeconds <= 0) {
            throw new IllegalArgumentException("Transaction marker TTL must be positive");
        }
        this.ttlSeconds = ttlSeconds;
        this.pool = pool;
        this.keyPrefix = keyPrefix;
    }

    public boolean markAttempt(Operation operation, String transferId) {

        if (operation == null) {
            throw new IllegalArgumentException("Operation is required for a transaction marker");
        }
        if (transferId == null || transferId.isBlank()) {
            throw new IllegalArgumentException("Transfer ID is required for a transaction marker");
        }
        String key = keyPrefix + operation.name() + ":" + transferId;
        try (Jedis jedis = pool.borrow()) {
            return "OK".equals(jedis.set(key,
                                         Instant.now()
                                                .toString(),
                                         SetParams.setParams()
                                                  .nx()
                                                  .ex(ttlSeconds)));
        }
    }

}
