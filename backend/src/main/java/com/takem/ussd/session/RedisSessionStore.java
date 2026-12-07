package com.takem.ussd.session;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.time.Duration;
import java.util.Optional;
import java.util.Properties;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisSessionStore {

    private static final String PREFIX = "ussd:session:";

    private final StringRedisTemplate redis;
    private final Duration sessionTtl;
    private final Duration completedTtl;

    public RedisSessionStore(
            StringRedisTemplate redis,
            @Value("${ussd.session.ttl-seconds:120}") long ttlSeconds,
            @Value("${ussd.session.retention-seconds:86400}") long retentionSeconds) {

        if (ttlSeconds <= 0) {
            throw new IllegalArgumentException(
                    "Session TTL must be greater than zero");
        }

        this.redis = redis;
        this.sessionTtl = Duration.ofSeconds(ttlSeconds);
        this.completedTtl = Duration.ofSeconds(retentionSeconds);
    }

    public void save(UssdSession session) {
        redis.opsForValue().set(
                PREFIX + session.sessionId(),
                encode(session),
                session.state()==MenuState.COMPLETED ? completedTtl : sessionTtl);
    }

    public Optional<UssdSession> find(String sessionId) {
        String value = redis.opsForValue().get(PREFIX + sessionId);

        if (value == null) {
            return Optional.empty();
        }

        return Optional.of(decode(value));
    }

    public void delete(String sessionId) {
        redis.delete(PREFIX + sessionId);
    }

    public static String encode(UssdSession session) {
        Properties data = new Properties();

        data.setProperty("sessionId", session.sessionId());
        data.setProperty("phoneNumber", session.phoneNumber());
        data.setProperty("serviceCode", session.serviceCode());
        data.setProperty("state", session.state().name());
        data.setProperty("recipient", session.recipient());
        data.setProperty("amountXaf", session.amountXaf());
        data.setProperty("lastText", session.lastText());
        data.setProperty("lastResponse", session.lastResponse());

        try {
            StringWriter output = new StringWriter();
            data.store(output, null);
            return output.toString();
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Could not encode USSD session", exception);
        }
    }

    public static UssdSession decode(String value) {
        Properties data = new Properties();

        try {
            data.load(new StringReader(value));

            return new UssdSession(
                    required(data, "sessionId"),
                    required(data, "phoneNumber"),
                    required(data, "serviceCode"),
                    MenuState.valueOf(required(data, "state")),
                    required(data, "recipient"),
                    required(data, "amountXaf"),
                    required(data, "lastText"),
                    required(data, "lastResponse"));
        } catch (IOException | IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "Could not decode USSD session", exception);
        }
    }

    private static String required(Properties data, String name) {
        String value = data.getProperty(name);

        if (value == null) {
            throw new IllegalArgumentException(
                    "Missing session field: " + name);
        }

        return value;
    }
}
