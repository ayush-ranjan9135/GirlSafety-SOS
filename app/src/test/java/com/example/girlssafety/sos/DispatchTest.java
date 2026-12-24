package com.example.girlssafety.sos;

import static org.junit.Assert.assertEquals;

import com.example.girlssafety.Contact;
import com.example.girlssafety.sos.Dispatch.Status;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;

public class DispatchTest {
    private Dispatch dispatch;
    private Dispatch.Recipient first;

    @Before
    public void setUp() {
        dispatch = new Dispatch(1, person -> "text", Arrays.asList(new Contact("1234567"), new Contact("7654321")));
        first = dispatch.recipients.get(0);
        first.begin(2);
    }

    @Test
    public void sentOnlyWhenEveryPartIsAccepted() {
        first.onPartSent(true);
        assertEquals(Status.SENDING, first.status);
        first.onPartSent(true);
        assertEquals(Status.SENT, first.status);
        assertEquals(1, dispatch.reachedNetwork());
    }

    @Test
    public void oneFailedPartFailsTheText() {
        first.onPartSent(false);
        first.onPartSent(true);
        assertEquals(Status.FAILED, first.status);
        assertEquals(0, dispatch.reachedNetwork());
    }

    @Test
    public void deliveredOnlyWhenEveryPartArrived() {
        first.onPartSent(true);
        first.onPartSent(true);
        first.onPartDelivered();
        assertEquals(Status.SENT, first.status);
        first.onPartDelivered();
        assertEquals(Status.DELIVERED, first.status);
    }

    @Test
    public void retryStartsClean() {
        first.onPartSent(false);
        first.begin(2);
        assertEquals(2, first.attempt);
        assertEquals(Status.SENDING, first.status);
    }

    @Test
    public void retryDelayGrowsToTwoMinutes() {
        assertEquals(15_000, Dispatch.retryDelayMs(1));
        assertEquals(30_000, Dispatch.retryDelayMs(2));
        assertEquals(120_000, Dispatch.retryDelayMs(14));
    }
}
