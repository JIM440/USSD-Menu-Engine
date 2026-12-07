package com.takem.ussd.service;

import com.takem.ussd.session.DurableSessionStore;
import com.takem.ussd.session.RedisSessionStore;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SessionCoordinator {
    private final UssdService engine;
    private final JdbcTemplate db;
    private final RedisSessionStore redis;
    private final DurableSessionStore sessions;
    private final TransactionTemplate transaction;
    public SessionCoordinator(UssdService engine, JdbcTemplate db, RedisSessionStore redis,
            DurableSessionStore sessions, PlatformTransactionManager manager) {
        this.engine=engine;this.db=db;this.redis=redis;this.sessions=sessions;
        this.transaction=new TransactionTemplate(manager);this.transaction.setTimeout(10);
    }
    public String handle(String id,String phone,String code,String text,boolean cancel) {
        String response=transaction.execute(status->{
            // Transaction-scoped lock works across backend instances and releases on rollback.
            db.queryForList("SELECT pg_advisory_xact_lock(hashtextextended(?,0))",id);
            return cancel ? engine.cancel(id,phone,code) : engine.handleRequest(id,phone,code,text);
        });
        // PostgreSQL has already committed purchase + outcome. Redis is a recoverable mirror.
        // Mirror the latest committed snapshot under the same lock to avoid cache regression.
        try {
            transaction.executeWithoutResult(status->{
                db.queryForList("SELECT pg_advisory_xact_lock(hashtextextended(?,0))",id);
                sessions.find(id).ifPresent(redis::save);
            });
        } catch (RuntimeException e) {
            LoggerFactory.getLogger(getClass()).warn("Session mirror unavailable; committed outcome is recoverable",e);
        }
        return response;
    }
}
