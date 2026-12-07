package com.takem.ussd;

import java.util.*;
import java.util.concurrent.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import com.takem.ussd.service.SessionCoordinator;
import com.takem.ussd.purchase.PurchaseService;
import com.takem.ussd.session.RedisSessionStore;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.dao.DataAccessResourceFailureException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class PurchaseIntegrationTests {
    static final String PHONE="+237671000001", CODE="*123#";
    @Autowired SessionCoordinator sessions;
    @Autowired JdbcTemplate db;
    @MockitoSpyBean RedisSessionStore redis;
    @MockitoSpyBean PurchaseService purchases;
    PurchaseService purchaseTarget;
    @Value("${local.server.port}") int port;
    @BeforeEach void resetDatabase() {
        purchaseTarget=org.springframework.test.util.AopTestUtils.getUltimateTargetObject(purchases);
        reset(purchaseTarget);
        assertTrue(db.queryForObject("SELECT current_database()",String.class).endsWith("_test"),"Tests require a dedicated _test database");
        db.update("DELETE FROM airtime_purchases");db.update("DELETE FROM ussd_sessions");
        db.update("UPDATE accounts SET balance_xaf=10000,active=true");
    }
    String send(String id,String text) {return sessions.handle(id,PHONE,CODE,text,false);}
    String ready(int amount) {String id=UUID.randomUUID().toString();send(id,"");send(id,"1");send(id,"1*1");send(id,"1*1*"+amount);return id;}
    long balance() {return db.queryForObject("SELECT balance_xaf FROM accounts WHERE phone_number=?",Long.class,PHONE);}
    long count() {return db.queryForObject("SELECT count(*) FROM airtime_purchases",Long.class);}

    @Test void purchaseIsPersistentAndDuplicateConfirmationIsIdentical() {
        String id=ready(1000), result=send(id,"1*1*1000*1");
        assertTrue(result.startsWith("END Simulated purchase successful"));assertTrue(result.contains("Reference:"));
        assertEquals(9000,balance());assertEquals(1,count());
        assertEquals(result,purchases.bySession(id).orElseThrow().responseText());
        assertEquals(result,send(id,"1*1*1000*1"));assertEquals(9000,balance());assertEquals(1,count());
    }
    @Test void insufficientFundsIsPersistedAndCancellationDoesNotDeduct() {
        String id=ready(20000);String result=send(id,"1*1*20000*1");
        assertTrue(result.contains("Insufficient funds"));assertEquals(10000,balance());
        assertEquals("INSUFFICIENT_FUNDS",purchases.bySession(id).orElseThrow().status());
        String cancel=ready(1000);assertTrue(send(cancel,"1*1*1000*2").contains("cancelled"));
        assertEquals(10000,balance());assertEquals(1,count());
    }
    @Test void navigationValidationIdentityAndExpiry() {
        String id=UUID.randomUUID().toString();assertTrue(send(id,"").startsWith("CON"));
        assertTrue(send(id,"9").contains("Invalid option"));send(id,"9*1");send(id,"9*1*2");
        assertTrue(send(id,"9*1*2*bad").contains("Invalid number"));
        send(id,"9*1*2*bad*671000009");assertTrue(send(id,"9*1*2*bad*671000009*0").contains("Amount must"));
        assertTrue(send(id,"9*1*2*bad*671000009*0*00").contains("Buy airtime"));
        assertTrue(sessions.handle(id,"+237671000002",CODE,"",false).contains("do not match"));
        assertTrue(send(id,"2").contains("Invalid input sequence"));
        db.update("UPDATE ussd_sessions SET expires_at=CURRENT_TIMESTAMP-INTERVAL '1 second' WHERE session_id=?",id);
        assertTrue(send(id,"9*1*2*bad*671000009*0*00*2").contains("expired"));
        assertTrue(sessions.handle(UUID.randomUUID().toString(),"+237699999999",CODE,"",false).contains("No active"));
    }
    @Test void explicitCancelIsIdempotentAndPreventsLaterConfirmation() {
        String id=ready(1000), result=sessions.handle(id,PHONE,CODE,"",true);
        assertTrue(result.contains("cancelled"));assertEquals(result,sessions.handle(id,PHONE,CODE,"",true));
        assertEquals(result,send(id,"1*1*1000*1"));assertEquals(0,count());assertEquals(10000,balance());
    }
    @Test void redisFailureAndLostResponseRecoverTheStoredOutcome() {
        String id=ready(1000);
        doThrow(new DataAccessResourceFailureException("Injected Redis outage")).when(redis).save(any());
        String result=send(id,"1*1*1000*1");
        assertTrue(result.contains("successful"));assertEquals(result,send(id,"1*1*1000*1"));
        assertEquals(9000,balance());assertEquals(1,count());
    }
    @Test void exceptionAfterDeductionRollsBackPurchaseAndSessionThenRetrySucceeds() {
        String id=ready(1000);
        doAnswer(invocation->{invocation.callRealMethod();throw new IllegalStateException("Injected post-purchase failure");})
            .when(purchaseTarget).purchase(anyString(),anyString(),anyString(),anyLong());
        assertThrows(IllegalStateException.class,()->send(id,"1*1*1000*1"));
        assertEquals(10000,balance());assertEquals(0,count());
        doCallRealMethod().when(purchaseTarget).purchase(anyString(),anyString(),anyString(),anyLong());
        assertTrue(send(id,"1*1*1000*1").contains("successful"));assertEquals(9000,balance());
    }
    @Test void concurrentDuplicatesAndSeparateSessionsCannotOverdraw() throws Exception {
        String id=ready(1000);
        try(var pool=Executors.newFixedThreadPool(8)) {
            var jobs=new ArrayList<Callable<String>>();for(int i=0;i<8;i++)jobs.add(()->send(id,"1*1*1000*1"));
            var results=pool.invokeAll(jobs);String expected=results.getFirst().get();
            for(var result:results)assertEquals(expected,result.get());
            assertEquals(9000,balance());assertEquals(1,count());
            String a=ready(6000),b=ready(6000);
            var both=pool.invokeAll(List.<Callable<String>>of(()->send(a,"1*1*6000*1"),()->send(b,"1*1*6000*1")));
            String combined=both.get(0).get()+both.get(1).get();
            assertTrue(combined.contains("successful"));assertTrue(combined.contains("Insufficient funds"));
            assertEquals(3000,balance());assertEquals(3,count());
        }
    }
    @Test void cancelRacingConfirmationHasOneConsistentOutcome() throws Exception {
        String id=ready(1000);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var results=pool.invokeAll(List.<Callable<String>>of(()->send(id,"1*1*1000*1"),()->sessions.handle(id,PHONE,CODE,"",true)));
            assertEquals(results.get(0).get(),results.get(1).get());
            assertTrue((count()==0&&balance()==10000)||(count()==1&&balance()==9000));
        }
    }
    @Test void completedRetentionAndExpiredInitialReplayCannotRestartSession() {
        String id=ready(1000);String result=send(id,"1*1*1000*1");
        assertTrue(db.queryForObject("SELECT retain_until > CURRENT_TIMESTAMP+INTERVAL '23 hours' FROM ussd_sessions WHERE session_id=?",Boolean.class,id));
        assertEquals(result,send(id,""));
        String exp=UUID.randomUUID().toString();send(exp,"");db.update("UPDATE ussd_sessions SET expires_at=CURRENT_TIMESTAMP-INTERVAL '1 second' WHERE session_id=?",exp);
        assertTrue(send(exp,"").contains("expired"));
    }
    HttpResponse<String> http(String path,String form) throws Exception {
        var builder=HttpRequest.newBuilder(URI.create("http://localhost:"+port+path));
        return HttpClient.newHttpClient().send(form==null?builder.GET().build():builder.header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form)).build(),HttpResponse.BodyHandlers.ofString());
    }
    @Test void httpAccountsPurchasesValidationAndCancellationContract() throws Exception {
        var accounts=http("/api/demo/accounts",null);assertEquals(200,accounts.statusCode());assertTrue(accounts.body().contains("Samuel Agbor"));
        assertEquals(404,http("/api/demo/accounts/00000000-0000-0000-0000-000000000000",null).statusCode());
        var invalid=http("/api/ussd","serviceCode=%2A123%23");assertEquals(400,invalid.statusCode());assertTrue(invalid.body().startsWith("END"));
        String id=ready(1000);send(id,"1*1*1000*1");
        var list=http("/api/demo/accounts/11111111-1111-4111-8111-111111111111/purchases",null);assertEquals(200,list.statusCode());assertTrue(list.body().contains("SUCCEEDED"));
        var cancel=http("/api/ussd/cancel","sessionId=new-cancel&phoneNumber=%2B237671000001&serviceCode=%2A123%23");assertEquals(200,cancel.statusCode());assertTrue(cancel.body().contains("cancelled"));
    }
    @Test void dependencyFailureReturnsPredictable503AndRetryCanStart() throws Exception {
        doThrow(new DataAccessResourceFailureException("Injected database outage")).when(purchaseTarget).bySession(anyString());
        var response=http("/api/ussd","sessionId=outage&phoneNumber=%2B237671000001&serviceCode=%2A123%23&text=");
        assertEquals(503,response.statusCode());assertTrue(response.body().startsWith("END Service temporarily unavailable"));
        assertFalse(response.body().contains("Injected"));
        doCallRealMethod().when(purchaseTarget).bySession(anyString());
        assertTrue(send("outage","").startsWith("CON"));
    }
    @Test void duplicateRequestsDoNotExtendExpiryAndHomeClearsPurchase() {
        String id=ready(1000);
        var before=db.queryForObject("SELECT expires_at FROM ussd_sessions WHERE session_id=?",java.sql.Timestamp.class,id);
        send(id,"1*1*1000");
        assertEquals(before,db.queryForObject("SELECT expires_at FROM ussd_sessions WHERE session_id=?",java.sql.Timestamp.class,id));
        assertTrue(send(id,"1*1*1000*00").contains("Buy airtime"));
        String stored=db.queryForObject("SELECT state_data FROM ussd_sessions WHERE session_id=?",String.class,id);
        var session=RedisSessionStore.decode(stored);assertEquals("",session.recipient());assertEquals("",session.amountXaf());
    }
}
