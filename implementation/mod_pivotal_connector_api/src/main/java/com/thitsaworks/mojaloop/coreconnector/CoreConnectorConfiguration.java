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

package com.thitsaworks.mojaloop.coreconnector;

import com.thitsaworks.mojaloop.coreconnector.component.ComponentConfiguration;
import com.thitsaworks.mojaloop.coreconnector.component.vault.VaultConfiguration;
import com.thitsaworks.mojaloop.coreconnector.config.HubCallbackFormat;
import com.thitsaworks.mojaloop.coreconnector.fspiop.model.Currency;
import lombok.Getter;
import okhttp3.OkHttpClient;
import org.springframework.boot.web.server.ConfigurableWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.type.AnnotatedTypeMetadata;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Configuration
@ComponentScan("com.thitsaworks.mojaloop.coreconnector")
@Import(
    {
        ComponentConfiguration.class,
        CoreConnectorConfiguration.JwsVaultConfiguration.class})
public class CoreConnectorConfiguration {

    @Bean
    public Settings connectorSettings() {

        return new Settings();
    }

    @Bean
    public WebServerFactoryCustomizer<ConfigurableWebServerFactory> webServerFactoryCustomizer(
        Settings settings) {

        return factory -> factory.setPort(settings.getSdkConnectorPortNo());
    }

    @Bean
    public OkHttpClient sharedOkHttpClient() {

        return new OkHttpClient.Builder()
                   .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                   .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                   .writeTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                   .build();
    }

    @Configuration
    @Conditional(FspiopJwsEnabledCondition.class)
    @Import(VaultConfiguration.class)
    public static class JwsVaultConfiguration {

        @Bean
        public VaultConfiguration.Settings vaultSettings(
            CoreConnectorConfiguration.Settings connectorSettings) {

            return createVaultSettings(connectorSettings);
        }

    }

    private static VaultConfiguration.Settings createVaultSettings(
        CoreConnectorConfiguration.Settings connectorSettings) {

        return new VaultConfiguration.Settings(
            connectorSettings.getVaultUrl(), connectorSettings.getVaultRole(),
            connectorSettings.getVaultKubernetesAuthPath(), connectorSettings.getVaultKvMount(),
            connectorSettings.getVaultServiceAccountTokenPath());
    }

    static final class FspiopJwsEnabledCondition implements Condition {

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {

            return Settings.propBoolean("fspiopUseJws", false);
        }

    }

    @Getter
    public static class Settings {

        private final String connectorId;

        private final List<Currency> supportedCurrencies;

        private final String ilpSecret;

        private final String natsUrl;

        private final int natsPullBatchSize;

        private final int natsMaxAckPending;

        private final int redisPoolMaxTotal;

        private final int redisMarkerTtlSeconds;

        private final String fspiopStreamName;

        private final String pivotalAuditStreamName;

        private final boolean connectorForcePatchError;

        private final boolean connectorConfirmAnyPatchState;

        private final String partiesUrl;

        private final String quotesUrl;

        private final String transfersUrl;

        private final String switchId;

        private final String backendEndpoint;

        private final int backendApiTimeoutMs;

        private final String backendAuthorization;

        private final String backendAccessCode;

        private final String backendPinCode;

        private final String isPrefix;

        private final BigDecimal minimumValue;

        private final String supportedCurrenciesList;

        private final String redisUrl;

        private final int redisTtlSeconds;

        private final BigDecimal transactionAmountLimit;

        private final int sdkConnectorPortNo;

        // ── FSPIOP JWS (hub-facing leg) ──────────────────────────────────────
        // Signing is off unless explicitly enabled. It is safe to switch on unilaterally: peers
        // ignore signatures until they enable verification, so there is no flag day on this side.

        private final boolean fspiopUseJws;

        private final String vaultUrl;

        private final String vaultRole;

        private final String vaultKubernetesAuthPath;

        private final String vaultKvMount;

        private final String vaultJwsKeyPathPrefix;

        private final String vaultServiceAccountTokenPath;

        // ── Key custody ──────────────────────────────────────────────────────
        // Where the signing key lives, and therefore where signing happens. `vault-kv` reads a PEM
        // into memory; `pkcs11` signs inside a device and this process never holds key material.
        // The device's own address is not configured here -- the vendor SDK carries it in its
        // configuration file, written when the image starts.

        private final String keyProvider;

        private final String hsmCredPath;

        private final String keyRefPathPrefix;

        // ── FSPIOP mutual TLS (hub-facing leg) ───────────────────────────────
        // Unlike JWS this cannot be switched on unilaterally: the peer must be listening for TLS
        // and must already trust the CA that signed this connector's certificate, so enabling it
        // is coordinated with the Hub rather than done ahead of it.

        private final boolean fspiopUseMutualTls;

        private final String fspiopMtlsCaPath;

        private final String fspiopMtlsClientCertPath;

        private final String fspiopMtlsClientKeyPath;

        private final long fspiopMtlsReloadIntervalMs;

        private final int disputeSchedulerIntervalMinutes;

        private final int disputeStatusCheckDelaySeconds;
        // ── FSPIOP bearer token (hub-facing leg) ─────────────────────────────
        // Required when callbacks go through the Hub's API gateway, which checks a token as well as
        // the client certificate. All three or none: none means the Hub is reached where no token is
        // checked.

        private final String fspiopOauthTokenUrl;

        private final String fspiopOauthClientId;

        private final String fspiopOauthClientSecret;

        private final HubCallbackFormat hubCallbackFormat;

        public Settings() {

            this.connectorId = prop("connectorId", "dfsp");
            this.supportedCurrenciesList = prop("supportedCurrencies", "GNF");
            this.supportedCurrencies = parseCurrencies(this.supportedCurrenciesList);
            this.ilpSecret = prop("connectorIlpSecret", "");

            this.natsUrl = prop("natsUrl", "nats://localhost:4222");
            this.natsPullBatchSize = environmentPositiveInt("natsPullBatchSize", "NATS_PULL_BATCH_SIZE", 10);
            if (this.natsPullBatchSize > 100) {
                throw new IllegalArgumentException("natsPullBatchSize must be between 1 and 100.");
            }
            this.natsMaxAckPending = environmentPositiveInt("natsMaxAckPending", "NATS_MAX_ACK_PENDING", 400);
            this.redisPoolMaxTotal = environmentPositiveInt("redisPoolMaxTotal", "REDIS_POOL_MAX_TOTAL", 32);
            this.redisMarkerTtlSeconds = environmentPositiveInt("redisMarkerTtlSeconds", "REDIS_MARKER_TTL_SECONDS", 1200);
            this.fspiopStreamName = prop("fspiopStreamName", "PIVOTAL_FSPIOP");
            this.pivotalAuditStreamName = prop("pivotalAuditStreamName", "PIVOTAL_AUDIT");
            this.connectorForcePatchError = propBoolean("connectorForcePatchError", false);
            this.connectorConfirmAnyPatchState = propBoolean(
                "connectorConfirmAnyPatchState",
                false);

            String outbound = prop("outboundEndpoint", "http://localhost:4001");
            this.partiesUrl = prop("fspiopPartiesUrl", outbound);
            this.quotesUrl = prop("fspiopQuotesUrl", outbound);
            this.transfersUrl = prop("fspiopTransfersUrl", outbound);
            this.switchId = prop("fspiopSwitchId", "hub");

            this.backendEndpoint = prop("backendEndpoint", "");
            this.backendApiTimeoutMs = propInt("backendApiTimeoutMs", 30_000);
            this.backendAuthorization = prop("backendAuthorization", prop("apikey", ""));
            this.backendAccessCode = prop("backendAccessCode", prop("accessCode", ""));
            this.backendPinCode = prop("backendPinCode", prop("pinCode", ""));
            this.isPrefix = prop("isPrefix", "false");
            this.minimumValue = propBigDecimal("minimumValue", new BigDecimal("0.01"));
            this.redisUrl = prop("redisUrl", "redis://localhost:7379");
            this.redisTtlSeconds = propInt("redisTtlSeconds", 1200);
            this.transactionAmountLimit = propBigDecimal("transactionAmountLimit", BigDecimal.ZERO);
            this.sdkConnectorPortNo = propInt("sdkConnectorPortNo", 8080);

            this.fspiopUseJws = propBoolean("fspiopUseJws", false);
            this.vaultUrl = prop("vaultUrl", "");
            this.vaultRole = prop("vaultRole", "");
            this.vaultKubernetesAuthPath = prop("vaultKubernetesAuthPath", "kubernetes");
            this.vaultKvMount = prop("vaultKvMount", "secret");

            // The defaults below are Vault paths, not credentials; the scanner reads "key" in the
            // names as a secret, so they are marked inline rather than by line in .gitleaksignore.
            this.vaultJwsKeyPathPrefix = prop(
                "vaultJwsKeyPathPrefix", "pivotal/jwskey"); // gitleaks:allow
            this.vaultServiceAccountTokenPath = prop(
                "vaultServiceAccountTokenPath",
                "/var/run/secrets/kubernetes.io/serviceaccount/token");

            this.keyProvider = prop("keyProvider", "vault-kv");
            this.hsmCredPath = prop("hsmCredPath", "");
            this.keyRefPathPrefix = prop("keyRefPathPrefix", "pivotal/keyref"); // gitleaks:allow

            this.fspiopUseMutualTls = propBoolean("fspiopUseMutualTls", false);
            this.fspiopMtlsCaPath = prop("fspiopMtlsCaPath", "");
            this.fspiopMtlsClientCertPath = prop("fspiopMtlsClientCertPath", "");
            this.fspiopMtlsClientKeyPath = prop("fspiopMtlsClientKeyPath", "");
            this.fspiopMtlsReloadIntervalMs = propLong("fspiopMtlsReloadIntervalMs", 60_000L);

            this.disputeSchedulerIntervalMinutes = propPositiveInt(
                "disputeSchedulerIntervalMinutes", 1);

            this.disputeStatusCheckDelaySeconds = propPositiveInt(
                "disputeStatusCheckDelaySeconds",
                30);

            this.hubCallbackFormat = HubCallbackFormat.fromValue(
                (prop("hubCallbackFormat", "FSPIOP")));

            this.fspiopOauthTokenUrl = prop("fspiopOauthTokenUrl", "");
            this.fspiopOauthClientId = prop("fspiopOauthClientId", "");
            // Also read from the environment directly. Everything else here arrives as a -D
            // argument, which any process in the container can read from the command line; a
            // credential should not, so the entrypoint does not pass it that way.
            this.fspiopOauthClientSecret = prop(
                "fspiopOauthClientSecret", envOrEmpty("FSPIOP_OAUTH_CLIENT_SECRET"));

            validateJwsConfiguration();
        }

        private void validateJwsConfiguration() {

            if (!this.fspiopUseJws) {
                return;
            }

            if (!"vault-kv".equals(this.keyProvider) && !"pkcs11".equals(this.keyProvider)) {
                throw new IllegalArgumentException("Unrecognised keyProvider '" + this.keyProvider +
                                                       "'. Expected 'vault-kv' or 'pkcs11'.");
            }

            if ("vault-kv".equals(this.keyProvider) && this.vaultJwsKeyPathPrefix.isBlank()) {
                throw new IllegalArgumentException(
                    "VAULT_JWS_KEY_PATH_PREFIX is required when KEY_PROVIDER=vault-kv.");
            }

            if ("pkcs11".equals(this.keyProvider) &&
                    (this.hsmCredPath.isBlank() || this.keyRefPathPrefix.isBlank())) {
                throw new IllegalArgumentException(
                    "HSM_CRED_PATH and KEY_REF_PATH_PREFIX are required when KEY_PROVIDER=pkcs11.");
            }
        }

        private static String envOrEmpty(String name) {

            String value = System.getenv(name);
            return value == null ? "" : value;
        }

        private static String prop(String key, String def) {

            String v = System.getProperty(key);
            if (v != null && !v.isBlank()) {
                return v;
            }

            v = System.getProperty(toEnvironmentStyleKey(key));
            if (v != null && !v.isBlank()) {
                return v;
            }

            String normalizedKey = normalizePropertyKey(key);
            for (String propertyName : System.getProperties().stringPropertyNames()) {
                if (normalizePropertyKey(propertyName).equals(normalizedKey)) {
                    v = System.getProperty(propertyName);
                    if (v != null && !v.isBlank()) {
                        return v;
                    }
                }
            }
            return def;
        }

        private static int propInt(String key, int def) {

            try {
                return Integer.parseInt(prop(key, String.valueOf(def)));
            } catch (NumberFormatException e) {
                return def;
            }
        }

        private static int propPositiveInt(String key, int def) {

            String value = prop(key, String.valueOf(def));
            try {
                int parsedValue = Integer.parseInt(value);
                if (parsedValue > 0) {
                    return parsedValue;
                }
            } catch (NumberFormatException ignored) {
                // Handled below with a startup error that names the invalid property.
            }

            throw new IllegalArgumentException(
                key + " must be a positive integer, but was '" + value + "'.");
        }

        private static int environmentPositiveInt(String key, String environmentKey, int def) {

            String environmentValue = envOrEmpty(environmentKey);
            String value = prop(key, environmentValue.isBlank() ? String.valueOf(def) : environmentValue);
            try {
                int parsedValue = Integer.parseInt(value);
                if (parsedValue > 0) {
                    return parsedValue;
                }
            } catch (NumberFormatException ignored) {
                // Fail at startup rather than silently using an unexpected resource limit.
            }
            throw new IllegalArgumentException(key + " must be a positive integer, but was '" + value + "'.");
        }

        private static long propLong(String key, long def) {

            try {
                return Long.parseLong(prop(key, String.valueOf(def)));
            } catch (NumberFormatException e) {
                return def;
            }
        }

        private static boolean propBoolean(String key, boolean def) {

            String value = prop(key, String.valueOf(def)).trim();
            return "1".equals(value) || Boolean.parseBoolean(value);
        }

        private static BigDecimal propBigDecimal(String key, BigDecimal def) {

            try {
                return new BigDecimal(prop(key, def.toPlainString()));
            } catch (NumberFormatException e) {
                return def;
            }
        }

        private static List<Currency> parseCurrencies(String raw) {

            if (raw == null || raw.isBlank()) {
                return List.of();
            }

            return Arrays
                       .stream(raw.split(","))
                       .map(String::trim)
                       .filter(currency -> !currency.isBlank())
                       .map(currency -> Currency.fromValue(currency.toUpperCase(Locale.ROOT)))
                       .toList();
        }

        private static String toEnvironmentStyleKey(String key) {

            StringBuilder value = new StringBuilder();
            for (int i = 0; i < key.length(); i++) {
                char character = key.charAt(i);
                if (Character.isUpperCase(character) && i > 0) {
                    value.append('_');
                }
                value.append(Character.toUpperCase(character));
            }
            return value.toString();
        }

        private static String normalizePropertyKey(String key) {

            return key.replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
        }

    }

}
