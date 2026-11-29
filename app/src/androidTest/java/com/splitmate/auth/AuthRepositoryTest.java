package com.splitmate.auth;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AuthRepositoryTest {
    private Context context;
    private AuthDatabase db;
    private AuthRepository repository;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        db = AuthDatabase.getInstance(context);
        repository = new AuthRepository(context);
    }

    @After
    public void tearDown() {
        if (db != null) db.close();
    }

    @Test
    public void testRegisterAndLogin() throws Exception {
        String email = "test@splitmate.com";
        String password = "password123";
        CountDownLatch latch = new CountDownLatch(1);
        final boolean[] resultSuccess = {false};

        repository.createAccount(email, password, (success, error) -> {
            resultSuccess[0] = success;
            latch.countDown();
        });

        assertTrue(latch.await(3, TimeUnit.SECONDS));
        assertTrue(resultSuccess[0]);

        CountDownLatch latchLogin = new CountDownLatch(1);
        final boolean[] loginSuccess = {false};
        repository.signIn(email, password, (success, error) -> {
            loginSuccess[0] = success;
            latchLogin.countDown();
        });
        assertTrue(latchLogin.await(3, TimeUnit.SECONDS));
        assertTrue(loginSuccess[0]);
    }

    @Test
    public void testDuplicateRegistration() throws Exception {
        String email = "duplicate@splitmate.com";
        String password = "password123";
        CountDownLatch latch1 = new CountDownLatch(1);
        repository.createAccount(email, password, (s, e) -> latch1.countDown());
        assertTrue(latch1.await(3, TimeUnit.SECONDS));

        CountDownLatch latch2 = new CountDownLatch(1);
        final boolean[] secondSuccess = {true};
        final String[] errMsg = {null};
        repository.createAccount(email, password, (success, error) -> {
            secondSuccess[0] = success;
            errMsg[0] = error;
            latch2.countDown();
        });
        assertTrue(latch2.await(3, TimeUnit.SECONDS));
        assertFalse(secondSuccess[0]);
        assertNotNull(errMsg[0]);
    }

    @Test
    public void testLoginIncorrectPassword() throws Exception {
        String email = "wrongpass@splitmate.com";
        CountDownLatch latch1 = new CountDownLatch(1);
        repository.createAccount(email, "password123", (s, e) -> latch1.countDown());
        assertTrue(latch1.await(3, TimeUnit.SECONDS));

        CountDownLatch latch2 = new CountDownLatch(1);
        final boolean[] loginSuccess = {true};
        repository.signIn(email, "wrongpassword", (success, error) -> {
            loginSuccess[0] = success;
            latch2.countDown();
        });
        assertTrue(latch2.await(3, TimeUnit.SECONDS));
        assertFalse(loginSuccess[0]);
    }
}
