package com.example.girlssafety;

import static org.junit.Assert.assertEquals;

import com.google.firebase.FirebaseException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class ForgotPasswordTest {
    @Test
    public void anUnknownEmailLooksLikeSuccess() {
        assertEquals(0, ForgotPasswordActivity.problem(
                new FirebaseAuthInvalidUserException("ERROR_USER_NOT_FOUND", "none")));
    }

    @Test
    public void aFailedRequestIsNeverShownAsSent() {
        assertEquals(R.string.error_network, ForgotPasswordActivity.problem(new FirebaseNetworkException("offline")));
        assertEquals(R.string.error_reset, ForgotPasswordActivity.problem(new FirebaseException("misconfigured")));
    }
}
