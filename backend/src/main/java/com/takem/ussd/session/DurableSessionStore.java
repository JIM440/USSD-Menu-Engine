package com.takem.ussd.session;

import java.time.Instant;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DurableSessionStore {
    private final JdbcTemplate db;
    private final long ttl, retention;
    public DurableSessionStore(JdbcTemplate db,
            @Value("${ussd.session.ttl-seconds:120}") long ttl,
            @Value("${ussd.session.retention-seconds:86400}") long retention) {
        if(ttl<=0 || retention<ttl) throw new IllegalArgumentException("Invalid session retention");
        this.db=db; this.ttl=ttl; this.retention=retention;
    }
    public Optional<UssdSession> find(String id) {
        return db.query("SELECT state_data,expires_at FROM ussd_sessions WHERE session_id=?", (rs,n)->{
            var s=RedisSessionStore.decode(rs.getString("state_data"));
            if(s.state()!=MenuState.COMPLETED && rs.getTimestamp("expires_at").toInstant().isBefore(Instant.now()))
                return new UssdSession(s.sessionId(),s.phoneNumber(),s.serviceCode(),MenuState.COMPLETED,"","",s.lastText(),"END Session expired. Please dial again.");
            return s;
        },id).stream().findFirst();
    }
    public void save(UssdSession s) {
        db.update("INSERT INTO ussd_sessions(session_id,state_data,expires_at,retain_until) VALUES (?,?,?,?) ON CONFLICT(session_id) DO UPDATE SET state_data=EXCLUDED.state_data,expires_at=EXCLUDED.expires_at,retain_until=EXCLUDED.retain_until",
            s.sessionId(),RedisSessionStore.encode(s),java.sql.Timestamp.from(Instant.now().plusSeconds(s.state()==MenuState.COMPLETED?retention:ttl)),java.sql.Timestamp.from(Instant.now().plusSeconds(retention)));
    }
    @Scheduled(fixedDelay=3600000)
    public void cleanup() { db.update("DELETE FROM ussd_sessions WHERE retain_until < CURRENT_TIMESTAMP"); }
}
