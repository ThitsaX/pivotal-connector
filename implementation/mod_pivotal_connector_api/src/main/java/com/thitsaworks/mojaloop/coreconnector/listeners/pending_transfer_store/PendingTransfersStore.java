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
package com.thitsaworks.mojaloop.coreconnector.listeners.pending_transfer_store;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.thitsaworks.mojaloop.coreconnector.CoreConnectorConfiguration;
import com.thitsaworks.mojaloop.coreconnector.component.idempotency.Operation;
import com.thitsaworks.mojaloop.coreconnector.component.idempotency.RedisTransactionMarker;
import com.thitsaworks.mojaloop.coreconnector.component.redis.RedisConnectionPool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;
import redis.clients.jedis.Jedis;

@Component
public class PendingTransfersStore implements InitializingBean, DisposableBean {
    private static final Logger LOG = LoggerFactory.getLogger(PendingTransfersStore.class);
    private final CoreConnectorConfiguration.Settings config;
    private final ObjectMapper objectMapper;
    private RedisConnectionPool pool;
    private RedisTransactionMarker marker;
    private String keyPrefix;
    private int ttlSeconds;

    public PendingTransfersStore(CoreConnectorConfiguration.Settings config, ObjectMapper objectMapper) {
        this.config = config;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterPropertiesSet() {
        String connectorId = config.getConnectorId();
        ttlSeconds = config.getRedisTtlSeconds();
        keyPrefix = connectorId + "-connector:pending:";
        pool = new RedisConnectionPool(config.getRedisUrl(), config.getRedisPoolMaxTotal());
        marker = new RedisTransactionMarker(pool, connectorId + "-connector:idempotency:",
            config.getRedisMarkerTtlSeconds());
    }

    @Override
    public void destroy() {
        if (pool != null) {
            pool.close();
            LOG.info("Redis connection pool closed.");
        }
    }

    public void set(String transferId, PendingTransfer value) throws Exception {

        String json = objectMapper.writeValueAsString(value);

        try (Jedis jedis = pool.borrow()) {
            jedis.setex(keyPrefix + transferId, ttlSeconds, json);
        }
    }

    public PendingTransfer get(String transferId) throws Exception {

        try (Jedis jedis = pool.borrow()) {
            String raw = jedis.get(keyPrefix + transferId);
            return raw == null ? null : objectMapper.readValue(raw, PendingTransfer.class);
        }
    }

    public void delete(String transferId) {

        try (Jedis jedis = pool.borrow()) {
            jedis.del(keyPrefix + transferId);
        }
    }

    public boolean markAttempt(Operation operation, String transferId) {
        return marker.markAttempt(operation, transferId);
    }
}
